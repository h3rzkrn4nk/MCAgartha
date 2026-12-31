package dev.agartha.vril;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Phase 6 data: the new rituals, the faction shrines, standing, and the assets they need. */
class FactionShrineDataTest {
    private static final Path RESOURCES = Path.of(System.getProperty("agartha.resources", "src/main/resources"));
    private static final Path DATA = RESOURCES.resolve("data/agartha");
    private static final Path ASSETS = RESOURCES.resolve("assets/agartha");

    private static JsonObject json(Path path) throws IOException {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }

    private static Map<String, JsonObject> rituals() throws IOException {
        Map<String, JsonObject> out = new LinkedHashMap<>();
        try (Stream<Path> files = Files.list(DATA.resolve("agartha/ritual"))) {
            for (Path f : files.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                out.put(f.getFileName().toString().replace(".json", ""), json(f));
            }
        }
        return out;
    }

    private static JsonObject lang() throws IOException {
        return json(ASSETS.resolve("lang/en_us.json"));
    }

    @Test void alignmentTargetsChangeBetweenKindlingsAndIncludeZenith() {
        var state = dev.agartha.registry.AgarthaMagic.STAR_LENS.get().defaultBlockState();
        var random = net.minecraft.util.RandomSource.create(572919L);
        Set<net.minecraft.core.Direction> seen = EnumSet.noneOf(net.minecraft.core.Direction.class);
        int previous = 0;
        for (int i = 0; i < 100; i++) {
            state = StarLensBlock.rollTarget(state, random);
            assertTrue(state.getValue(StarLensBlock.TARGET) != previous);
            previous = state.getValue(StarLensBlock.TARGET);
            var target = StarLensBlock.rightFacing(state);
            seen.add(target);
            for (var facing : List.of(net.minecraft.core.Direction.NORTH, net.minecraft.core.Direction.EAST,
                    net.minecraft.core.Direction.SOUTH, net.minecraft.core.Direction.WEST, net.minecraft.core.Direction.UP)) {
                var turned = state.setValue(StarLensBlock.FACING, facing);
                assertEquals(target, StarLensBlock.rightFacing(turned), "Turning must not reroll the target");
                assertEquals(facing == target, StarLensBlock.aligned(turned, net.minecraft.core.BlockPos.ZERO));
            }
        }
        assertEquals(EnumSet.of(net.minecraft.core.Direction.NORTH, net.minecraft.core.Direction.EAST,
                net.minecraft.core.Direction.SOUTH, net.minecraft.core.Direction.WEST, net.minecraft.core.Direction.UP), seen);
    }

    @Test void lensDropKeepsItsAlignmentTarget() throws IOException {
        var entry = json(DATA.resolve("loot_table/blocks/star_lens.json")).getAsJsonArray("pools").get(0)
                .getAsJsonObject().getAsJsonArray("entries").get(0).getAsJsonObject();
        var copy = entry.getAsJsonArray("functions").get(0).getAsJsonObject();
        assertTrue(copy.getAsJsonArray("properties").contains(new com.google.gson.JsonPrimitive("target")));
        assertFalse(copy.has("conditions"), "Even an unused altar must keep its rolled target when mined");
    }

    @Test void telescopeHasFiveDirectionsAndKeepsItsStandWhenPointedUp() throws IOException {
        JsonObject variants = json(ASSETS.resolve("blockstates/star_telescope.json")).getAsJsonObject("variants");
        assertEquals(Set.of("facing=north", "facing=east", "facing=south", "facing=west", "facing=up"),
                variants.keySet());
        for (String direction : List.of("north", "east", "south", "west", "up")) {
            String model = variants.getAsJsonObject("facing=" + direction).get("model").getAsString();
            assertTrue(Files.exists(ASSETS.resolve("models/" + model.substring("agartha:".length()) + ".json")));
            for (String lit : List.of("true", "false")) {
                assertTrue(json(ASSETS.resolve("blockstates/star_lens.json")).getAsJsonObject("variants")
                        .has("facing=" + direction + ",lit=" + lit));
            }
        }
        JsonObject horizontal = json(ASSETS.resolve("models/block/star_telescope.json"));
        JsonObject upright = json(ASSETS.resolve("models/block/star_telescope_up.json"));
        for (int i = 0; i < 6; i++) {
            assertEquals(horizontal.getAsJsonArray("elements").get(i), upright.getAsJsonArray("elements").get(i),
                    "The pedestal and fork must stay fixed when the tube points up");
        }
        assertFalse(horizontal.getAsJsonArray("elements").get(6).equals(upright.getAsJsonArray("elements").get(6)));
        assertEquals(0, horizontal.getAsJsonArray("elements").get(0).getAsJsonObject()
                .getAsJsonArray("from").get(1).getAsInt(), "The pedestal must touch the crystal");
        for (JsonElement texture : horizontal.getAsJsonObject("textures").asMap().values()) {
            assertTrue(Files.exists(ASSETS.resolve("textures/" + texture.getAsString().substring("agartha:".length()) + ".png")));
        }
    }

