package org.example;

public class Main {
  static final String LIBRARY_PROPERTY = "example.library";

  static final String LIBM = "/usr/lib/libm.dylib";
  static final String LIBC = "/usr/lib/libSystem.B.dylib";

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

  interface MathLib {
    double ceil(double x);
  }

  interface STDLib {
    int abs(int value);
  }

  public static void main(String[] args) {
    String libPath = System.getProperty(LIBRARY_PROPERTY);
    Example lib = Native.load(libPath, Example.class);
    MathLib math = Native.load(LIBM, MathLib.class);
    STDLib libc = Native.load(LIBC, STDLib.class);

    System.out.println("example.c");
    System.out.println("calculate(2, 3.5, 4.0f) = " + lib.calculate(2, 3.5, 4.0f));
    System.out.println("identity64(5000000000) = " + lib.identity64(5_000_000_000L));
    System.out.println("half(-2.5f) = " + lib.half(-2.5f));
    System.out.println("ascii_length(\"hello\") = " + lib.length("hello"));

    lib.store(10);
    System.out.println("store_value(10)");
    System.out.println("read_value() = " + lib.read());

    System.out.println();
    System.out.println("math.h");
    System.out.println("ceil(3.14) = " + math.ceil(3.14));

    System.out.println();
    System.out.println("stdlib.h");
    System.out.println("abs(-10) = " + libc.abs(-10));
  }
}
