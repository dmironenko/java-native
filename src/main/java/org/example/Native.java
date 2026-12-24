package org.example;

import java.lang.foreign.Arena;
import java.lang.foreign.SymbolLookup;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class Native {
  private static final String EQUALS = "equals";
  private static final String HASH_CODE = "hashCode";
  private static final String TO_STRING = "toString";

  private Native() {}

  public static <T> T load(String libPath, Class<T> type) {
    validate(libPath, type);

    Map<Method, Function> binds = getBinds(libPath, type);
    return proxy(type, libPath, binds);
  }

  private static void validate(String libPath, Class<?> type) {
    if (type == null || !type.isInterface() || type.isAnnotation()) {
      throw new IllegalArgumentException("failed to load: expected interface");
    }
    if (type.isSealed() || type.isHidden()) {
      throw new IllegalArgumentException("failed to load: cannot proxy " + type.getName());
    }

    if (libPath == null || libPath.isBlank()) {
      throw new IllegalArgumentException("failed to load: missing library");
    }
    if (libPath.indexOf('\0') >= 0) {
      throw new IllegalArgumentException("failed to load: invalid library path");
    }
  }

  private record Key(String name, List<Class<?>> parameters) {}

  private static Map<Method, Function> getBinds(String libPath, Class<?> type) {
    SymbolLookup lookup = open(libPath);
    Map<Key, String> names = new HashMap<>();
    Map<Method, Function> binds = new HashMap<>();

    for (Method method : type.getMethods()) {
      if (!Modifier.isAbstract(method.getModifiers()) || isObjectMethod(method)) {
        continue;
      }

      String name = Function.getSymbolName(method);
      Key key = new Key(method.getName(), List.of(method.getParameterTypes()));
      String previous = names.get(key);
      if (previous != null && !previous.equals(name)) {
        throw new IllegalArgumentException(
            "failed to bind " + method.getName() + ": different names");
      }

      names.put(key, name);
      binds.put(method, Function.bind(lookup, libPath, method, name));
    }

    return binds;
  }

  private static boolean isObjectMethod(Method method) {
    switch (method.getName()) {
      case EQUALS:
        Class<?>[] parameters = method.getParameterTypes();
        return parameters.length == 1 && parameters[0] == Object.class;
      case HASH_CODE:
      case TO_STRING:
        return method.getParameterCount() == 0;
      default:
        return false;
    }
  }

  private static SymbolLookup open(String libPath) {
    try {
      return SymbolLookup.libraryLookup(libPath, Arena.ofAuto());
    } catch (IllegalArgumentException e) {
      throw new IllegalStateException("failed to load " + libPath, e);
    }
  }

  @SuppressWarnings("PMD.UseProperClassLoader")
  private static <T> T proxy(Class<T> type, String libPath, Map<Method, Function> binds) {
    InvocationHandler handler =
        (proxy, method, args) -> {
          if (method.getDeclaringClass() == Object.class) {
            return objectMethod(proxy, method, args, type, libPath);
          }

          if (method.isDefault()) {
            return InvocationHandler.invokeDefault(proxy, method, args);
          }

          return binds.get(method).invoke(args);
        };

    return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, handler));
  }

  private static Object objectMethod(
      Object proxy, Method method, Object[] args, Class<?> type, String libPath) {
    switch (method.getName()) {
      case EQUALS:
        return proxyEquals(proxy, args[0]);
      case HASH_CODE:
        return proxyHashCode(proxy);
      case TO_STRING:
        return proxyToString(type, libPath);
      default:
        throw new AssertionError("failed to handle " + method.getName());
    }
  }

  @SuppressWarnings("PMD.CompareObjectsWithEquals")
  private static boolean proxyEquals(Object proxy, Object other) {
    return proxy == other;
  }

  private static int proxyHashCode(Object proxy) {
    return System.identityHashCode(proxy);
  }

  private static String proxyToString(Class<?> type, String libPath) {
    return type.getName() + "[" + libPath + "]";
  }
}
