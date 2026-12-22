package org.example;

import java.lang.foreign.Arena;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.invoke.MethodHandle;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;

record Function(MethodHandle handle, List<Integer> strings) {
  private static final char NULL_CHAR = '\0';
  private static final int ASCII_MAX = 127;

  static String symbol(Method method) {
    NativeName annotation = method.getAnnotation(NativeName.class);
    if (annotation == null) {
      return method.getName();
    }

    String name = annotation.value();
    if (name.isBlank() || name.indexOf(NULL_CHAR) >= 0) {
      throw new IllegalArgumentException("failed to bind " + method.getName() + ": invalid name");
    }
    return name;
  }

  static Function bind(SymbolLookup lookup, String libPath, Method method, String name) {
    Signature signature = Signature.of(method);

    Optional<MemorySegment> address = lookup.find(name);
    if (address.isEmpty()) {
      throw new IllegalStateException("failed to find " + name + " in " + libPath);
    }

    MethodHandle handle =
        Linker.nativeLinker().downcallHandle(address.get(), signature.descriptor());
    return new Function(handle, signature.strings());
  }

  Object invoke(Object[] args) throws Throwable {
    if (strings.isEmpty()) {
      return handle.invokeWithArguments(args);
    }

    try (Arena arena = Arena.ofConfined()) {
      Object[] converted = args.clone();
      for (int index : strings) {
        converted[index] = encode(arena, (String) args[index], index);
      }

      return handle.invokeWithArguments(converted);
    }
  }

  private static MemorySegment encode(Arena arena, String text, int index) {
    if (text == null || !valid(text)) {
      throw new IllegalArgumentException(
          "failed to encode arg " + (index + 1) + ": invalid ascii string");
    }

    return arena.allocateFrom(text);
  }

  private static boolean valid(String text) {
    for (int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      if (c == NULL_CHAR || c > ASCII_MAX) {
        return false;
      }
    }

    return true;
  }
}
