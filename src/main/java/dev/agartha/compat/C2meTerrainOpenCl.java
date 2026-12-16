package dev.agartha.compat;

import dev.agartha.world.CoastCliffMarginDensity;
import dev.agartha.world.ColumnCacheDensity;
import dev.agartha.world.ContourDistanceDensity;
import dev.agartha.world.GuardedCaveDensity;
import dev.agartha.world.SmoothBandDensity;
import dev.agartha.world.StagedNoiseDensity;
import dev.agartha.world.TerrainBlendDensity;
import dev.agartha.world.VolcanoConeDensity;
import it.unimi.dsi.fastutil.objects.Reference2IntLinkedOpenHashMap;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.DensityFunction;
import org.jspecify.annotations.Nullable;

/** Optional bridge to C2ME's terrain compiler. No C2ME classes are linked on the CPU path. */
public final class C2meTerrainOpenCl {
    private static final boolean ENABLED = Boolean.getBoolean("agartha.terrain.opencl");
    private static final String DELEGATE = "com.ishland.c2me.opts.dfc.common.ast.misc.DelegateNode";
    private static final String CONSTANT_BLOB = "com.ishland.c2me.opts.accel.opencl.common.gen.CLDataUtil$ConstantBlob";

    private C2meTerrainOpenCl() {}

    public static @Nullable String emit(Object node, Object context, String target) {
        if (!ENABLED || !node.getClass().getName().equals(DELEGATE)) return null;
        try {
            Api api = API.get(context.getClass());
            Object density = api.delegate.invoke(node);
            if (isColumn(density)) {
                int slot = (int) api.allocDynamic.invoke(api.global.invoke(context), density);
                return """
                        global const int *column = df_data_offset_global(ctx.rw_data, %d);
                        const int columnX = ctx.x - column[0];
                        const int columnZ = ctx.z - column[1];
                        const int stride = column[2];
                        const int width = column[3];
                        if (columnX < 0 || columnZ < 0 || (columnX %% stride) != 0 || (columnZ %% stride) != 0
                                || columnX / stride >= width || columnZ / stride >= width) {
                            __builtin_trap();
                        }
                        global const double *samples = (global const double *)(column + 4);
                        %s = samples[(columnX / stride) * width + columnZ / stride];
                        """.formatted(slot, target);
            }
            if (density instanceof StagedNoiseDensity noise) {
                return target + " = " + api.value(context, noise.fullNoise()) + ";\n";
            }
            if (density instanceof SmoothBandDensity band) return emitBand(api, context, target, band);
            if (density instanceof TerrainBlendDensity blend) return emitBlend(api, context, target, blend);
            if (density instanceof GuardedCaveDensity cave) return emitCave(api, context, target, cave);
            return null;
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Could not compile Agartha terrain with this C2ME version", error);
        }
    }

    private static String emitBand(Api api, Object context, String target, SmoothBandDensity band)
            throws ReflectiveOperationException {
        String input = api.value(context, band.input());
        String rising = ramp("rising", input, band.aLo(), band.aScale());
        if (band.bScale() == 0) return rising + target + " = rising;\n";
        return rising + ramp("falling", input, band.bLo(), band.bScale())
                + target + " = rising * (1.0 - falling);\n";
    }

    private static String ramp(String name, String input, double start, double scale) {
        return "double " + name + " = clamp(" + literal(scale) + " * (" + input + " - "
                + literal(start) + "), 0.0, 1.0);\n" + name + " = " + name + " * " + name
                + " * (3.0 - (2.0 * " + name + "));\n";
    }

    private static String emitBlend(Api api, Object context, String target, TerrainBlendDensity blend)
            throws ReflectiveOperationException {
        String alpha = api.value(context, blend.alpha());
        String from = api.value(context, blend.from());
        Object endContext = api.fork.invoke(context);
        String to = api.value(endContext, blend.to());
        String end = blend.lowerOnly() ? "fmin(" + from + ", " + to + ")" : to;
        return """
                const double weight = clamp(%s, 0.0, 1.0);
                %s = %s;
                if (weight != 0.0) {
                    %s
                    %s = %s + (%s - %s) * weight;
                }
                """.formatted(alpha, target, from, api.body.invoke(endContext), target, from, end, from);
    }

