package dev.agartha.config;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import dev.agartha.command.AgarthaCommands;
import net.neoforged.fml.loading.FMLPaths;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Startup settings are frozen together, before registry objects take their defaults. */
public final class Tuning {
    private static final List<Runnable> refresh = new java.util.concurrent.CopyOnWriteArrayList<>();
    final Set<String> live = new HashSet<>();
    private static volatile Map<String, Number> active = Map.of();
    private final ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
    private final Map<String, ModConfigSpec.ConfigValue<?>> settings = new LinkedHashMap<>();
    private final Map<String, JsonElement> files = new HashMap<>();
    private final List<Field> fields = new ArrayList<>();
    private record Field(String file, String path, String key) {}

    final ModConfigSpec spec;

    Tuning() {
        TuningDefaults.define(this);
        readData();
        spec = builder.build();
    }

    public static void register(IEventBus bus, ModContainer container) {
        Tuning t = new Tuning();
        var spec = t.spec;
        container.registerConfig(ModConfig.Type.STARTUP, spec, "agartha-tuning.toml");
        AgarthaCommands.setBalanceReload(() -> {
            try (var input = java.nio.file.Files.newBufferedReader(FMLPaths.CONFIGDIR.get().resolve("agartha-tuning.toml"))) {
                t.reload(new TomlParser().parse(input));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
        Map<String, Number> numbers = new HashMap<>();
        t.settings.forEach((key, setting) -> {
            if (setting.get() instanceof Number n) numbers.put(key, n);
        });
        active = Map.copyOf(numbers);
        Map<String, byte[]> overrides = t.overrides(key -> t.settings.get(key).get());
        t.files.clear();
        t.fields.clear();
        if (!overrides.isEmpty()) bus.addListener(new TuningPack(overrides)::find);
    }

    public static void onReload(Runnable action) {
        refresh.add(action);
    }

    void reload(CommentedConfig config) {
        if (!spec.isCorrect(config)) throw new IllegalArgumentException("Invalid Agartha settings");
        Map<String, Number> next = new HashMap<>(active);
        for (String key : live) {
            Object value = config.get(key);
            if (!(value instanceof Number n) || !Double.isFinite(n.doubleValue()))
                throw new IllegalArgumentException(key);
            next.put(key, n);
        }
        active = Map.copyOf(next);
        refresh.forEach(Runnable::run);
    }

    public static int value(String key, int fallback) { return active.getOrDefault(key, fallback).intValue(); }
    public static long value(String key, long fallback) { return active.getOrDefault(key, fallback).longValue(); }
    public static float value(String key, float fallback) { return active.getOrDefault(key, fallback).floatValue(); }
    public static double value(String key, double fallback) { return active.getOrDefault(key, fallback).doubleValue(); }

    void add(String key, Object initial) {
        String[] parts = key.split("\\.");
        for (int i = 0; i < parts.length - 1; i++) builder.push(parts[i]);
        String name = parts[parts.length - 1];
        boolean glyph = key.startsWith("magic.glyph.");
        boolean ritual = key.startsWith("magic.ritual.") && parts.length > 3;
        boolean signed = key.startsWith("world_data.") || name.startsWith("standing_");
        boolean probability = name.endsWith("probability") || name.endsWith("_fraction")
                || name.endsWith("_chance") && !(initial instanceof Integer);
        if (!glyph && !ritual && !key.startsWith("world_data."))
            builder.translation("agartha.configuration.tuning." + key);
        builder.gameRestart();
        ModConfigSpec.ConfigValue<?> setting = switch (initial) {
            case Boolean b -> builder.define(name, b.booleanValue());
            case Integer i -> {
                int min = signed || i < 0 ? Integer.MIN_VALUE : 0;
                if (i > 0 && name.matches(".*(ticks|cycle|interval|duration|limit|spacing|radius|chance|period|step|level|count|sessions)$")) min = 1;
                if (ritual && name.startsWith("standing_")) yield builder.defineInRange(name, i.intValue(), -100, 100);
                if (ritual && name.endsWith("_count")) yield builder.defineInRange(name, i.intValue(), 1, name.startsWith("extra_blocks") ? 32 : 64);
                if (glyph || ritual) yield switch (name) {
                    case "tier", "requires_tier" -> builder.defineInRange(name, i.intValue(), 0, 5);
                    case "cooldown", "duration" -> builder.defineInRange(name, i.intValue(), ritual ? 1 : 0, 72000);
                    case "cooldown_ticks" -> builder.defineInRange(name, i.intValue(), 1, 720000);
                    case "attunement" -> builder.defineInRange(name, i.intValue(), 0, 1000);
                    default -> builder.defineInRange(name, i.intValue(), 0, 32);
                };
                yield switch (name) {
                    case "water_route_count", "max_mastery", "max_tier", "crystal_max_charge" -> builder.defineInRange(name, i.intValue(), 1, i.intValue());
                    case "platform_light", "glow_light" -> builder.defineInRange(name, i.intValue(), 0, 15);
                    case "water_route_marker_keep" -> builder.defineInRange(name, i.intValue(), 1, 1000);
                    case "satchel_max_slots" -> builder.defineInRange(name, i.intValue(), 9, 54);
                    default -> builder.defineInRange(name, i.intValue(), min, Integer.MAX_VALUE);
                };
            }
            case Long l -> builder.defineInRange(name, l.longValue(), 1L, Long.MAX_VALUE);
            case Number n -> {
                double d = Double.parseDouble(n.toString());
                double min = signed || d < 0 ? -Double.MAX_VALUE : 0;
                double max = probability && d <= 1 ? 1 : Float.MAX_VALUE;
                if (name.equals("water_pocket_spacing")) min = 1;
                if (name.equals("bucket_width")) min = 0.001;
                if (ritual || glyph) {
                    min = ritual && name.equals("corruption") ? -1 : 0;
                    max = switch (name) {
                        case "cost", "magnitude", "vril_cost" -> 1000;
                        case "cost_multiplier", "magnitude_multiplier" -> 10;
                        case "health_cost" -> 19;
                        case "travel" -> 100000;
                        default -> 1;
                    };
                }
                yield builder.defineInRange(name, d, min, max);
            }
            default -> throw new IllegalArgumentException(key);
        };
        builder.pop(parts.length - 1);
        if (settings.put(key, setting) != null) throw new IllegalStateException("Duplicate setting " + key);
    }

    private static BufferedReader open(String path) {
        return new BufferedReader(new InputStreamReader(
                Objects.requireNonNull(Tuning.class.getResourceAsStream(path), path), StandardCharsets.UTF_8));
    }

    private void readData() {
        try (var index = open("/agartha-tuning.tsv")) {
            for (String line; (line = index.readLine()) != null;) {
                String[] row = line.split("\t");
                if (!files.containsKey(row[0])) {
                    try (var data = open("/data/agartha/" + row[0])) {
                        files.put(row[0], JsonParser.parseReader(data));
                    }
                }
                JsonElement node = files.get(row[0]);
                for (String part : row[1].split("[|]")) node = child(node, part);
                if (node.getAsJsonPrimitive().isBoolean()) add(row[2], node.getAsBoolean());
                else if (row[0].startsWith("agartha/") && Set.of("cost", "magnitude", "cost_multiplier",
                        "magnitude_multiplier", "corruption", "min_field", "vril_cost", "health_cost", "travel",
                        "min_leyline", "min_corruption_field").contains(row[1]) || row[1].startsWith("amplitudes|"))
                    add(row[2], node.getAsDouble());
                else if (node.getAsString().matches("-?[0-9]+")) add(row[2], node.getAsInt());
                else add(row[2], node.getAsDouble());
                fields.add(new Field(row[0], row[1], row[2]));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static JsonElement child(JsonElement parent, String key) {
        return parent.isJsonArray() ? parent.getAsJsonArray().get(Integer.parseInt(key)) : parent.getAsJsonObject().get(key);
    }

    Map<String, byte[]> overrides(java.util.function.Function<String, Object> values) {
        Set<String> changed = new HashSet<>();
        for (Field field : fields) {
            var setting = settings.get(field.key);
            Object value = values.apply(field.key);
            Object original = setting.getDefault();
            if (value.equals(original) || value instanceof Number n && original instanceof Number d
                    && n.doubleValue() == d.doubleValue()) continue;
            JsonElement node = files.get(field.file);
            String[] path = field.path.split("[|]");
            for (int i = 0; i < path.length - 1; i++) node = child(node, path[i]);
            String last = path[path.length - 1];
            JsonPrimitive replacement = value instanceof Boolean b ? new JsonPrimitive(b) : new JsonPrimitive((Number) value);
            if (node.isJsonArray()) node.getAsJsonArray().set(Integer.parseInt(last), replacement);
            else node.getAsJsonObject().add(last, replacement);
            changed.add(field.file);
        }
        Map<String, byte[]> result = new HashMap<>();
        for (String file : changed) result.put(file, files.get(file).toString().getBytes(StandardCharsets.UTF_8));
        return result;
    }
}
