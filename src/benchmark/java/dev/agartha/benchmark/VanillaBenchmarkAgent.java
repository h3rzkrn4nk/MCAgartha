package dev.agartha.benchmark;

import java.lang.classfile.ClassFile;
import java.lang.classfile.CodeTransform;
import java.lang.constant.ClassDesc;
import java.lang.constant.MethodTypeDesc;
import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.security.ProtectionDomain;

/** Measurement hook only: no mods, registries, or worldgen changes in the vanilla process. */
public final class VanillaBenchmarkAgent {

    public static void premain(String args, Instrumentation instrumentation) {
        instrumentation.addTransformer(new ClassFileTransformer() {
            @Override
            public byte[] transform(ClassLoader loader, String name, Class<?> redef,
                                    ProtectionDomain domain, byte[] bytes) {
                if (!name.equals("net/minecraft/server/MinecraftServer")) return null;
                return ClassFile.of().transformClass(ClassFile.of().parse(bytes), (builder, element) -> {
                    if (element instanceof java.lang.classfile.MethodModel method
                            && method.methodName().equalsString("tickServer")) {
                        builder.transformMethod(method, java.lang.classfile.MethodTransform.transformingCode(
                                new CodeTransform() {
                                    @Override public void atStart(java.lang.classfile.CodeBuilder code) {
                                        code.aload(0).invokestatic(
                                        ClassDesc.of("dev.agartha.benchmark.BenchmarkAgentHook"), "run",
                                        MethodTypeDesc.ofDescriptor("(Ljava/lang/Object;)V"));
                                    }
                                    @Override public void accept(java.lang.classfile.CodeBuilder code, java.lang.classfile.CodeElement element) { code.with(element); }
                                }));
                    } else builder.with(element);
                });
            }
        });
    }
}