    private static String emitCave(Api api, Object context, String target, GuardedCaveDensity cave)
            throws ReflectiveOperationException {
        String terrain = api.value(context, cave.terrain());
        Object landContext = api.fork.invoke(context);
        String continents = api.value(landContext, cave.continents());
        Object caveContext = api.fork.invoke(landContext);
        String noise = api.value(caveContext, cave.caves());
        Object boundContext = api.fork.invoke(caveContext);
        String bound = cave.boostBound().isPresent() ? api.value(boundContext, cave.boostBound().get()) : null;
        Object boostContext = api.fork.invoke(boundContext);
        String boost = api.value(boostContext, cave.boost());
        Object tunnelContext = api.fork.invoke(caveContext);
        String tunnels = api.value(tunnelContext, cave.tunnels());
        String threshold = literal(cave.caveThreshold());
        String boostTest = api.body.invoke(boostContext) + """
                const double chamber = %s + %s;
                if (chamber >= %s && chamber < 1000000.0) %s = -1.0;
                """.formatted(noise, boost, threshold, target);
        if (bound != null) {
            boostTest = api.body.invoke(boundContext) + "if (" + noise + " + " + bound + " >= " + threshold
                    + ") {\n" + boostTest + "}\n";
        }
        // Keep the tunnel branch lazy, including when the terrain's original value is -1.
        return """
                %s = %s;
                if (ctx.y >= %d && ctx.y < %d && %s >= %s && %s < 1000000.0) {
                    %s
                    if (!(%s >= -1000000.0 && %s < %s)) {
                        %s
                        if (%s < 1000000.0) {
                            if (%s >= %s) {
                                %s = -1.0;
                            } else {
                                if (%s + %s >= %s) {
                                    %s
                                }
                                if (%s != -1.0) {
                                    %s
                                    if (%s >= 0.0) %s = -1.0;
                                }
                            }
                        }
                    }
                }
                """.formatted(target, terrain, cave.minY(), cave.maxY(), terrain, literal(cave.minCover()), terrain,
                api.body.invoke(landContext), continents, continents, literal(cave.landStart()),
                api.body.invoke(caveContext), noise, noise, threshold, target, noise, literal(cave.maxBoost()),
                threshold, boostTest, target, api.body.invoke(tunnelContext), tunnels, target);
    }

    private static String literal(double number) {
        if (!Double.isFinite(number)) throw new IllegalArgumentException("Expected a finite terrain parameter");
        return Double.toHexString(number);
    }

    public static Reference2IntLinkedOpenHashMap<Object> prepareColumns(
            Reference2IntLinkedOpenHashMap<Object> offsets, ChunkPos origin, int chunks, int stride) {
        if (!ENABLED) return offsets;
        Reference2IntLinkedOpenHashMap<Object> result = null;
        for (var entry : offsets.reference2IntEntrySet()) {
            if (!isColumn(entry.getKey())) continue;
            DensityFunction density = (DensityFunction) entry.getKey();
            if (result == null) result = new Reference2IntLinkedOpenHashMap<>(offsets);
            byte[] data = sampleColumns(density, origin, chunks, stride);
            result.removeInt(entry.getKey());
            result.put(newBlob(data), entry.getIntValue());
        }
        return result == null ? offsets : result;
    }

    private static boolean isColumn(Object density) {
        return density instanceof ColumnCacheDensity || density instanceof VolcanoConeDensity
                || density instanceof CoastCliffMarginDensity || density instanceof ContourDistanceDensity;
    }

    /**
     * C2ME normally passes NULL to the aquifer's unblended climate sampler. Agartha's depth
     * expression needs the same column buffer there as it does in the terrain kernel.
     */
    public static String bindAquiferColumns(String source, Reference2IntLinkedOpenHashMap<Object> offsets) {
        // C2ME first exposes the generated functions alone, then prepends its shared kernel source.
        if (!source.contains("double __aquifer_getQ(")
                || source.contains("unblendedNoisePos = make_sample_int32_ctx(const_data, rw_data,")
                || offsets.keySet().stream().noneMatch(C2meTerrainOpenCl::isColumn)) return source;
        StringBuilder patched = new StringBuilder(source);
        replaceOnce(patched, "__aquifer_getFluidBlockY(global const void * restrict const const_data,",
                "__aquifer_getFluidBlockY(global const void * restrict const const_data, global void * restrict const rw_data,");
        replaceOnce(patched, "unblendedNoisePos = make_sample_int32_ctx(const_data, NULL,",
                "unblendedNoisePos = make_sample_int32_ctx(const_data, rw_data,");
        replaceOnce(patched, "__aquifer_getFluidBlockY(const_data, blockX,",
                "__aquifer_getFluidBlockY(const_data, (global void *)rw_data, blockX,");
        return patched.toString();
    }

