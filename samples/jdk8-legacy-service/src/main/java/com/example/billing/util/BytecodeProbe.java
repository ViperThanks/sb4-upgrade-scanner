package com.example.billing.util;

import javassist.ClassPool;
import javassist.CtClass;
import net.sf.cglib.proxy.Enhancer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;

/** Hot-reload probe from the operations toolkit; reads class files with three different libraries. */
public final class BytecodeProbe {

    private BytecodeProbe() {
    }

    public static int classVersion(byte[] classFile) throws Exception {
        ClassReader reader = new ClassReader(classFile);
        ClassWriter writer = new ClassWriter(0);
        reader.accept(writer, 0);
        return reader.readShort(classFile.length - 4);
    }

    public static Object proxy(Class<?> type) {
        Enhancer enhancer = new Enhancer();
        enhancer.setSuperclass(type);
        return enhancer.create();
    }

    public static CtClass load(String name) throws Exception {
        return ClassPool.getDefault().get(name);
    }
}
