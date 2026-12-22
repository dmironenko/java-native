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
    if (type == null || !type.isInterface()) {
      throw new IllegalArgumentException("failed to load: expected interface");
    }
    if (libPath == null || libPath.isBlank()) {
      throw new IllegalArgumentException("failed to load: missing library");
    }

    Map<Method, Function> functions = bindings(libPath, type);
    return proxy(type, libPath, functions);
  }

  private record Key(String name, List<Class<?>> parameters) {}

  private static Map<Method, Function> bindings(String libPath, Class<?> type) {
    SymbolLookup lookup = open(libPath);
    Map<Key, String> names = new HashMap<>();
    Map<Method, Function> functions = new HashMap<>();

    for (Method method : type.getMethods()) {
      if (!Modifier.isAbstract(method.getModifiers()) || isObjectMethod(method)) {
        continue;
      }

      String name = Function.symbol(method);
      Key key = new Key(method.getName(), List.of(method.getParameterTypes()));
      String previous = names.get(key);
      if (previous != null && !previous.equals(name)) {
        throw new IllegalArgumentException(
            "failed to bind " + method.getName() + ": different names");
      }

      names.put(key, name);
      functions.put(method, Function.bind(lookup, libPath, method, name));
    }

    return functions;
  }

  private static boolean isObjectMethod(Method method) {
    return switch (method.getName()) {
      case EQUALS ->
          method.getParameterCount() == 1 && method.getParameterTypes()[0] == Object.class;
      case HASH_CODE, TO_STRING -> method.getParameterCount() == 0;
      default -> false;
    };
  }

  private static SymbolLookup open(String libPath) {
    try {
      return SymbolLookup.libraryLookup(libPath, Arena.ofAuto());
    } catch (IllegalArgumentException e) {
      throw new IllegalStateException("failed to load " + libPath, e);
    }
  }

  @SuppressWarnings("PMD.UseProperClassLoader")
  private static <T> T proxy(Class<T> type, String libPath, Map<Method, Function> functions) {
    String description = type.getName() + "[" + libPath + "]";
    InvocationHandler handler =
        (proxy, method, args) -> {
          if (method.getDeclaringClass() == Object.class) {
            return objectMethod(proxy, method, args, description);
          }
          if (method.isDefault()) {
            return InvocationHandler.invokeDefault(proxy, method, args);
          }

          return functions.get(method).invoke(args);
        };

    return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, handler));
  }

  @SuppressWarnings("PMD.CompareObjectsWithEquals")
  private static Object objectMethod(
      Object proxy, Method method, Object[] args, String description) {
    return switch (method.getName()) {
      case EQUALS -> proxy == args[0];
      case HASH_CODE -> System.identityHashCode(proxy);
      case TO_STRING -> description;
      default -> throw new AssertionError("failed to handle " + method.getName());
    };
  }
}