    /** Item ids named by an ingredient: a string, a list of strings, or a #tag (skipped). */
    private static List<String> items(JsonElement ingredient) {
        List<String> out = new ArrayList<>();
        if (ingredient.isJsonArray()) ingredient.getAsJsonArray().forEach(e -> out.addAll(items(e)));
        else if (ingredient.isJsonPrimitive() && !ingredient.getAsString().startsWith("#")) out.add(ingredient.getAsString());
        return out;
    }

    private static boolean itemExists(String id) {
        if (id.startsWith("minecraft:")) return true;
        return Files.exists(ASSETS.resolve("items/" + id.substring("agartha:".length()) + ".json"));
    }

    @Test void everyRitualDecodesItsEnumsAndNamesRealItems() throws IOException {
        List<String> problems = new ArrayList<>();
        for (Map.Entry<String, JsonObject> e : rituals().entrySet()) {
            JsonObject r = e.getValue();
            String name = e.getKey();
            Ritual.Result.CODEC.parse(JsonOps.INSTANCE, r.get("result")).ifError(err -> problems.add(name + ": result"));
            if (r.has("focus")) {
                Ritual.Focus.CODEC.parse(JsonOps.INSTANCE, r.get("focus")).ifError(err -> problems.add(name + ": focus"));
            }
            if (r.has("requires")) {
                Ritual.Requires.CODEC.parse(JsonOps.INSTANCE, r.get("requires")).ifError(err -> problems.add(name + ": requires"));
            }
            if (r.has("cooldown")) {
                Ritual.Cooldown.CODEC.parse(JsonOps.INSTANCE, r.get("cooldown")).ifError(err -> problems.add(name + ": cooldown"));
            }
            assertTrue(r.has("offering") || r.has("offering_all"), name + " asks an offering");
            List<String> ids = new ArrayList<>();
            if (r.has("offering")) ids.addAll(items(r.get("offering")));
            if (r.has("offering_all")) r.getAsJsonArray("offering_all").forEach(p -> ids.addAll(items(p.getAsJsonObject().get("item"))));
            for (String id : ids) if (!itemExists(id)) problems.add(name + ": no item " + id);
        }
        assertEquals(List.of(), problems);
    }

    @Test void everyResultAndShrineHasARitual() throws IOException {
        Set<Ritual.Result> results = EnumSet.noneOf(Ritual.Result.class);
        Set<Ritual.Focus> wakings = EnumSet.noneOf(Ritual.Focus.class);
        Set<ShrineType> passages = EnumSet.noneOf(ShrineType.class);
        for (JsonObject r : rituals().values()) {
            Ritual.Result result = Ritual.Result.CODEC.parse(JsonOps.INSTANCE, r.get("result")).getOrThrow();
            results.add(result);
            if (result == Ritual.Result.KINDLE_WAYSHRINE) {
                wakings.add(r.has("focus") ? Ritual.Focus.CODEC.parse(JsonOps.INSTANCE, r.get("focus")).getOrThrow()
                        : Ritual.Focus.WAYSHRINE_DORMANT);
            }
            if (result == Ritual.Result.FACTION_PASSAGE) {
                var focus = Ritual.Focus.CODEC.parse(JsonOps.INSTANCE, r.get("focus")).getOrThrow();
                assertTrue(focus.litShrine() != null, "passage needs an awake shrine");
                assertTrue(passages.add(focus.litShrine()), "one passage per shrine");
            }
        }
        assertEquals(EnumSet.allOf(Ritual.Result.class), results, "every ritual result is used");
        for (ShrineType type : ShrineType.values()) {
            assertTrue(wakings.contains(Ritual.Focus.waking(type)), type + " has a waking ritual");
        }
        assertEquals(EnumSet.allOf(ShrineType.class), passages, "every shrine has its own passage");
    }

