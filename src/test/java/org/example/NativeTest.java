package org.example;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class NativeTest {
  private static final String PATH = System.getProperty(Main.LIBRARY_PROPERTY);
  private static final String MISSING = PATH + ".missing";
  private static final boolean LINUX = System.getProperty("os.name").startsWith("Linux");
  private static final String LIBM = LINUX ? "libm.so.6" : "/usr/lib/libm.dylib";
  private static final String LIBC = LINUX ? "libc.so.6" : "/usr/lib/libSystem.B.dylib";

  interface Example {
    double calculate(int a, double b, float c);

    long identity64(long value);

    float half(float value);

    @NativeName("store_value")
    void store(int value);

    @NativeName("read_value")
    int read();

    @NativeName("ascii_length")
    long length(String text);
  }

  interface MathLibrary {
    double sqrt(double x);

    double pow(double x, double y);

    double hypot(double x, double y);

    double ceil(double x);
  }

  interface StandardLibrary {
    int abs(int value);

    int getpid();
  }

  @Test
  void proxy() {
    interface Library extends StandardLibrary {
      String toString();

      int hashCode();

      boolean equals(Object other);
    }

    Library first = Native.load(LIBC, Library.class);
    Library second = Native.load(LIBC, Library.class);

    String description = first.toString();
    int hash = first.hashCode();
    boolean equal = first.equals(second);

    assertEquals(Library.class.getName() + "[" + LIBC + "]", description);
    assertEquals(System.identityHashCode(first), hash);
    assertFalse(equal);
  }

  @Test
  void numbers() {
    Example example = Native.load(PATH, Example.class);
    final long value = 5_000_000_000L;

    double result = example.calculate(2, 3.5, 4.0f);
    long identity = example.identity64(value);
    float half = example.half(-2.5f);

    assertEquals(16.0, result);
    assertEquals(value, identity);
    assertEquals(-1.25f, half);
  }

  @Test
  void state() {
    Example example = Native.load(PATH, Example.class);
    final int value = 42;

    example.store(-value);
    int first = example.read();
    example.store(value);
    int second = example.read();

    assertEquals(-value, first);
    assertEquals(value, second);
  }

  @Test
  void libraries() {
    MathLibrary math = Native.load(LIBM, MathLibrary.class);
    StandardLibrary libc = Native.load(LIBC, StandardLibrary.class);

    double root = math.sqrt(16);
    int abs = libc.abs(-42);
    double power = math.pow(2, 10);
    int pid = libc.getpid();
    double distance = math.hypot(3, 4);
    double ceil = math.ceil(3.14);

    assertEquals(4.0, root);
    assertEquals(42, abs);
    assertEquals(1024.0, power);
    assertEquals(ProcessHandle.current().pid(), pid);
    assertEquals(5.0, distance);
    assertEquals(4.0, ceil);
  }

  @ParameterizedTest
  @ValueSource(strings = {"Hello", ""})
  void strings(String text) {
    Example example = Native.load(PATH, Example.class);

    long length = example.length(text);

    assertEquals(text.length(), length);
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"a\0b", "Привет"})
  void invalidStrings(String text) {
    Example example = Native.load(PATH, Example.class);

    IllegalArgumentException error =
        assertThrows(IllegalArgumentException.class, () -> example.length(text));

    assertEquals("failed to encode arg 1: invalid ascii string", error.getMessage());
  }

  static Stream<Arguments> inputs() {
    interface Floor {
      @NativeName("floor")
      double round(double value);
    }

    interface Trunc {
      @NativeName("trunc")
      double round(double value);
    }

    interface Conflict extends Floor, Trunc {}

    interface Parameter {
      long identity64(boolean value);
    }

    interface Result {
      String half(float value);
    }

    return Stream.of(
        Arguments.of(PATH, null, "failed to load: expected interface"),
        Arguments.of(PATH, String.class, "failed to load: expected interface"),
        Arguments.of("", Example.class, "failed to load: missing library"),
        Arguments.of(LIBM, Conflict.class, "failed to bind round: different names"),
        Arguments.of(PATH, Parameter.class, "failed to bind identity64: unsupported boolean"),
        Arguments.of(PATH, Result.class, "failed to bind half: unsupported String"));
  }

  @ParameterizedTest
  @MethodSource("inputs")
  void invalidInput(String libPath, Class<?> type, String message) {
    IllegalArgumentException error =
        assertThrows(IllegalArgumentException.class, () -> Native.load(libPath, type));

    assertEquals(message, error.getMessage());
  }

  static Stream<Arguments> failures() {
    interface Missing {
      int unknown();
    }

    return Stream.of(
        Arguments.of(MISSING, Example.class, "failed to load " + MISSING),
        Arguments.of(PATH, Missing.class, "failed to find unknown in " + PATH));
  }

  @ParameterizedTest
  @MethodSource("failures")
  void loading(String libPath, Class<?> type, String message) {
    IllegalStateException error =
        assertThrows(IllegalStateException.class, () -> Native.load(libPath, type));

    assertEquals(message, error.getMessage());
  }
}
