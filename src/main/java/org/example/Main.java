package org.example;

import java.nio.file.Path;

public class Main {
    public static void main(String[] args) {
        Path path = Path.of(System.getProperty("example.library"));
        System.out.println("Тестовая библиотека: " + path);

        ExampleLibrary library = Native.load(path, ExampleLibrary.class);
        double result = library.calculate(2, 3.5, 4.0f);
        System.out.println("calculate(2, 3.5, 4.0f) = " + result);

        long largeValue = 5_000_000_000L;
        System.out.println("identity64(" + largeValue + ") = " + library.identity64(largeValue));

        int storedValue = 42;
        library.store_value(storedValue);
        System.out.println("store_value(" + storedValue + ")");
        System.out.println("read_value() = " + library.read_value());
    }
}
