package dev.agartha.validation;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Reflection by Mojang names, for the shared benchmark workload. A NeoForge game runs with
 * Mojang names, so there the names are used as they are. The official 1.21.1 server jar is
 * obfuscated: the vanilla benchmark agent loads Mojang's published server mappings
 * (ProGuard format) with {@link #useMappings} and every lookup goes through them.
 * Dependency-free: it is loaded from the boot class path in the vanilla process.
 */
public final class BenchmarkReflection {
    /** Obfuscated class name to Mojang name, and the reverse. */
    private static final Map<String, String> MOJANG_CLASS = new HashMap<>();
    private static final Map<String, String> OBF_CLASS = new HashMap<>();
    /** "mojang.Owner#name/arity" to the obfuscated names (overloads of one arity share a key). */
    private static final Map<String, List<String>> METHODS = new HashMap<>();
    /** "mojang.Owner#name" to the obfuscated field name. */
    private static final Map<String, String> FIELDS = new HashMap<>();
    private static volatile boolean mapped;

    private BenchmarkReflection() {}

    /** Loads a ProGuard mapping file (Mojang's server.txt): "a.B -> c:", method lines
     *  "    [1:2:]ret name(args)[:3:4] -> d", field lines "    type name -> e". */
    public static synchronized void useMappings(Path file) throws IOException {
        String owner = null;
        for (String line : Files.readAllLines(file)) {
            if (line.isEmpty() || line.startsWith("#")) continue;
            int arrow = line.indexOf(" -> ");
            if (arrow < 0) continue;
            if (!Character.isWhitespace(line.charAt(0))) {
                owner = line.substring(0, arrow);
                String obf = line.substring(arrow + 4, line.length() - 1);
                MOJANG_CLASS.put(obf, owner);
                OBF_CLASS.put(owner, obf);
                continue;
            }
            String member = line.substring(0, arrow).trim();
            String obf = line.substring(arrow + 4).trim();
            int open = member.indexOf('(');
            if (open < 0) {
                FIELDS.put(owner + "#" + member.substring(member.lastIndexOf(' ') + 1), obf);
                continue;
            }
            String args = member.substring(open + 1, member.indexOf(')'));
            int arity = args.isEmpty() ? 0 : args.split(",").length;
            String head = member.substring(0, open);
            String name = head.substring(head.lastIndexOf(' ') + 1);
            METHODS.computeIfAbsent(owner + "#" + name + "/" + arity, k -> new ArrayList<>()).add(obf);
        }
        mapped = true;
    }

    public static Class<?> type(String mojangName, ClassLoader loader) throws ClassNotFoundException {
        return Class.forName(mapped ? OBF_CLASS.getOrDefault(mojangName, mojangName) : mojangName, true, loader);
    }

    /** A public method by its Mojang name, declared on {@code type} or any supertype. */
    public static Method method(Class<?> type, String name, Class<?>... parameters) throws NoSuchMethodException {
        if (!mapped) return type.getMethod(name, parameters);
        for (Class<?> owner : hierarchy(type)) {
            String mojang = MOJANG_CLASS.getOrDefault(owner.getName(), owner.getName());
            for (String obf : METHODS.getOrDefault(mojang + "#" + name + "/" + parameters.length, List.of())) {
                try {
                    return type.getMethod(obf, parameters);
                } catch (NoSuchMethodException other) {
                    // An overload with other parameter types.
                }
            }
        }
        // Methods of JDK supertypes (toString, Iterable) keep their names.
        return type.getMethod(name, parameters);
    }

    public static Object call(Object target, String name) throws ReflectiveOperationException {
        return method(target.getClass(), name).invoke(target);
    }

    public static Field field(Class<?> type, String name) throws NoSuchFieldException {
        if (!mapped) return type.getField(name);
        String mojang = MOJANG_CLASS.getOrDefault(type.getName(), type.getName());
        return type.getField(FIELDS.getOrDefault(mojang + "#" + name, name));
    }

    private static List<Class<?>> hierarchy(Class<?> type) {
        List<Class<?>> out = new ArrayList<>();
        Set<Class<?>> seen = new HashSet<>();
        Deque<Class<?>> queue = new ArrayDeque<>();
        queue.add(type);
        while (!queue.isEmpty()) {
            Class<?> next = queue.poll();
            if (next == null || !seen.add(next)) continue;
            out.add(next);
            if (next.getSuperclass() != null) queue.add(next.getSuperclass());
            queue.addAll(List.of(next.getInterfaces()));
        }
        return out;
    }
}
