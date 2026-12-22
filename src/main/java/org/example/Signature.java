package org.example;

import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.ValueLayout;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

record Signature(FunctionDescriptor descriptor, List<Integer> strings) {
  private static final Map<Class<?>, ValueLayout> NUMERIC_TYPES =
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
        parameters[i] = layout(types[i], method);
      }
    }

    Class<?> result = method.getReturnType();
    FunctionDescriptor descriptor =
        result == void.class
            ? FunctionDescriptor.ofVoid(parameters)
            : FunctionDescriptor.of(layout(result, method), parameters);

    return new Signature(descriptor, List.copyOf(strings));
  }

  private static ValueLayout layout(Class<?> type, Method method) {
    ValueLayout layout = NUMERIC_TYPES.get(type);
    if (layout == null) {
      throw new IllegalArgumentException(
          "failed to bind " + method.getName() + ": unsupported " + type.getSimpleName());
    }

    return layout;
  }
}