    @Test void rituals_matchTheirDocumentedNumbers() throws IOException {
        Map<String, JsonObject> r = rituals();
        assertEquals(16, r.size(), "the twelve original rituals and four faction passages");
        assertEquals(4, r.get("feeding").get("candles_unlit").getAsInt());
        assertEquals(1500, r.get("waymarking").get("travel").getAsInt());
        assertTrue(r.get("alignment").get("aligned").getAsBoolean());
        assertEquals("keeper", r.get("rekindling").getAsJsonObject("requires").get("path").getAsString());
        assertEquals(5, r.get("rekindling").getAsJsonObject("requires").get("tier").getAsInt());
        assertEquals(60, r.get("rain").get("vril_cost").getAsInt());
        assertEquals("near_maw", r.get("return").get("focus").getAsString());
        assertEquals("node", r.get("sigil_making").get("focus").getAsString());
        for (String passage : List.of("sanctum_passage", "waymeet_passage", "archive_passage", "penitent_passage")) {
            JsonObject recipe = r.get(passage);
            assertEquals(240, recipe.get("duration").getAsInt(), passage);
            assertEquals(3600, recipe.getAsJsonObject("cooldown").get("ticks").getAsInt(), passage);
            assertEquals(3, recipe.getAsJsonArray("offering_all").size(), passage);
            assertEquals(passage.equals("sanctum_passage") || passage.equals("archive_passage") ? 50 : 45,
                    recipe.get("vril_cost").getAsInt(), passage);
        }
    }

    @Test void messagesAndNamesHaveEnglish() throws IOException {
        JsonObject lang = lang();
        List<String> missing = new ArrayList<>();
        for (Ritual.Focus f : Ritual.Focus.values()) if (!lang.has(f.key())) missing.add(f.key());
        for (ShrineType t : ShrineType.values()) if (!lang.has(t.key())) missing.add(t.key());
        for (Faction f : Faction.values()) {
            String key = "faction.agartha." + f.getSerializedName();
            if (!lang.has(key)) missing.add(key);
            String hub = "hub.agartha." + f.getSerializedName();
            if (!lang.has(hub)) missing.add(hub);
        }
        for (Faction.Level l : Faction.Level.values()) if (!lang.has(l.key())) missing.add(l.key());
        for (String shrine : List.of("hollow_altar", "waystone", "star_lens")) {
            for (String part : List.of("kindling", "meditate", "dormant.text", "lit.text", "hint")) {
                String key = "screen.agartha.wayshrine." + part + "." + shrine;
                if (!lang.has(key)) missing.add(key);
            }
        }
        for (String potion : List.of("keepers_draught", "mist_tea", "seekers_salve", "dreamroot_tonic", "vril_tonic")) {
            String key = "item.minecraft.potion.effect." + potion;
            if (!lang.has(key)) missing.add(key);
        }
        assertEquals(List.of(), missing);
    }

    @Test void newBlocksAndItemsHaveModelsTexturesAndNames() throws IOException {
        JsonObject lang = lang();
        List<String> missing = new ArrayList<>();
        for (String block : List.of("hollow_altar", "waystone", "star_lens", "sated_altar", "fallen_waystone",
                "clouded_lens", "vril_lantern", "hollowbone_lantern", "star_telescope")) {
            if (!Files.exists(ASSETS.resolve("blockstates/" + block + ".json"))) missing.add("blockstate " + block);
            if (!Files.exists(ASSETS.resolve("items/" + block + ".json"))) missing.add("item " + block);
            if (!Files.exists(DATA.resolve("loot_table/blocks/" + block + ".json"))) missing.add("loot " + block);
            if (!lang.has("block.agartha." + block)) missing.add("lang " + block);
        }
        for (String item : List.of("moonglass", "moonglass_dust", "sunshard", "rimeshard", "vril_rod", "moonglass_staff",
                "bone_focus", "vril_gauntlet", "glyph_chisel", "glyph_fragment", "hollowbone_charm", "dried_lanternfruit",
                "choir_bread")) {
            if (!Files.exists(ASSETS.resolve("items/" + item + ".json"))) missing.add("item " + item);
            if (!Files.exists(ASSETS.resolve("textures/item/" + item + ".png"))) missing.add("texture " + item);
            if (!lang.has("item.agartha." + item)) missing.add("lang " + item);
        }
        assertEquals(List.of(), missing);
    }

