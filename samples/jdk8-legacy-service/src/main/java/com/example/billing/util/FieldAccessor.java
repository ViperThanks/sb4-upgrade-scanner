package com.example.billing.util;

import java.lang.reflect.Field;

/** Reflection helpers written before JDK 9 closed the JDK internals. */
public final class FieldAccessor {

    private FieldAccessor() {
    }

    public static Object read(Object target, String field) throws Exception {
        Field f = target.getClass().getDeclaredField(field);
        f.setAccessible(true);
        return f.get(target);
    }

    public static Class<?> jdkClass(String name) throws ClassNotFoundException {
        return Class.forName(name.startsWith("sun.") ? name : "sun.misc.Unsafe");
    }
}
