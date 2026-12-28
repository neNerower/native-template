package org.example;

public interface ExampleLibrary {
    double calculate(int a, double b, float c);

    long identity64(long value);

    @NativeName("store_value")
    void storeValue(int value);

    @NativeName("read_value")
    int readValue();
}