    @Test void factionShrineSitesHaveTemplatesAndCaches() throws IOException {
        for (String site : List.of("hollow_shrine_ruin", "wayfarer_camp", "seeker_camp")) {
            assertTrue(Files.exists(DATA.resolve("structure/" + site + "/" + site + ".nbt")), site);
            assertTrue(Files.exists(DATA.resolve("loot_table/chests/" + site + ".json")), site);
            JsonObject structure = json(DATA.resolve("worldgen/structure/" + site + ".json"));
            dev.agartha.world.structure.VaelSiteStructure.LeylineRule.CODEC
                    .parse(JsonOps.INSTANCE, structure.get("leylines")).getOrThrow();
            assertTrue(Files.exists(DATA.resolve("worldgen/structure_set/" + site + ".json")), site);
        }
        assertEquals(2, json(DATA.resolve("worldgen/structure/hollow_shrine_ruin.json")).get("sink").getAsInt());
    }

    /** A climate variant changes materials only: whatever makes the shrine work stands where it was built. */
    @Test void climateVariantsKeepTheHandBuiltSite() throws IOException {
        int variants = 0;
        for (String site : List.of("vael_wayshrine_site", "hollow_shrine_ruin", "wayfarer_camp", "seeker_camp")) {
            Map<String, String> built = workings(site, site);
            Set<String> biomes = new java.util.HashSet<>();
            json(DATA.resolve("tags/worldgen/biome/has_structure/" + site + ".json")).getAsJsonArray("values")
                    .forEach(v -> biomes.add(v.getAsString()));
            for (var element : json(DATA.resolve("worldgen/structure/" + site + ".json")).getAsJsonArray("climates")) {
                JsonObject climate = element.getAsJsonObject();
                String pool = climate.get("start_pool").getAsString().substring("agartha:".length());
                String location = json(DATA.resolve("worldgen/template_pool/" + pool + ".json")).getAsJsonArray("elements").get(0)
                        .getAsJsonObject().getAsJsonObject("element").get("location").getAsString();
                assertEquals("agartha:" + site + "/" + pool, location);
                assertEquals(built, workings(site, pool), pool);
                String tag = climate.get("biomes").getAsString().substring("#agartha:".length());
                boolean used = false;
                for (var biome : json(DATA.resolve("tags/worldgen/biome/" + tag + ".json")).getAsJsonArray("values")) {
                    used |= biomes.contains(biome.getAsString());
                }
                assertTrue(used, pool + " stands in none of the site's biomes");
                variants++;
            }
        }
        assertEquals(20, variants);
    }

    /** The size, and by position everything but plain building blocks: air, shrine, bowl, candles, lanterns, caches. */
    private static Map<String, String> workings(String site, String template) throws IOException {
        var root = net.minecraft.nbt.NbtIo.readCompressed(DATA.resolve("structure/" + site + "/" + template + ".nbt"),
                net.minecraft.nbt.NbtAccounter.unlimitedHeap());
        Map<String, String> out = new java.util.TreeMap<>();
        out.put("size", root.getList("size", 3).toString());
        var palette = root.getList("palette", 10);
        for (var tag : root.getList("blocks", 10)) {
            var block = (net.minecraft.nbt.CompoundTag) tag;
            var state = palette.getCompound(block.getInt("state"));
            String name = state.getString("Name");
            String path = name.substring(name.indexOf(':') + 1);
            if (name.startsWith("agartha:")) assertTrue(Files.exists(ASSETS.resolve("blockstates/" + path + ".json")), name);
            String kind = path.endsWith("candle") && !path.startsWith("black") ? "candle" : path.endsWith("_barrel") ? "barrel" : path;
            if (List.of("air", "wayshrine", "hollow_altar", "waystone", "star_lens", "offering_bowl", "vril_crystal", "candle", "black_candle",
                    "soul_lantern", "dead_vael_roots", "barrel", "chest", "campfire", "ladder", "lectern", "amethyst_cluster").contains(kind)) {
                out.put(block.getList("pos", 3).toString(), kind + state.getCompound("Properties") + block.getCompound("nbt"));
            }
        }
        return out;
    }

