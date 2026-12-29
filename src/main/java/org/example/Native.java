package org.example;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public final class Native {
    private Native() {
    }

    public static <T> T load(Path path, Class<T> api) {
        if (!api.isInterface()) {
            throw new IllegalArgumentException("Expected an interface: " + api.getName());
        }

        SymbolLookup symbols = SymbolLookup.libraryLookup(path, Arena.global());
        Linker linker = Linker.nativeLinker();
        Map<Method, MethodHandle> handles = new HashMap<>();

        for (Method method : api.getMethods()) {
            if (Modifier.isStatic(method.getModifiers())) {
                continue;
            }

            ValueLayout[] parameterLayouts = Arrays.stream(method.getParameterTypes())
                    .map(Native::layoutFor)
                    .toArray(ValueLayout[]::new);

            Class<?> returnType = method.getReturnType();
            FunctionDescriptor descriptor = (returnType == void.class)
                    ? FunctionDescriptor.ofVoid(parameterLayouts)
                    : FunctionDescriptor.of(layoutFor(returnType), parameterLayouts);

            String symbolName = Optional.ofNullable(method.getAnnotation(NativeName.class))
                .map(NativeName::value)
                .orElse(method.getName());
            MemorySegment symbol = symbols.find(symbolName).orElseThrow(() ->
                    new IllegalArgumentException("Symbol " + symbolName + " not found in " + path));
            handles.put(method, linker.downcallHandle(symbol, descriptor));
        }

        return api.cast(Proxy.newProxyInstance(api.getClassLoader(), new Class<?>[]{api},
            (proxy, method, args) -> handles.get(method).invokeWithArguments(args)));
    }

    private static ValueLayout layoutFor(Class<?> type) {
        if (type == int.class) {
            return ValueLayout.JAVA_INT;
        }
        if (type == long.class) {
            return ValueLayout.JAVA_LONG;
        }
        if (type == double.class) {
            return ValueLayout.JAVA_DOUBLE;
        }
        if (type == float.class) {
            return ValueLayout.JAVA_FLOAT;
        }
        throw new IllegalArgumentException("Unsupported native type: " + type.getTypeName());
    }
}
