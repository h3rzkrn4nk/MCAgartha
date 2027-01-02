package dev.agartha.validation;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.datafixers.util.Pair;
import dev.agartha.Agartha;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * Headless seed verification. Gated on system properties wired from the
 * {@code server} run in build.gradle:
 *
 * <ul>
 *   <li>{@code agartha.validate}         comma-separated agartha biome paths, or {@code "all"}</li>
 *   <li>{@code agartha.validate.out}     path for the JSON report</li>
 *   <li>{@code agartha.validate.radius}  chunk radius around the located biome (default 2)</li>
 *   <li>{@code agartha.validate.stop}    stop the server after writing (default true)</li>
 *   <li>{@code agartha.validate.search_radius} / {@code search_res} / {@code search_vres}
 *       climate-search tuning (defaults 12000 / 64 / 32)</li>
 * </ul>
 *
 * For each requested biome it locates the nearest climate match, force-generates a
 * fixed chunk grid around it, then reports biome coverage, per-block counts (all
 * agartha blocks plus a set of vanilla feature-signature blocks) and a transect
 * height profile.
 */
public final class SeedValidator {
    private static final ResourceKey<Level> AGARTHA_LEVEL = ResourceKey.create(
        Registries.DIMENSION,
        Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "agartha")
    );
    private static final Set<String> SIGNATURE_PATHS = Set.of(
        "water", "bubble_column", "soul_sand", "sea_lantern", "sugar_cane", "magma_block", "lava", "snow", "snow_block", "ice", "packed_ice", "blue_ice", "grass_block",
        "amethyst_cluster", "amethyst_block",
        "small_amethyst_bud", "medium_amethyst_bud", "large_amethyst_bud",
        "obsidian", "crying_obsidian",
        "calcite", "tuff",
        "basalt", "smooth_basalt", "blackstone", "gilded_blackstone",
        "dripstone_block", "pointed_dripstone",
        "oak_log", "oak_leaves",
        "spruce_log", "spruce_leaves",
        "dark_oak_log", "dark_oak_leaves",
        "birch_log", "birch_leaves",
        "cherry_log", "cherry_leaves",
        "jungle_log", "jungle_leaves",
        "mangrove_log", "mangrove_leaves",
        "pale_oak_log", "pale_oak_leaves"
    );

    private SeedValidator() {
    }

    public static void onServerStarted(ServerStartedEvent event) {
        String spec = System.getProperty("agartha.validate", "").trim();
        if (spec.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        if (spec.equals("dreams")) {
            DreamPrototypeValidation.run(server);
            return;
        }
        if (spec.equals("climbing")) {
            ClimbingValidation.run(server);
            return;
        }
        if (spec.equals("spell_rules")) {
            SpellRulesValidation.run(server);
            return;
        }
        ServerLevel level = server.getLevel(AGARTHA_LEVEL);
        if (level == null) {
            Agartha.LOGGER.error("[SeedValidator] agartha level not available; skipping validation");
            return;
        }
        int radius = Math.max(0, intProp("agartha.validate.radius", 2));
        int searchRadius = intProp("agartha.validate.search_radius", 12_000);
        int searchRes = intProp("agartha.validate.search_res", 64);
        int searchVRes = intProp("agartha.validate.search_vres", 32);
        boolean stop = Boolean.parseBoolean(System.getProperty("agartha.validate.stop", "true"));

        boolean warrenOnly = spec.equalsIgnoreCase("warren");
        boolean millOnly = spec.equalsIgnoreCase("vael_mill_ruin") || spec.equalsIgnoreCase("vael_mill_intact");
        boolean ruinsOnly = warrenOnly || millOnly || spec.equalsIgnoreCase("warren_settlements");
        boolean factionPassages = spec.equalsIgnoreCase("faction_passages");
        boolean offeringBowl = spec.equalsIgnoreCase("offering_bowl");
        boolean sunSites = spec.equalsIgnoreCase("sun_sites");
        boolean karst = spec.equalsIgnoreCase("karst");
        boolean puzzles = spec.equalsIgnoreCase("puzzles");
        boolean structureTerrain = spec.equalsIgnoreCase("structure_terrain");
        boolean atlantis = spec.equalsIgnoreCase("atlantis");
        boolean npcs = spec.equalsIgnoreCase("npcs");
        boolean burial = spec.equalsIgnoreCase("burial");
        boolean hollowed = spec.equalsIgnoreCase("hollowed");
        boolean hamlet = spec.equalsIgnoreCase("hamlet");
        boolean bosses = spec.equalsIgnoreCase("bosses");
        boolean dinosaurs = spec.equalsIgnoreCase("dinosaurs");
        boolean quests = spec.equalsIgnoreCase("quests");
        boolean wrecks = spec.equalsIgnoreCase("wrecks");
        boolean worldLinks = spec.equalsIgnoreCase("world_links");
        boolean farShore = spec.equalsIgnoreCase("far_shore");
        boolean skyArchive = spec.equalsIgnoreCase("sky_archive"), skyCastle = spec.equalsIgnoreCase("sky_castle"), skyInterior = spec.equalsIgnoreCase("sky_interior"), miningFatigue = spec.equalsIgnoreCase("mining_fatigue");
        List<String> biomes = (miningFatigue || skyArchive || skyCastle || skyInterior || worldLinks || farShore || wrecks || quests || hamlet || bosses || hollowed || dinosaurs || burial || npcs || ruinsOnly || factionPassages || offeringBowl || sunSites || atlantis || karst || puzzles || structureTerrain || spec.equalsIgnoreCase("climate") || spec.equalsIgnoreCase("flora") || spec.equalsIgnoreCase("shrines")) ? List.of() : spec.equalsIgnoreCase("all")
            ? allBiomePaths(level.registryAccess())
            : List.of(spec.split(","));

        long start = System.nanoTime();
        JsonObject report = new JsonObject();
        report.addProperty("seed", server.getWorldGenSettings().options().seed());
        report.addProperty("generated_at", Instant.now().toString());
        report.addProperty("dimension", "agartha:agartha");
        report.addProperty("radius_chunks", radius);
        JsonObject biomesJson = new JsonObject();
        for (String biome : biomes) {
            String path = biome.trim();
            if (path.isEmpty()) {
                continue;
            }
            Agartha.LOGGER.info("[SeedValidator] validating biome {}", path);
            biomesJson.add(path, validateBiome(level, path, radius, searchRadius, searchRes, searchVRes));
        }
        report.add("biomes", biomesJson);
        if (factionPassages) report.add("faction_passages", FactionPassageValidation.run(level, false));
        else if (offeringBowl) report.add("offering_bowl", FactionPassageValidation.run(level, true));
        else if (millOnly) {
            String name = spec.toLowerCase(java.util.Locale.ROOT);
            report.add(name, WarrenSettlementValidation.check(level, name));
        }
        else if (ruinsOnly) report.add("warren_settlements", WarrenSettlementValidation.run(level, !warrenOnly));
        else if (sunSites) report.add("sun_sites", SunSiteValidation.run(level));
        else if (atlantis) report.add("atlantis", AtlantisValidation.run(level));
        else if (npcs) report.add("npcs", NpcValidation.run(level));
        else if (burial) report.add("burial", BurialValidation.run(level));
        else if (quests) report.add("quests", QuestValidation.run(level));
        else if (worldLinks) report.add("world_links", WorldLinksValidation.run(level));
        else if (wrecks) report.add("wrecks", WreckValidation.run(level));
        else if (hamlet) report.add("hamlet", dev.agartha.npc.HamletValidation.run(level));
        else if (bosses) report.add("bosses", dev.agartha.boss.BossValidation.run(level));
        else if (hollowed) report.add("hollowed", HollowedValidation.run(level));
        else if (dinosaurs) report.add("dinosaurs", DinosaurValidation.run(level));
        else if (karst) report.add("karst", KarstValidation.run(level));
        else if (miningFatigue) report.add("mining_fatigue", FatigueValidation.run(level));
        else if (puzzles) report.add("puzzles", PuzzleValidation.run(level));
        else if (structureTerrain) report.add("structure_terrain", StructureValidation.terrain(level));
        else if (spec.equalsIgnoreCase("streams")) report.add("streams", StreamValidation.run(level,
                System.getProperty("agartha.validate.stream_at", "-3200,1700"), intProp("agartha.validate.radius", 6)));
        else if (spec.equalsIgnoreCase("shipwreck_loot")) report.add("shipwreck_loot", ShipwreckLootValidation.run(server.overworld(),
                intProp("agartha.validate.rolls", 2000), intProp("agartha.validate.map_rolls", 40)));
        else if (spec.equalsIgnoreCase("blockhash")) report.add("blockhash", BlockHashValidation.run(level,
                System.getProperty("agartha.validate.stream_at", "0,0"), intProp("agartha.validate.radius", 6)));
        else if (farShore) {
            Path shoreDir = Path.of(System.getProperty("agartha.validate.out", "agartha-validation.json")).toAbsolutePath().getParent();
            try {
                report.add("far_shore", FarShoreSurvey.run(level, shoreDir));
            } catch (IOException e) {
                Agartha.LOGGER.error("[SeedValidator] far shore survey failed", e);
            }
        }
        else if (spec.equalsIgnoreCase("paradise")) report.add("paradise", ParadiseValidation.run(level));
        else if (spec.equalsIgnoreCase("shrines")) report.add("shrines", ShrineValidation.run(level, intProp("agartha.validate.shrine_cells", 3)));
        else report.add("climate",ClimateValidation.run(level));
        if (skyArchive) report.add("sky_archive", StructureValidation.skyArchive(level, false));
        if (skyInterior) report.add("sky_interior", StructureValidation.skyArchive(level, true));
        if (skyCastle) report.add("sky_castle", StructureValidation.castle(level, dev.agartha.crossing.AgarthaCrossing.agarthaHubMaw(level)));
        if (Boolean.getBoolean("agartha.validate.leylines")) report.add("leylines", leylines(level));
        if (Boolean.getBoolean("agartha.validate.deepwheat")) report.add("deepwheat", DeepwheatValidation.run(level));
        if (Boolean.getBoolean("agartha.validate.blastpod")) report.add("blastpod", BlastpodValidation.run(level));
        if (Boolean.getBoolean("agartha.validate.tumbleweed")) report.add("tumbleweed", TumbleweedValidation.run(level));
        if (Boolean.getBoolean("agartha.validate.nature")) report.add("nature", NatureValidation.run(level));
        if (Boolean.getBoolean("agartha.validate.crust")) report.add("crust", CrustValidation.run(server));
        if (Boolean.getBoolean("agartha.validate.palettes")) report.add("palettes", PaletteRace.run(level));
        if (Boolean.getBoolean("agartha.validate.structures")) report.add("structures", StructureValidation.run(level));
        if (Boolean.getBoolean("agartha.validate.compass")) report.add("polar_compass", CompassValidation.run(server));
        if (Boolean.getBoolean("agartha.validate.structure_census")) {
            report.add("structure_census", StructureCensus.run(level, intProp("agartha.validate.census_radius", 4096)));
            report.add("leyline_nodes", StructureCensus.nodes(level, 3));
        }
        if (Boolean.getBoolean("agartha.validate.surface_census")) report.add("surface_census", SurfaceCensus.run(level, intProp("agartha.validate.census_radius", 4096)));
        String terrainMap = System.getProperty("agartha.validate.terrain_map", "");
        if (!terrainMap.isBlank()) {
            Path mapDir = Path.of(System.getProperty("agartha.validate.out", "agartha-validation.json")).toAbsolutePath().getParent();
            report.add("terrain_map", TerrainMap.run(level, terrainMap, mapDir));
        }
        if (Boolean.getBoolean("agartha.validate.census")) report.add("cave_census", CaveCensus.run(level, intProp("agartha.validate.census_radius", 4096)));
        if(!ruinsOnly && !dinosaurs && !puzzles && !factionPassages && !offeringBowl && !sunSites && !structureTerrain && !spec.equalsIgnoreCase("climate") && server.getWorldGenSettings().options().seed()==12345L)report.add("sapling_growth",FloraValidation.run(server.overworld()));
        report.addProperty("elapsed_ms", (System.nanoTime() - start) / 1_000_000L);
        report.add("feature_placements",FeatureEvidence.snapshot());

        Path out = Path.of(System.getProperty("agartha.validate.out", "agartha-validation.json"));
        try {
            if (out.getParent() != null) {
                Files.createDirectories(out.getParent());
            }
            Files.writeString(out, new GsonBuilder().setPrettyPrinting().create().toJson(report),
                StandardCharsets.UTF_8);
            Agartha.LOGGER.info("[SeedValidator] wrote report to {}", out.toAbsolutePath());
        } catch (IOException e) {
            Agartha.LOGGER.error("[SeedValidator] failed to write report to {}", out.toAbsolutePath(), e);
        }
        if (GeyserValidation.start(server,level,report,out,stop)) return;
        if (stop) {
            Agartha.LOGGER.info("[SeedValidator] stopping server");
            finish(server);
        }
    }

    private static JsonObject validateBiome(
        ServerLevel level, String path, int radius, int searchRadius, int searchRes, int searchVRes
    ) {
        JsonObject out = new JsonObject();
        ResourceKey<Biome> biomeKey = ResourceKey.create(
            Registries.BIOME,
            path.contains(":") ? Identifier.parse(path) : Identifier.fromNamespaceAndPath(Agartha.MOD_ID, path)
        );
        BlockPos origin = new BlockPos(0, level.getMinY() + level.getHeight() / 2, 0);
        Pair<BlockPos, Holder<Biome>> found = level.findClosestBiome3d(
            holder -> holder.is(biomeKey),
            origin,
            searchRadius,
            searchRes,
            searchVRes
        );
        if (found == null) {
            out.addProperty("found", false);
            return out;
        }
        BlockPos center = found.getFirst();
        // Nearest matches sit on biome edges. Prefer a representative interior
        // within 256 blocks so a canopy survey measures the requested forest.
        int best=-1;
        BlockPos nearest=center;
        for(int dx=-256;dx<=256;dx+=32)for(int dz=-256;dz<=256;dz+=32){
            BlockPos candidate=nearest.offset(dx,0,dz);
            if(!climateBiome(level,candidate).is(biomeKey))continue;
            int score=0;
            for(int sx=-64;sx<=64;sx+=32)for(int sz=-64;sz<=64;sz+=32)
                if(climateBiome(level,candidate.offset(sx,0,sz)).is(biomeKey))score++;
            if(score>best){best=score;center=candidate;}
        }
        if(path.equals("volcano")||path.equals("volcanic_beach")||path.equals("volcanic_cliffs")){
            // Centre the survey on the nearest cone (volcanic coasts host calderas too) so the landmark itself is measured.
            var noise=level.getChunkSource().randomState().getOrCreateNoise(ResourceKey.create(Registries.NOISE,
                    Identifier.fromNamespaceAndPath(Agartha.MOD_ID,"volcano_jitter")));
            var cones=dev.agartha.world.VolcanoConeDensity.forNoise(noise);
            JsonArray coneList=new JsonArray();
            if(cones!=null){
                BlockPos nearestCone=null;double coneD=Double.MAX_VALUE;dev.agartha.world.VolcanoConeDensity.Cone volcanoCone=null;
                for(var c:cones.conesAround(center.getX(),center.getZ(),8)){
                    BlockPos p=new BlockPos((int)Math.floor(c.x()),center.getY(),(int)Math.floor(c.z()));
                    if(!climateBiome(level,p.atY(140)).is(biomeKey))continue;
                    // [x, z, radius, height, crater radius, breaches]
                    JsonArray e=new JsonArray();e.add(p.getX());e.add(p.getZ());e.add(Math.round(c.radius()));
                    e.add(Math.round(c.height()));e.add(Math.round(c.craterRadius()*10)/10.0);e.add(c.breaches().length);coneList.add(e);
                    double d=p.distSqr(center);if(d<coneD){coneD=d;nearestCone=p;volcanoCone=c;}
                }
                if(nearestCone!=null)center=nearestCone;
                if(volcanoCone!=null){
                    // Each breach path from the crater to the flow end: [distance, top Y, top block, channel depth, x, z, biome].
                    JsonArray flows=new JsonArray();
                    for(int i=0;i<volcanoCone.breaches().length;i++){
                        JsonArray flowPath=new JsonArray();
                        for(double d=Math.max(1,volcanoCone.craterRadius()-3);d<=volcanoCone.radius();d+=3){
                            double[] xz=cones.breachPoint(volcanoCone,i,d);
                            int x=(int)Math.floor(xz[0]),z=(int)Math.floor(xz[1]);
                            var chunk=level.getChunk(x>>4,z>>4);
                            int y=chunk.getHeight(Heightmap.Types.WORLD_SURFACE,x&15,z&15);
                            JsonArray step=new JsonArray();step.add((int)Math.round(d));step.add(y);
                            step.add(level.getBlockState(new BlockPos(x,y,z)).getBlock().builtInRegistryHolder().key().identifier().getPath());
                            step.add(Math.round(cones.channelDepth(volcanoCone,x+.5,z+.5)*10)/10.0);step.add(x);step.add(z);step.add(level.getBiome(new BlockPos(x,y,z)).unwrapKey().orElseThrow().identifier().getPath());
                            flowPath.add(step);
                        }
                        flows.add(flowPath);
                    }
                    out.add("lava_flows",flows);
                }
            }
            out.add("volcano_cones",coneList);
            out.addProperty("cone_registry",cones!=null);
            if(cones!=null){
                JsonArray masks=new JsonArray();
                for(int dx=-512;dx<=512;dx+=128)for(int dz=-512;dz<=512;dz+=128)
                    masks.add(cones.volcanoAt(found.getFirst().getX()+dx,found.getFirst().getZ()+dz));
                out.add("cone_mask_samples",masks);
            }
        }
        out.addProperty("found", true);
        JsonArray pos = new JsonArray();
        pos.add(center.getX());
        pos.add(center.getY());
        pos.add(center.getZ());
        out.add("position", pos);

        int ccx = center.getX() >> 4;
        int ccz = center.getZ() >> 4;
        int minCx = ccx - radius;
        int maxCx = ccx + radius;
        int minCz = ccz - radius;
        int maxCz = ccz + radius;
        int minBx = minCx << 4;
        int maxBx = (maxCx + 1) << 4;
        int minBz = minCz << 4;
        int maxBz = (maxCz + 1) << 4;
        int minY = level.getMinY();
        int maxY = level.getMaxY();

        int eligibleChunks=0;
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, true);
                int bx=(cx<<4)+8,bz=(cz<<4)+8;
                if(level.getBiome(new BlockPos(bx,level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,bx,bz),bz)).is(biomeKey))eligibleChunks++;
            }
        }

        long nativeCanopy=0,vanillaCanopy=0,targetColumns=0;
        Map<String, Long> blockCounts = new LinkedHashMap<>();
        Map<String, Integer> unsupported = new java.util.TreeMap<>();
        Map<String, Integer> decaying = new java.util.TreeMap<>();
        Map<String, Integer> mossBelow = new java.util.TreeMap<>(), mossChains = new java.util.TreeMap<>();
        for (int bx = minBx; bx < maxBx; bx++) {
            for (int bz = minBz; bz < maxBz; bz++) {
                boolean surveyColumn=bx>=center.getX()-32 && bx<center.getX()+32 && bz>=center.getZ()-32 && bz<center.getZ()+32;
                boolean target=level.getBiome(new BlockPos(bx,level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,bx,bz),bz)).is(biomeKey);
                if(surveyColumn && target)targetColumns++;
                for (int y = minY; y < maxY; y++) {
                    var state = level.getBlockState(new BlockPos(bx, y, bz));
                    if (state.isAir()) {
                        continue;
                    }
                    Identifier id = state.getBlock().builtInRegistryHolder().key().identifier();
                    if(id.getPath().equals("cloudcedar_mist_moss")){BlockPos here=new BlockPos(bx,y,bz);
                        var under=level.getBlockState(here.below());
                        mossBelow.merge(under.isAir()?"air":under.getBlock().builtInRegistryHolder().key().identifier().getPath(),1,Integer::sum);
                        if(!level.getBlockState(here.above()).is(state.getBlock())){int len=0;while(level.getBlockState(here.below(len)).is(state.getBlock()))len++;
                            int gap=0;while(gap<40&&level.getBlockState(here.below(len+gap)).isAir())gap++;mossChains.merge("len"+len+(gap==0?" touching":gap<=2?" gap1-2":" hanging"),1,Integer::sum);}}
                    if(state.getBlock() instanceof net.minecraft.world.level.block.VegetationBlock){
                        BlockPos here=new BlockPos(bx,y,bz);
                        if(!state.canSurvive(level,here))unsupported.merge(id.getPath()+" under "+level.getBlockState(here.above()).getBlock().builtInRegistryHolder().key().identifier().getPath()
                                +" on "+level.getBlockState(here.below()).getBlock().builtInRegistryHolder().key().identifier().getPath(),1,Integer::sum);
                    }
                    if(state.hasProperty(net.minecraft.world.level.block.LeavesBlock.DISTANCE)&&!state.getValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT)
                            &&state.getValue(net.minecraft.world.level.block.LeavesBlock.DISTANCE)>=7)decaying.merge(id.getPath(),1,Integer::sum);
                    if(surveyColumn && target && state.is(net.minecraft.tags.BlockTags.LEAVES)){
                        if(id.getNamespace().equals("agartha"))nativeCanopy++;else if(id.getNamespace().equals("minecraft"))vanillaCanopy++;
                    }
                    if (id.getNamespace().equals(Agartha.MOD_ID) || SIGNATURE_PATHS.contains(id.getPath())) {
                        blockCounts.merge(id.toString(), 1L, Long::sum);
                    }
                }
            }
        }

        out.addProperty("eligible_surface_chunks",eligibleChunks);
        Map<String, Integer> coverage = new LinkedHashMap<>();
        for (int bx = minBx; bx < maxBx; bx += 8) {
            for (int bz = minBz; bz < maxBz; bz += 8) {
                int sy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
                Holder<Biome> biome = level.getBiome(new BlockPos(bx, sy, bz));
                String biomeId = biome.unwrapKey().map(ResourceKey::identifier).map(Identifier::toString).orElse("?");
                coverage.merge(biomeId, 1, Integer::sum);
            }
        }

        JsonArray transect = new JsonArray();
        int cz0 = center.getZ();
        for (int bx = minBx; bx < maxBx; bx += 8) {
            transect.add(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, cz0));
        }

        JsonObject blocksJson = new JsonObject();
        for (var e : blockCounts.entrySet()) {
            blocksJson.addProperty(e.getKey(), e.getValue());
        }
        out.add("blocks", blocksJson);
        // Surface spots where sugar cane could stand (bare ground beside water) and the stalks that do.
        int shoreSpots = 0, caneStalks = 0;
        var cane = net.minecraft.world.level.block.Blocks.SUGAR_CANE.defaultBlockState();
        for (int bx = minBx; bx < maxBx; bx++) for (int bz = minBz; bz < maxBz; bz++) {
            BlockPos top = new BlockPos(bx, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz), bz);
            if (!cane.canSurvive(level, top)) continue;
            if (level.getBlockState(top).is(cane.getBlock())) caneStalks++;
            else if (level.isEmptyBlock(top)) shoreSpots++;
        }
        out.addProperty("cane_shore_spots_free", shoreSpots);
        out.addProperty("cane_stalks", caneStalks);
        // Plants standing where they cannot survive (they drop as items on the next update), and dropped items.
        JsonObject unsupportedJson=new JsonObject();unsupported.forEach(unsupportedJson::addProperty);out.add("unsupported_plants",unsupportedJson);
        JsonObject decayJson=new JsonObject();decaying.forEach(decayJson::addProperty);out.add("decaying_leaves",decayJson);
        if(!mossBelow.isEmpty()){JsonObject mb=new JsonObject();mossBelow.forEach(mb::addProperty);out.add("mist_moss_below",mb);
            JsonObject mc=new JsonObject();mossChains.forEach(mc::addProperty);out.add("mist_moss_chains",mc);}
        Map<String,Integer> items=new java.util.TreeMap<>();
        for(var item:level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(minBx,minY,minBz,maxBx,maxY,maxBz)))
            items.merge(item.getItem().getItem().builtInRegistryHolder().key().identifier().getPath(),item.getItem().getCount(),Integer::sum);
        JsonObject itemsJson=new JsonObject();items.forEach(itemsJson::addProperty);out.add("dropped_items",itemsJson);
        JsonObject canopy=new JsonObject();canopy.addProperty("target_columns",targetColumns);
        canopy.addProperty("agartha_leaves",nativeCanopy);canopy.addProperty("vanilla_leaves",vanillaCanopy);
        canopy.addProperty("vanilla_fraction",nativeCanopy+vanillaCanopy==0?0:(double)vanillaCanopy/(nativeCanopy+vanillaCanopy));
        out.add("canopy_survey",canopy);
        {double[] lp=dev.agartha.world.Leylines.forSeed(level.getSeed()).nearestPoint(center.getX()+.5,center.getZ()+.5);
         out.addProperty("leyline_distance",Math.round(Math.hypot(center.getX()+.5-lp[0],center.getZ()+.5-lp[1])));
         out.addProperty("off_line_keep",Math.round(dev.agartha.world.LeylineGrowth.offLineKeep(level,center.atY(level.getHeight(Heightmap.Types.WORLD_SURFACE,center.getX(),center.getZ())))*100)/100.0);}
        var climatePoint=level.getChunkSource().randomState().sampler()
                .sample(center.getX()>>2,140>>2,center.getZ()>>2);
        JsonObject climateAtCenter=new JsonObject();
        climateAtCenter.addProperty("temperature",net.minecraft.world.level.biome.Climate.unquantizeCoord(climatePoint.temperature()));
        climateAtCenter.addProperty("humidity",net.minecraft.world.level.biome.Climate.unquantizeCoord(climatePoint.humidity()));
        climateAtCenter.addProperty("continentalness",net.minecraft.world.level.biome.Climate.unquantizeCoord(climatePoint.continentalness()));
        climateAtCenter.addProperty("erosion",net.minecraft.world.level.biome.Climate.unquantizeCoord(climatePoint.erosion()));
        climateAtCenter.addProperty("weirdness",net.minecraft.world.level.biome.Climate.unquantizeCoord(climatePoint.weirdness()));
        out.add("climate_at_center",climateAtCenter);
        JsonObject covJson = new JsonObject();
        for (var e : coverage.entrySet()) {
            covJson.addProperty(e.getKey(), e.getValue());
        }
        out.add("biome_coverage", covJson);
        out.add("transect", transect);
        // Row-major terrain surface (no leaves) at a 2-block step, for slope/relief statistics.
        JsonArray grid=new JsonArray();
        for(int bz=minBz;bz<maxBz;bz+=2){
            JsonArray row=new JsonArray();
            for(int bx=minBx;bx<maxBx;bx+=2)row.add(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,bx,bz));
            grid.add(row);
        }
        out.add("surface_grid",grid);
        out.add("floor_relief",floorRelief(level,minBx,maxBx,minBz,maxBz));
        // Exposed surface material in target columns: the top terrain block and what sits on it.
        Map<String,Integer> surface=new java.util.TreeMap<>();
        for(int bx=minBx;bx<maxBx;bx++)for(int bz=minBz;bz<maxBz;bz++){
            int top=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,bx,bz);
            BlockPos ground=new BlockPos(bx,top-1,bz);
            if(!level.getBiome(ground).is(biomeKey))continue;
            surface.merge(level.getBlockState(ground).getBlock().builtInRegistryHolder().key().identifier().getPath(),1,Integer::sum);
            var above=level.getBlockState(ground.above());
            if(!above.isAir())surface.merge("+"+above.getBlock().builtInRegistryHolder().key().identifier().getPath(),1,Integer::sum);
        }
        JsonObject surfaceJson=new JsonObject();surface.forEach(surfaceJson::addProperty);
        out.add("surface_blocks",surfaceJson);
        JsonArray sections=new JsonArray();
        boolean coastalCliff=biomeKey.identifier().getPath().endsWith("cliffs")
                || biomeKey.identifier().getPath().equals("cliffs");
        int sectionMin=coastalCliff?minBx-128:minBx;
        int sectionMax=coastalCliff?maxBx+128:maxBx;
        for(int bx=sectionMin;bx<sectionMax;bx+=8){
            JsonObject column=new JsonObject();column.addProperty("x",bx);column.addProperty("z",cz0);
            int surfaceY=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,bx,cz0);
            column.addProperty("biome",level.getBiome(new BlockPos(bx,surfaceY,cz0)).unwrapKey()
                    .map(ResourceKey::identifier).map(Identifier::toString).orElse("?"));
            JsonArray intervals=new JsonArray();int startY=-1;
            for(int y=minY;y<=Math.min(maxY-1,300);y++){
                var state=level.getBlockState(new BlockPos(bx,y,cz0));
                boolean terrain=state.isSolidRender()&&!state.is(net.minecraft.tags.BlockTags.LOGS)&&!state.is(net.minecraft.tags.BlockTags.LEAVES);
                if(terrain && startY<0)startY=y;
                if(!terrain && startY>=0){JsonArray interval=new JsonArray();interval.add(startY);interval.add(y-1);intervals.add(interval);startY=-1;}
            }
            if(startY>=0){JsonArray interval=new JsonArray();interval.add(startY);interval.add(300);intervals.add(interval);}
            column.add("solid_intervals",intervals);sections.add(column);
        }
        out.add("cross_section",sections);
        if(coastalCliff){
            // Coasts run in any direction: also section along Z so one axis crosses the face.
            JsonArray sectionsZ=new JsonArray();int cx0=center.getX();
            for(int bz=minBz-128;bz<maxBz+128;bz+=4){
                JsonObject column=new JsonObject();column.addProperty("x",cx0);column.addProperty("z",bz);
                int surfaceY=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,cx0,bz);
                column.addProperty("biome",level.getBiome(new BlockPos(cx0,surfaceY,bz)).unwrapKey()
                        .map(ResourceKey::identifier).map(Identifier::toString).orElse("?"));
                JsonArray intervals=new JsonArray();int startY=-1;
                for(int y=minY;y<=Math.min(maxY-1,300);y++){
                    var state=level.getBlockState(new BlockPos(cx0,y,bz));
                    boolean terrain=state.isSolidRender()&&!state.is(net.minecraft.tags.BlockTags.LOGS)&&!state.is(net.minecraft.tags.BlockTags.LEAVES);
                    if(terrain && startY<0)startY=y;
                    if(!terrain && startY>=0){JsonArray interval=new JsonArray();interval.add(startY);interval.add(y-1);intervals.add(interval);startY=-1;}
                }
                if(startY>=0){JsonArray interval=new JsonArray();interval.add(startY);interval.add(300);intervals.add(interval);}
                column.add("solid_intervals",intervals);sectionsZ.add(column);
            }
            out.add("cross_section_z",sectionsZ);
            // Walk each axis to the first ocean column and section across that shoreline at 1-block steps.
            Set<String> oceans=Set.of("deep_ocean","warm_ocean","kelp_forest","ocean_shelf","coral_reef","icy_seas","dreaming_ocean");
            int[][] dirs={{1,0},{-1,0},{0,1},{0,-1}};int bestStep=Integer.MAX_VALUE;int[] bestDir=null;
            for(int[] dir:dirs)for(int step=8;step<=768;step+=8){
                BlockPos q=new BlockPos(center.getX()+dir[0]*step,140,center.getZ()+dir[1]*step);
                if(oceans.contains(climateBiome(level,q).unwrapKey().orElseThrow().identifier().getPath())){
                    if(step<bestStep){bestStep=step;bestDir=dir;}break;}
            }
            if(bestDir!=null){
                JsonArray face=new JsonArray();
                for(int t=bestStep-120;t<=bestStep+24;t++){
                    int x=center.getX()+bestDir[0]*t,z=center.getZ()+bestDir[1]*t;
                    level.getChunkSource().getChunk(x>>4,z>>4,ChunkStatus.FULL,true);
                    JsonObject column=new JsonObject();column.addProperty("t",t);column.addProperty("x",x);column.addProperty("z",z);
                    JsonArray intervals=new JsonArray();int startY=-1;
                    for(int y=minY;y<=Math.min(maxY-1,300);y++){
                        var state=level.getBlockState(new BlockPos(x,y,z));
                        boolean terrain=state.isSolidRender()&&!state.is(net.minecraft.tags.BlockTags.LOGS)&&!state.is(net.minecraft.tags.BlockTags.LEAVES);
                        if(terrain && startY<0)startY=y;
                        if(!terrain && startY>=0){JsonArray interval=new JsonArray();interval.add(startY);interval.add(y-1);intervals.add(interval);startY=-1;}
                    }
                    if(startY>=0){JsonArray interval=new JsonArray();interval.add(startY);interval.add(300);intervals.add(interval);}
                    column.add("solid_intervals",intervals);
                    // Open air below sea level that is exposed to the sky side (no solid above it
                    // up to the sea surface) should be water at a coast: count dry blocks.
                    int dry=0;
                    for(int y=104;y>minY;y--){var st=level.getBlockState(new BlockPos(x,y,z));
                        if(st.isSolidRender())break; if(st.isAir())dry++;}
                    column.addProperty("dry_below_sea",dry);face.add(column);
                }
                out.add("face_section",face);
            }
        }
        return out;
    }

    private static List<String> allBiomePaths(RegistryAccess registryAccess) {
        List<String> paths = new ArrayList<>();
        registryAccess.lookupOrThrow(Registries.BIOME).listElementIds()
            .map(ResourceKey::identifier)
            .filter(id -> id.getNamespace().equals(Agartha.MOD_ID))
            .map(Identifier::getPath)
            .sorted()
            .forEach(paths::add);
        return paths;
    }

    /** Vegetation on and off a leyline around the nearest forested node: surface columns topped
     *  by plants, tall plants, and tree columns (leaves or logs on top) with how many are laced. */
    private static JsonObject leylines(ServerLevel level){
        JsonObject out=new JsonObject();
        var lines=dev.agartha.world.Leylines.forSeed(level.getSeed());
        Set<String> forests=Set.of("lush_forest","mistwood","forest","woodland_edge","tropics","mystic_grove","birch_forest","taiga","verdant_canopy","foggy_hills");
        dev.agartha.world.Leylines.Node node=null;
        search:
        for(int r=0;r<8;r++)for(int cx=-r;cx<=r;cx++)for(int cz=-r;cz<=r;cz++){
            if(Math.max(Math.abs(cx),Math.abs(cz))!=r)continue;
            var n=lines.node(cx,cz);
            String b=climateBiome(level,BlockPos.containing(n.x(),140,n.z())).unwrapKey().orElseThrow().identifier().getPath();
            if(forests.contains(b)){node=n;out.addProperty("biome",b);break search;}
        }
        if(node==null){out.addProperty("found",false);return out;}
        out.addProperty("node_x",(int)node.x());out.addProperty("node_z",(int)node.z());
        int half=96;
        int[][] stats=new int[2][5]; // [on/off][columns, plant tops, tall plants, tree tops, laced tree tops]
        Map<String,Integer> unlacedOnLine=new java.util.TreeMap<>();
        for(int x=(int)node.x()-half;x<(int)node.x()+half;x++)for(int z=(int)node.z()-half;z<(int)node.z()+half;z++){
            var chunk=level.getChunk(x>>4,z>>4);
            int y=chunk.getHeight(Heightmap.Types.WORLD_SURFACE,x&15,z&15);
            var state=level.getBlockState(new BlockPos(x,y,z));
            int i=lines.strength(x+.5,z+.5)>=dev.agartha.world.LeylineGrowth.NEAR?0:1;
            stats[i][0]++;
            String id=state.getBlock().builtInRegistryHolder().key().identifier().getPath();
            if(state.is(net.minecraft.tags.BlockTags.LEAVES)||state.is(net.minecraft.tags.BlockTags.LOGS)){
                stats[i][3]++; if(id.contains("laced"))stats[i][4]++; else if(i==0)unlacedOnLine.merge(id,1,Integer::sum);
            }else if(state.getBlock() instanceof net.minecraft.world.level.block.VegetationBlock){
                stats[i][1]++; if(state.getBlock() instanceof net.minecraft.world.level.block.DoublePlantBlock)stats[i][2]++;
            }
        }
        String[] names={"columns","plant_tops","tall_plants","tree_tops","laced_tree_tops"};
        for(int i=0;i<2;i++){JsonObject o=new JsonObject();for(int k=0;k<5;k++)o.addProperty(names[k],stats[i][k]);out.add(i==0?"on_line":"off_line",o);}
        JsonObject unlaced=new JsonObject();unlacedOnLine.forEach(unlaced::addProperty);out.add("unlaced_tree_tops_on_line",unlaced);
        // The leyline_far point near the node: tree tops and laced share far from every line.
        {double[] far=lines.farthestPoint(node.x(),node.z(),dev.agartha.world.Leylines.CELL);
         JsonObject o=new JsonObject();int fx=(int)far[0],fz=(int)far[1],cols=0,trees=0,laced=0;
         o.addProperty("x",fx);o.addProperty("z",fz);o.addProperty("line_distance",(int)far[2]);
         o.addProperty("biome",climateBiome(level,new BlockPos(fx,140,fz)).unwrapKey().orElseThrow().identifier().getPath());
         for(int x=fx-64;x<fx+64;x++)for(int z=fz-64;z<fz+64;z++){
             var chunk=level.getChunk(x>>4,z>>4);
             var state=level.getBlockState(new BlockPos(x,chunk.getHeight(Heightmap.Types.WORLD_SURFACE,x&15,z&15),z));
             cols++;
             if(state.is(net.minecraft.tags.BlockTags.LEAVES)||state.is(net.minecraft.tags.BlockTags.LOGS)){
                 trees++;if(state.getBlock().builtInRegistryHolder().key().identifier().getPath().contains("laced"))laced++;}
         }
         o.addProperty("columns",cols);o.addProperty("tree_tops",trees);o.addProperty("laced_tree_tops",laced);
         out.add("far_from_lines",o);}
        // Vril crystal footing (excluding the node well's spire) and tree blocks inside the ring.
        Map<String,Integer> crystalGround=new java.util.TreeMap<>();int ringTreeBlocks=0;List<String> odd=new ArrayList<>();
        var crystal=dev.agartha.registry.AgarthaBlocks.VRIL_CRYSTAL.get();
        for(int x=(int)node.x()-half;x<(int)node.x()+half;x++)for(int z=(int)node.z()-half;z<(int)node.z()+half;z++){
            var chunk=level.getChunk(x>>4,z>>4);
            int top=chunk.getHeight(Heightmap.Types.WORLD_SURFACE,x&15,z&15);
            double dn=Math.hypot(x+.5-node.x(),z+.5-node.z());
            for(int y=top-12;y<=top;y++){
                var st=level.getBlockState(new BlockPos(x,y,z));
                if(dn<=7&&(st.is(net.minecraft.tags.BlockTags.LOGS)||st.is(net.minecraft.tags.BlockTags.LEAVES)))ringTreeBlocks++;
                if(st.is(crystal)&&dn>3){
                    var below=level.getBlockState(new BlockPos(x,y-1,z));
                    if(!below.is(crystal)){
                        String id=below.getBlock().builtInRegistryHolder().key().identifier().getPath();
                        crystalGround.merge(id,1,Integer::sum);
                        if(!below.isSolidRender()&&odd.size()<6){
                            StringBuilder col=new StringBuilder(x+","+y+","+z+":");
                            for(int dy=-3;dy<=2;dy++)col.append(' ').append(level.getBlockState(new BlockPos(x,y+dy,z)).getBlock().builtInRegistryHolder().key().identifier().getPath());
                            odd.add(col.toString());
                        }
                    }
                }
            }
        }
        JsonObject cg=new JsonObject();crystalGround.forEach(cg::addProperty);out.add("vril_crystal_ground",cg);
        out.addProperty("tree_blocks_inside_ring",ringTreeBlocks);
        // The well rim: every rim slot should hold a sun inlay; no inlays elsewhere.
        {int nx=(int)Math.floor(node.x()),nz=(int)Math.floor(node.z());
         int ny=level.getChunk(nx>>4,nz>>4).getHeight(Heightmap.Types.WORLD_SURFACE,nx&15,nz&15);
         while(ny>level.getMinY()&&!level.getBlockState(new BlockPos(nx,ny,nz)).is(crystal))ny--;
         while(level.getBlockState(new BlockPos(nx,ny-1,nz)).is(crystal))ny--;
         var inlay=dev.agartha.registry.AgarthaBlocks.SUN_INLAY.get();
         JsonArray rim=new JsonArray();int rimInlays=0,stray=0;
         for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){int d2=dx*dx+dz*dz;if(d2<4||d2>5)continue;
             StringBuilder col=new StringBuilder(dx+","+dz+":");
             for(int dy=-2;dy<=1;dy++){var st=level.getBlockState(new BlockPos(nx+dx,ny+dy,nz+dz));if(dy==-1&&st.is(inlay))rimInlays++;
                 col.append(' ').append(st.getBlock().builtInRegistryHolder().key().identifier().getPath());}
             rim.add(col.toString());}
         for(int x=nx-half;x<nx+half;x++)for(int z=nz-half;z<nz+half;z++){if(Math.abs(x-nx)<=2&&Math.abs(z-nz)<=2)continue;
             int top=level.getChunk(x>>4,z>>4).getHeight(Heightmap.Types.WORLD_SURFACE,x&15,z&15);
             for(int y=top-6;y<=top;y++)if(level.getBlockState(new BlockPos(x,y,z)).is(inlay))stray++;}
         out.addProperty("well_rim_inlays",rimInlays);out.add("well_rim_columns",rim);out.addProperty("sun_inlays_outside_well",stray);}
        JsonArray oddJson=new JsonArray();odd.forEach(oddJson::add);out.add("crystal_on_plant_columns",oddJson);
        return out;
    }

    private static Holder<Biome> climateBiome(ServerLevel level,BlockPos p){
        return level.getChunkSource().getGenerator().getBiomeSource().getNoiseBiome(p.getX()>>2,p.getY()>>2,p.getZ()>>2,level.getChunkSource().randomState().sampler());
    }
    static void finish(MinecraftServer server){
        if(Boolean.getBoolean("agartha.validate.discard"))Runtime.getRuntime().halt(0);
        server.halt(false);
    }
    private static int intProp(String key, int def) {
        try {
            return Integer.parseInt(System.getProperty(key, String.valueOf(def)));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    /** Relief of the solid floor (under water too) over the sampled area: its range, standard
     *  deviation, mean step between neighbouring columns and how many distinct heights occur.
     *  A smooth seabed has a tiny spread and almost no steps. */
    static JsonObject floorRelief(ServerLevel level,int minBx,int maxBx,int minBz,int maxBz){
        List<Integer> heights=new ArrayList<>();
        int w=0,steps=0;long stepSum=0;
        Set<Integer> distinct=new java.util.HashSet<>();
        int[] previousRow=null;
        for(int bz=minBz;bz<maxBz;bz+=2){
            int[] row=new int[(maxBx-minBx+1)/2];w=0;
            for(int bx=minBx;bx<maxBx;bx+=2){
                int h=level.getHeight(Heightmap.Types.OCEAN_FLOOR,bx,bz);
                heights.add(h);distinct.add(h);
                if(w>0){stepSum+=Math.abs(h-row[w-1]);steps++;}
                if(previousRow!=null&&w<previousRow.length){stepSum+=Math.abs(h-previousRow[w]);steps++;}
                row[w++]=h;
            }
            previousRow=row;
        }
        JsonObject out=new JsonObject();
        if(heights.isEmpty())return out;
        double mean=heights.stream().mapToInt(Integer::intValue).average().orElse(0);
        double variance=heights.stream().mapToDouble(h->(h-mean)*(h-mean)).average().orElse(0);
        out.addProperty("min",heights.stream().mapToInt(Integer::intValue).min().orElse(0));
        out.addProperty("max",heights.stream().mapToInt(Integer::intValue).max().orElse(0));
        out.addProperty("mean",mean);
        out.addProperty("stddev",Math.sqrt(variance));
        out.addProperty("mean_step",steps==0?0:(double)stepSum/steps);
        out.addProperty("distinct_heights",distinct.size());
        return out;
    }
}