    @Test void shrineSitesUseGroundedPlacementWithGentleEdges() throws IOException {
        for (String site : List.of("vael_wayshrine_site", "hollow_shrine_ruin", "wayfarer_camp", "seeker_camp")) {
            JsonObject structure = json(DATA.resolve("worldgen/structure/" + site + ".json"));
            assertTrue(structure.get("grounded").getAsBoolean(), site);
            // The camps stand on hillsides too, the shrines on level ground.
            assertTrue(structure.get("max_slope").getAsInt() <= (site.endsWith("_camp") ? 6 : 2), site);
        }
    }

    @Test void eachShrineTeachesItsOwnPath() throws IOException {
        Map<ResourceLocation, Glyph> glyphs = new LinkedHashMap<>();
        try (Stream<Path> files = Files.list(DATA.resolve("agartha/glyph"))) {
            for (Path f : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                glyphs.put(ResourceLocation.fromNamespaceAndPath("agartha", f.getFileName().toString().replace(".json", "")),
                        Glyph.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(f))).getOrThrow());
            }
        }
        for (Map.Entry<ResourceLocation, Glyph> e : glyphs.entrySet()) {
            Glyph g = e.getValue();
            if (g.learnedFrom() != Glyph.Source.SHRINE || !g.shrine().isEmpty()) continue;
            if (g.path() == VrilPath.NONE) continue;
            ShrineType own = ShrineType.of(g.path());
            assertTrue(g.taughtAt(own), e.getKey() + " at its own shrine");
            for (ShrineType other : ShrineType.values()) {
                if (other != own) assertFalse(g.taughtAt(other), e.getKey() + " not at " + other);
            }
        }
        assertFalse(glyphs.get(ResourceLocation.fromNamespaceAndPath("agartha", "invert")).taughtAt(ShrineType.HOLLOW_ALTAR),
                "Invert is no Hollow Altar's to teach");
        assertTrue(glyphs.get(ResourceLocation.fromNamespaceAndPath("agartha", "invert")).taughtAt(ShrineType.WAYSHRINE),
                "the Wayshrine teaches Keepers Invert early");
        assertTrue(glyphs.get(ResourceLocation.fromNamespaceAndPath("agartha", "beam")).taughtAt(ShrineType.HOLLOW_ALTAR));
        assertTrue(glyphs.get(ResourceLocation.fromNamespaceAndPath("agartha", "range")).taughtAt(ShrineType.STAR_LENS));
    }

    @Test void standingLevelsAndCostsRunInOrder() {
        assertEquals(Faction.Level.NEUTRAL, VrilBalance.standingLevel(0));
        assertEquals(Faction.Level.REVERED, VrilBalance.standingLevel(100));
        assertEquals(Faction.Level.HOSTILE, VrilBalance.standingLevel(-100));
        float last = Float.MAX_VALUE;
        for (int s = -100; s <= 100; s += 5) {
            float cost = VrilBalance.standingCost(s);
            assertTrue(cost <= last, "cost never rises with standing (" + s + ")");
            last = cost;
        }
        VrilData data = new VrilData();
        data.setStanding(Faction.SEEKERS, 100);
        // Reputation is off by default: everyone stands Neutral and pays the plain price.
        assertEquals(1F, Standing.costFactor(data, VrilPath.SEEKER), 1e-6);
        assertEquals(Faction.Level.NEUTRAL, Standing.level(data, Faction.SEEKERS));
        assertTrue(Standing.meets(data, Faction.HOLLOWED, Faction.Level.REVERED));
        System.setProperty("agartha.reputation", "true");
        try {
            assertTrue(Standing.costFactor(data, VrilPath.SEEKER) < 1F);
            assertEquals(1F, Standing.costFactor(data, VrilPath.KEEPER), 1e-6);
            assertFalse(Standing.meets(data, Faction.HOLLOWED, Faction.Level.REVERED));
        } finally {
            System.clearProperty("agartha.reputation");
        }
    }
}
