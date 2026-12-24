package org.example;

import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.ValueLayout;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

record Signature(FunctionDescriptor descriptor, List<Integer> strings) {
  private static final Map<Class<?>, ValueLayout> VALUE_LAYOUTS =
      Map.of(
          int.class, ValueLayout.JAVA_INT,
          long.class, ValueLayout.JAVA_LONG,
          float.class, ValueLayout.JAVA_FLOAT,
          double.class, ValueLayout.JAVA_DOUBLE);

  static Signature of(Method method) {
    Class<?>[] types = method.getParameterTypes();
    ValueLayout[] parameters = new ValueLayout[types.length];
    List<Integer> strings = new ArrayList<>();
    for (int i = 0; i < types.length; i++) {
      if (types[i] == String.class) {
        parameters[i] = ValueLayout.ADDRESS;
        strings.add(i);
      } else {
        parameters[i] = getValueLayout(types[i], method);
      }
    }

    Class<?> result = method.getReturnType();
    FunctionDescriptor descriptor =
        result == void.class
            ? FunctionDescriptor.ofVoid(parameters)
            : FunctionDescriptor.of(getValueLayout(result, method), parameters);

    return new Signature(descriptor, List.copyOf(strings));
  }

  private static ValueLayout getValueLayout(Class<?> type, Method method) {
    ValueLayout valueLayout = VALUE_LAYOUTS.get(type);
    if (valueLayout == null) {
      throw new IllegalArgumentException(
          "failed to bind " + method.getName() + ": unsupported " + type.getSimpleName());
    }

    return valueLayout;
  }
}
