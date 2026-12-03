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
        "water", "lava", "snow", "snow_block", "ice", "packed_ice", "blue_ice", "grass_block",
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

        List<String> biomes = (spec.equalsIgnoreCase("climate") || spec.equalsIgnoreCase("flora")) ? List.of() : spec.equalsIgnoreCase("all")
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
        report.add("climate",ClimateValidation.run(level));
        if (Boolean.getBoolean("agartha.validate.compass")) report.add("polar_compass", CompassValidation.run(server));
        if (Boolean.getBoolean("agartha.validate.census")) report.add("cave_census", CaveCensus.run(level, intProp("agartha.validate.census_radius", 4096)));
        if(!spec.equalsIgnoreCase("climate") && server.getWorldGenSettings().options().seed()==12345L)report.add("sapling_growth",FloraValidation.run(server.overworld()));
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
        JsonObject canopy=new JsonObject();canopy.addProperty("target_columns",targetColumns);
        canopy.addProperty("agartha_leaves",nativeCanopy);canopy.addProperty("vanilla_leaves",vanillaCanopy);
        canopy.addProperty("vanilla_fraction",nativeCanopy+vanillaCanopy==0?0:(double)vanillaCanopy/(nativeCanopy+vanillaCanopy));
        out.add("canopy_survey",canopy);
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
            Set<String> oceans=Set.of("deep_ocean","warm_ocean","kelp_forest","ocean_shelf","coral_reef","icy_seas");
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
