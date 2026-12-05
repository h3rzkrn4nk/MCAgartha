package dev.agartha.benchmark;

import dev.agartha.validation.BenchmarkReflection;
import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.ProtectionDomain;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Measurement hook only: no mods, registries, or worldgen changes in the vanilla process.
 * The agent argument is Mojang's server mappings (server.txt) for the official, obfuscated
 * 1.21.1 server: the hook goes in front of MinecraftServer.tickServer (whose class keeps its
 * name; the method does not), and BenchmarkReflection maps the workload's lookups.
 * Java 21 has no class-file API, so the transform uses ASM (shaded into the agent jar).
 */
public final class VanillaBenchmarkAgent {
    private static final String SERVER = "net/minecraft/server/MinecraftServer";
    private static final String TICK_DESCRIPTOR = "(Ljava/util/function/BooleanSupplier;)V";

    public static void premain(String args, Instrumentation instrumentation) throws Exception {
        String tickServer = "tickServer";
        if (args != null && !args.isBlank()) {
            Path mappings = Path.of(args);
            if (!Files.isRegularFile(mappings)) throw new IllegalArgumentException("No server mappings at " + mappings);
            BenchmarkReflection.useMappings(mappings);
            tickServer = obfuscatedTickServer(mappings);
        }
        String target = tickServer;
        instrumentation.addTransformer(new ClassFileTransformer() {
            @Override
            public byte[] transform(ClassLoader loader, String name, Class<?> redefined,
                                    ProtectionDomain domain, byte[] bytes) {
                if (!SERVER.equals(name)) return null;
                ClassReader reader = new ClassReader(bytes);
                ClassWriter writer = new ClassWriter(reader, 0);
                boolean[] hooked = {false};
                reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
                    @Override
                    public MethodVisitor visitMethod(int access, String method, String descriptor, String signature,
                                                     String[] exceptions) {
                        MethodVisitor visitor = super.visitMethod(access, method, descriptor, signature, exceptions);
                        if (!method.equals(target) || !descriptor.equals(TICK_DESCRIPTOR)) return visitor;
                        hooked[0] = true;
                        return new MethodVisitor(Opcodes.ASM9, visitor) {
                            @Override
                            public void visitCode() {
                                super.visitCode();
                                // BenchmarkAgentHook.run(this); the frame's stack (max 1) fits it.
                                super.visitVarInsn(Opcodes.ALOAD, 0);
                                super.visitMethodInsn(Opcodes.INVOKESTATIC, "dev/agartha/benchmark/BenchmarkAgentHook",
                                        "run", "(Ljava/lang/Object;)V", false);
                            }

                            @Override
                            public void visitMaxs(int maxStack, int maxLocals) {
                                super.visitMaxs(Math.max(maxStack, 1), maxLocals);
                            }
                        };
                    }
                }, 0);
                if (!hooked[0]) throw new IllegalStateException("MinecraftServer has no " + target + TICK_DESCRIPTOR);
                return writer.toByteArray();
            }
        });
    }

    /** tickServer's obfuscated name: the mapping line of MinecraftServer's
     *  "void tickServer(java.util.function.BooleanSupplier)". */
    private static String obfuscatedTickServer(Path mappings) throws java.io.IOException {
        boolean inServer = false;
        for (String line : Files.readAllLines(mappings)) {
            if (line.isBlank() || line.startsWith("#")) continue;
            if (!line.startsWith(" ")) {
                inServer = line.startsWith("net.minecraft.server.MinecraftServer -> ");
                continue;
            }
            if (inServer && line.contains("void tickServer(java.util.function.BooleanSupplier)")) {
                return line.substring(line.indexOf(" -> ") + 4).trim();
            }
        }
        throw new IllegalStateException("tickServer not in " + mappings);
    }
}
