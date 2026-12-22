package org.example;

public class Main {
  static final String LIBRARY_PROPERTY = "example.library";

  interface Example {
    double calculate(int a, double b, float c);
  }

  public static void main(String[] args) {
    String libPath = System.getProperty(LIBRARY_PROPERTY);
    Example lib = Native.load(libPath, Example.class);

    double result = lib.calculate(2, 3.5, 4.0f);

    System.out.println("calculate(2, 3.5, 4.0f) = " + result);
  }
}
