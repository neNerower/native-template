package org.example;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class NativeTest {
    private final Path path = Path.of(System.getProperty("example.library"));
    private final ExampleLibrary library = Native.load(path, ExampleLibrary.class);

    @Test
    void callsFunctionWithMixedArgumentTypes() {
        assertEquals(16.0, library.calculate(2, 3.5, 4.0f));
    }

    @Test
    void preservesLongOutsideIntRange() {
        assertEquals(5_000_000_000L, library.identity64(5_000_000_000L));
    }

    @Test
    void passesAndReturnsFloat() {
        FloatLibrary floats = Native.load(path, FloatLibrary.class);

        assertEquals(-1.25f, floats.half(-2.5f));
    }

    @Test
    void callsAliasedVoidAndNoArgumentFunctions() {
        library.storeValue(42);
        assertEquals(42, library.readValue());
    }

    @Test
    @EnabledOnOs(OS.LINUX)
    void interleavesRepeatedCallsToSystemAndExampleLibraries() throws IOException, InterruptedException {
        Process clang = new ProcessBuilder("clang", "-print-file-name=libc.so.6")
                .redirectErrorStream(true)
                .start();
        String output = new String(clang.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
        assertEquals(0, clang.waitFor(), output);

        Path libcPath = Path.of(output);
        assumeTrue(libcPath.isAbsolute(), "Clang did not locate glibc");
        StandardLibrary libc = Native.load(libcPath, StandardLibrary.class);

        assertEquals(42, libc.abs(-42));
        assertEquals(16.0, library.calculate(2, 3.5, 4.0f));
        assertEquals(7, libc.abs(-7));
        assertEquals(7.0, library.calculate(1, 2.0, 3.0f));
    }

    @Test
    void rejectsMissingLibrary(@TempDir Path directory) {
        Path missing = directory.resolve(System.mapLibraryName("missing"));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> Native.load(missing, ExampleLibrary.class));

        assertTrue(error.getMessage().contains(missing.toString()), error::getMessage);
    }

    @Test
    void rejectsFileThatIsNotNativeLibrary(@TempDir Path directory) throws IOException {
        Path invalid = Files.writeString(directory.resolve(System.mapLibraryName("invalid")), "invalid library");

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> Native.load(invalid, ExampleLibrary.class));

        assertTrue(error.getMessage().contains(invalid.toString()), error::getMessage);
    }

    @Test
    void reportsMissingNativeSymbolByItsNativeName() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> Native.load(path, MissingSymbolLibrary.class));

        assertTrue(error.getMessage().contains("missing_native_symbol"), error::getMessage);
    }

    @Test
    void rejectsUnsupportedParameterType() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> Native.load(path, UnsupportedParameterLibrary.class));

        assertTrue(error.getMessage().contains("boolean"), error::getMessage);
    }

    @Test
    void rejectsUnsupportedReturnType() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> Native.load(path, UnsupportedReturnLibrary.class));

        assertTrue(error.getMessage().contains("boolean"), error::getMessage);
    }

    private interface FloatLibrary {
        float half(float value);
    }

    private interface StandardLibrary {
        int abs(int value);
    }

    private interface MissingSymbolLibrary {
        @NativeName("missing_native_symbol")
        int missingFunction();
    }

    private interface UnsupportedParameterLibrary {
        float half(boolean value);
    }

    private interface UnsupportedReturnLibrary {
        boolean half(float value);
    }
}
