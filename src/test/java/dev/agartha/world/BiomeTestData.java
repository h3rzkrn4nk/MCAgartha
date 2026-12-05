package dev.agartha.world;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.datafixers.util.Pair;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderOwner;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;

/** The mod's real worldgen data, read from the source tree, and a biome source built from it. */
final class BiomeTestData {
    static final Path RESOURCES = Path.of(System.getProperty("agartha.resources", "src/main/resources"));
    static final Path DATA = RESOURCES.resolve("data/agartha");
    static final Path DIMENSION = DATA.resolve("dimension/agartha.json");
    static final Path BIOMES = DATA.resolve("worldgen/biome");

    /** Axis order of {@link Entry#ranges()}. */
    static final List<String> AXES = List.of("temperature", "humidity", "continentalness", "erosion", "depth", "weirdness");
    static final int T = 0, H = 1, C = 2, E = 3, D = 4, W = 5;

    /** One climate entry of the dimension's biome source: [min, max] per axis, plus offset. */
    record Entry(int index, String biome, float[][] ranges, float offset) {
        String path() { return ResourceLocation.parse(biome).getPath(); }
        float min(int axis) { return ranges[axis][0]; }
        float max(int axis) { return ranges[axis][1]; }
    }

    private static List<Entry> entries;
    private static AgarthaBiomeSource source;
    private static final Map<String, Holder<Biome>> HOLDERS = new LinkedHashMap<>();
    private static final HolderOwner<Biome> OWNER = new HolderOwner<>() {};

    private BiomeTestData() {}

    static JsonObject read(Path path) {
        try {
            return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** A vanilla data file from the Minecraft jar on the test classpath, or null. */
    static JsonObject vanilla(String path) {
        try (InputStream in = BiomeTestData.class.getClassLoader().getResourceAsStream("data/minecraft/" + path)) {
            return in == null ? null : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** A data file named by a namespaced id: {@code kind} is e.g. "worldgen/biome". Null if missing. */
    static JsonObject resolve(String kind, String id) {
        ResourceLocation identifier = ResourceLocation.parse(id);
        if (identifier.getNamespace().equals("minecraft")) {
            Path override = RESOURCES.resolve("data/minecraft/" + kind + "/" + identifier.getPath() + ".json");
            return Files.exists(override) ? read(override) : vanilla(kind + "/" + identifier.getPath() + ".json");
        }
        Path file = RESOURCES.resolve("data/" + identifier.getNamespace() + "/" + kind + "/" + identifier.getPath() + ".json");
        return Files.exists(file) ? read(file) : null;
    }

    static synchronized List<Entry> entries() {
        if (entries != null) return entries;
        JsonObject source = read(DIMENSION).getAsJsonObject("generator").getAsJsonObject("biome_source");
        List<Entry> list = new ArrayList<>();
        int index = 0;
        for (JsonElement element : source.getAsJsonArray("biomes")) {
            JsonObject object = element.getAsJsonObject();
            JsonObject parameters = object.getAsJsonObject("parameters");
            float[][] ranges = new float[AXES.size()][];
            for (int axis = 0; axis < AXES.size(); axis++) {
                JsonElement value = parameters.get(AXES.get(axis));
                ranges[axis] = value == null ? null : value.isJsonArray()
                        ? new float[]{value.getAsJsonArray().get(0).getAsFloat(), value.getAsJsonArray().get(1).getAsFloat()}
                        : new float[]{value.getAsFloat(), value.getAsFloat()};
            }
            float offset = parameters.has("offset") ? parameters.get("offset").getAsFloat() : Float.NaN;
            list.add(new Entry(index++, object.get("biome").getAsString(), ranges, offset));
        }
        return entries = List.copyOf(list);
    }

    static String biomeSourceType() {
        return read(DIMENSION).getAsJsonObject("generator").getAsJsonObject("biome_source").get("type").getAsString();
    }

    static synchronized Holder<Biome> holder(String id) {
        return HOLDERS.computeIfAbsent(id, key -> Holder.Reference.createStandAlone(OWNER,
                ResourceKey.create(Registries.BIOME, ResourceLocation.parse(key))));
    }

    static Climate.ParameterList<Holder<Biome>> parameterList() {
        return new Climate.ParameterList<>(entries().stream().map(e -> Pair.of(Climate.parameters(
                Climate.Parameter.span(e.min(T), e.max(T)), Climate.Parameter.span(e.min(H), e.max(H)),
                Climate.Parameter.span(e.min(C), e.max(C)), Climate.Parameter.span(e.min(E), e.max(E)),
                Climate.Parameter.span(e.min(D), e.max(D)), Climate.Parameter.span(e.min(W), e.max(W)),
                e.offset()), holder(e.biome()))).toList());
    }

    /** The biome source the dimension decodes to, built from the same climate entries. */
    static synchronized AgarthaBiomeSource source() {
        return source != null ? source : (source = new AgarthaBiomeSource(parameterList()));
    }

    static String path(Holder<Biome> biome) {
        return biome.unwrapKey().orElseThrow().location().getPath();
    }

    static String select(double t, double h, double c, double e, double d, double w) {
        return path(source().biomeAtClimate(target(t, h, c, e, d, w)));
    }

    static Climate.TargetPoint target(double t, double h, double c, double e, double d, double w) {
        return Climate.target((float) t, (float) h, (float) c, (float) e, (float) d, (float) w);
    }

    /** Depth for block Y, from the noise router: clamp(-1.5 + 0.015 y, -1, 1). */
    static double depthAt(double y) {
        return Math.clamp(-1.5 + 0.015 * y, -1.0, 1.0);
    }

    /** A climate value as the game stores it: Climate.quantizeCoord truncates toward zero. */
    static long q(double value) {
        return Climate.quantizeCoord((float) value);
    }

    /** Which partition AgarthaBiomeSource puts a biome in. */
    static String partition(String path) {
        if (AgarthaBiomeSource.OCEANS.contains(path)) return "ocean";
        if (AgarthaBiomeSource.COASTS.contains(path)) return "coast";
        if (AgarthaBiomeSource.CAVES.contains(path)) return "cave";
        return "inland";
    }

    static double unquantize(long value) {
        return Climate.unquantizeCoord(value);
    }

    /** Agartha biome file names (without .json). */
    static List<String> biomeFiles() {
        try (Stream<Path> files = Files.list(BIOMES)) {
            return files.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".json"))
                    .map(n -> n.substring(0, n.length() - 5)).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Uniform random climate samples: [t, h, c, e, d, w]. Fixed seed, so failures reproduce. */
    static final class Samples {
        private final SplittableRandom random;
        Samples(long seed) { random = new SplittableRandom(seed); }
        double between(double min, double max) { return min + (max - min) * random.nextDouble(); }
        double climate() { return between(-1.0, 1.0); }
    }
}