    private static void replaceOnce(StringBuilder source, String from, String to) {
        int position = source.indexOf(from);
        if (position < 0 || source.indexOf(from, position + from.length()) >= 0) {
            throw new IllegalStateException("Unsupported C2ME OpenCL aquifer template");
        }
        source.replace(position, position + from.length(), to);
    }

    private static byte[] sampleColumns(DensityFunction density, ChunkPos origin, int chunks, int stride) {
        // The terrain batch evaluates aquifer cells just outside its block rectangle.
        // The surface-only pass samples on the biome grid and needs only the inclusive far edge.
        int padding = stride == 1 ? 16 : 0;
        int startX = origin.getMinBlockX() - padding;
        int startZ = origin.getMinBlockZ() - padding;
        int width = (chunks * 16 + 2 * padding) / stride + 1;
        ByteBuffer data = ByteBuffer.allocate(16 + width * width * Double.BYTES).order(ByteOrder.nativeOrder());
        data.putInt(startX).putInt(startZ).putInt(stride).putInt(width);
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                data.putDouble(density.compute(new DensityFunction.SinglePointContext(
                        startX + x * stride, 0, startZ + z * stride)));
            }
        }
        return data.array();
    }

    private static Object newBlob(byte[] data) {
        try {
            return Blob.CONSTRUCTOR.newInstance(data, Double.BYTES);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Could not upload Agartha's OpenCL column data", error);
        }
    }

    private static final class Blob {
        static final Constructor<?> CONSTRUCTOR;

        static {
            try {
                CONSTRUCTOR = Class.forName(CONSTANT_BLOB).getConstructor(byte[].class, int.class);
            } catch (ReflectiveOperationException error) {
                throw new IllegalStateException("C2ME's OpenCL buffer interface is unavailable", error);
            }
        }
    }

    private static final ClassValue<Api> API = new ClassValue<>() {
        @Override protected Api computeValue(Class<?> type) {
            try {
                return new Api(type.getClassLoader());
            } catch (ReflectiveOperationException error) {
                throw new IllegalStateException("C2ME's OpenCL compiler interface is unavailable", error);
            }
        }
    };

    private static final class Api {
        private static final String DFC = "com.ishland.c2me.opts.dfc.common.";
        final Method delegate, toAst, optimize, optimized, newVar, getVar, fork, body, global, allocDynamic;

        Api(ClassLoader loader) throws ReflectiveOperationException {
            Class<?> ast = loader.loadClass(DFC + "ast.AstNode");
            Class<?> function = loader.loadClass(DFC + "gen.opencl.OpenCLCGenFunctionContext");
            delegate = loader.loadClass(DELEGATE).getMethod("getDelegate");
            toAst = loader.loadClass(DFC + "ast.McToAst").getMethod("toAst", DensityFunction.class);
            optimize = loader.loadClass(DFC + "ast.opto.OptoPasses").getMethod("optimizeOCL", ast);
            optimized = optimize.getReturnType().getMethod("optimized");
            newVar = function.getMethod("newVarF64", ast);
            getVar = function.getMethod("getDelegateVar", newVar.getReturnType());
            fork = function.getMethod("fork");
            body = function.getMethod("getBody");
            global = function.getMethod("getGlobalContext");
            allocDynamic = global.getReturnType().getMethod("allocGlobalDynamicData", Object.class);
        }

        String value(Object context, DensityFunction density) throws ReflectiveOperationException {
            Object ast = optimized.invoke(optimize.invoke(null, toAst.invoke(null, density)));
            return (String) getVar.invoke(context, newVar.invoke(context, ast));
        }
    }
}
