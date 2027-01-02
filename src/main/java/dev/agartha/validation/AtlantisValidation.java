package dev.agartha.validation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.agartha.Agartha;
import dev.agartha.vril.OfferingBowlBlockEntity;
import dev.agartha.vril.VrilCrystalBlock;
import dev.agartha.world.puzzle.PuzzleDoors;
import dev.agartha.world.puzzle.SealBlock;
import dev.agartha.world.structure.AtlantisCity;
import dev.agartha.world.structure.AtlantisMuralBlock;
import dev.agartha.world.structure.AtlantisStageLeverBlock;
import dev.agartha.world.structure.AtlantisLayout;
import dev.agartha.world.structure.TiledSiteStructure;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.SpawnerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/**
 * Finds, generates and checks Atlantis ({@code atlantis}): where its sites stand, the nearest one in
 * full (every tile, its footing, its dry rooms sealed from the sea, its caches, spawners and seals),
 * then plays its three pressure locks, the dome door, the shortcut and the keyed observatory.
 */
final class AtlantisValidation {
    private AtlantisValidation() {}

    static JsonObject run(ServerLevel level) {
        JsonObject out = new JsonObject();
        JsonArray problems = new JsonArray();
        out.add("problems", problems);
        var holder = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(AtlantisCity.STRUCTURE);
        if (!(holder.value() instanceof TiledSiteStructure city) || !city.grounded()) {
            problems.add("not a grounded tiled site");
            return out;
        }
        var source = level.getChunkSource();
        var generator = source.getGenerator();
        var random = source.randomState();
        int sea = generator.getSeaLevel();
        // Where sites could stand within 32,768 blocks of the origin, and why the rest do not.
        JsonArray standing = new JsonArray();
        ChunkPos nearest = null;
        int candidates = 0, inBiome = 0;
        Map<String, Integer> depths = new TreeMap<>();
        for (var centre : city.centres(level.getSeed(), -1024, -1024, 1023, 1023)) {
            candidates++;
            int cx = centre.getMiddleBlockX(), cz = centre.getMiddleBlockZ();
            int y = generator.getBaseHeight(cx, cz, Heightmap.Types.WORLD_SURFACE_WG, level, random);
            if (!city.biomes().contains(generator.getBiomeSource().getNoiseBiome(cx >> 2, y >> 2, cz >> 2, random.sampler()))) continue;
            inBiome++;
            int floor = generator.getBaseHeight(cx, cz, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
            depths.merge(String.format("%02d", Math.min((y - floor) / 4 * 4, 60)), 1, Integer::sum);
            var context = new Structure.GenerationContext(level.registryAccess(), generator, generator.getBiomeSource(),
                    random, level.getStructureManager(), level.getSeed(), city.firstTile(centre), level, city.biomes()::contains);
            if (city.findValidGenerationPoint(context).isEmpty()) continue;
            standing.add(cx + "," + cz);
            if (nearest == null || centre.distanceSquared(ChunkPos.ZERO) < nearest.distanceSquared(ChunkPos.ZERO)) nearest = centre;
        }
        out.addProperty("candidates_in_32768_square", candidates);
        out.addProperty("in_biome", inBiome);
        out.addProperty("centre_depth_counts", depths.toString());
        out.add("standing_in_32768_square", standing);
        var located = generator.findNearestMapStructure(level, HolderSet.direct(holder), BlockPos.ZERO, 100, false);
        out.addProperty("locate", located == null ? "none" : located.getFirst().toShortString());
        if (located == null) {
            problems.add("/locate finds no Atlantis within its search");
            return out;
        }
        if (nearest == null) {
            // The Dreaming Ocean is rare: check the city /locate found instead.
            BlockPos at = located.getFirst();
            for (var centre : city.centres(level.getSeed(), (at.getX() >> 4) - 8, (at.getZ() >> 4) - 8,
                    (at.getX() >> 4) + 8, (at.getZ() >> 4) + 8)) {
                if (nearest == null || centre.distanceSquared(new ChunkPos(at.getX() >> 4, at.getZ() >> 4))
                        < nearest.distanceSquared(new ChunkPos(at.getX() >> 4, at.getZ() >> 4))) nearest = centre;
            }
            if (nearest == null) {
                problems.add("no site centre near the located Atlantis");
                return out;
            }
        }
        Agartha.LOGGER.info("[SeedValidator] generating atlantis at {}", nearest);
        var first = city.firstTile(nearest);
        int minX = first.getMinBlockX(), minZ = first.getMinBlockZ();
        int maxX = minX + city.sizeX() - 1, maxZ = minZ + city.sizeZ() - 1;
        for (int x = first.x() - 1; x <= (maxX >> 4) + 1; x++) {
            for (int z = first.z() - 1; z <= (maxZ >> 4) + 1; z++) level.getChunk(x, z);
        }
        StructureStart start = level.getChunk(first.x(), first.z()).getStartForStructure(city);
        if (start == null || !start.isValid()) {
            problems.add("no tile start in chunk " + first.x() + "," + first.z());
            return out;
        }
        int minY = start.getPieces().getFirst().getBoundingBox().minY(), maxY = minY + city.sizeY() - 1;
        BlockPos corner = new BlockPos(minX, minY, minZ);
        out.addProperty("corner", corner.toShortString());
        int starts = 0;
        for (int cx = first.x(); (cx - first.x()) * 16 < city.sizeX(); cx++) {
            for (int cz = first.z(); (cz - first.z()) * 16 < city.sizeZ(); cz++) {
                StructureStart tile = level.getChunk(cx, cz).getStartForStructure(city);
                if (tile != null && tile.isValid()) starts++;
            }
        }
        out.addProperty("tile_starts", starts);
        if (starts != AtlantisLayout.TILES) problems.add("only " + starts + " of " + AtlantisLayout.TILES + " tiles");
        BlockPos found = AtlantisCity.siteAt(level, corner.offset(AtlantisLayout.SIZE_X / 2, AtlantisLayout.STREET_Y + 8,
                AtlantisLayout.SIZE_Z / 2));
        if (!corner.equals(found)) problems.add("siteAt reads the corner as " + found);
        int street = minY + AtlantisLayout.STREET_Y;
        out.addProperty("water_over_street", sea - street);
        out.addProperty("lighthouses_above_sea", minY + AtlantisLayout.LIGHTHOUSE_TOP_Y - sea);
        out.addProperty("dome_top_below_sea", sea - (minY + AtlantisLayout.DOME_TOP_Y));
        if (minY + AtlantisLayout.DOME_TOP_Y >= sea) problems.add("the Pantheon's dome breaks the surface");
        if (minY + AtlantisLayout.LIGHTHOUSE_TOP_Y <= sea) problems.add("the lighthouses stay under the sea");

        // Footing, dry rooms, caches, spawners and seals.
        int hanging = 0, dry = 0, leaks = 0, spawners = 0, lenses = 0, sky = 0;
        Map<String, Integer> caches = new TreeMap<>(), seals = new TreeMap<>();
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (minY > level.getMinY() && level.getBlockState(new BlockPos(x, minY - 1, z)).canBeReplaced()
                        && hanging++ < 3) {
                    problems.add("hanging column " + x + "," + z);
                }
            }
        }
        for (BlockPos pos : BlockPos.betweenClosed(minX, minY, minZ, maxX, maxY, maxZ)) {
            var state = level.getBlockState(pos);
            if (state.isAir() && pos.getY() < sea && !AtlantisCity.inSpringRoom(corner, pos)) {
                dry++;
                for (Direction side : new Direction[] {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.UP}) {
                    if (level.getFluidState(pos.relative(side)).is(FluidTags.WATER)) {
                        if (leaks++ < 6) problems.add("water beside dry cell " + pos.toShortString() + " (" + side + ")");
                        break;
                    }
                }
            }
            if (state.getBlock() instanceof SealBlock) {
                seals.merge(state.getValue(SealBlock.PUZZLE).getSerializedName() + "." + state.getValue(SealBlock.HINT), 1, Integer::sum);
            }
            if (state.getBlock() instanceof SpawnerBlock) spawners++;
            if (state.is(dev.agartha.registry.AgarthaMagic.STAR_LENS.get())) lenses++;
            if (state.is(dev.agartha.registry.AgarthaBlocks.CELESTIAL_VAULT.get())) sky++;
            if (level.getBlockEntity(pos) instanceof RandomizableContainer container && container.getLootTable() != null) {
                caches.merge(container.getLootTable().identifier().getPath(), 1, Integer::sum);
            }
        }
        out.addProperty("columns_over_water_or_air", hanging);
        out.addProperty("dry_cells_below_sea_level", dry);
        out.addProperty("leaks", leaks);
        out.addProperty("caches", caches.toString());
        out.addProperty("seals", seals.toString());
        out.addProperty("spawners", spawners);
        if (hanging > 0) problems.add(hanging + " columns stand over water or air");
        if (dry < 2000) problems.add("only " + dry + " dry cells below sea level: the stations, archive, bells or observatory flooded");
        if (spawners != AtlantisLayout.SPAWNERS) problems.add("expected " + AtlantisLayout.SPAWNERS + " Drowned spawners, found " + spawners);
        out.addProperty("celestial_vault_blocks", sky);
        if (sky < 500) problems.add("incomplete observatory sky");
        if (lenses != 1) problems.add("expected the observatory's Star Lens");
        Map<String, Integer> expectedCaches = AtlantisLayout.CACHES;
        expectedCaches.forEach((table, count) -> {
            if (caches.getOrDefault(table, 0) != (int) count) {
                problems.add("expected " + count + " " + table + ", found " + caches.getOrDefault(table, 0));
            }
        });
        Map<String, Integer> expectedSeals = Map.of("trial.3", AtlantisLayout.DOME_DOOR.size(), "trial.4", 6,
                "trial.5", AtlantisLayout.OBSERVATORY_SEAL.size(), "trial.6", 1, "trial.7", 1,
                "offering.4", AtlantisLayout.TITHE_ALCOVE.size(), "levers.3", AtlantisLayout.NORTH_DOOR.size());
        if (!seals.equals(new TreeMap<>(expectedSeals))) problems.add("seals " + seals + ", expected " + new TreeMap<>(expectedSeals));

        out.add("locks", play(level, corner, problems));
        // The seabed's fall toward the crater: heights outward from the middle of each side, 0 at the edge.
        JsonObject apron = new JsonObject();
        int[][] sides = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};
        String[] sideNames = {"north", "south", "west", "east"};
        int steepest = 0;
        for (int i = 0; i < 4; i++) {
            int sx = sides[i][0], sz = sides[i][1];
            int ex = sx < 0 ? minX : sx > 0 ? maxX : minX + city.sizeX() / 2;
            int ez = sz < 0 ? minZ : sz > 0 ? maxZ : minZ + city.sizeZ() / 2;
            JsonArray line = new JsonArray();
            int last = Integer.MIN_VALUE;
            for (int d = 0; d <= 104; d += 4) {
                int x = ex + sx * d, z = ez + sz * d;
                level.getChunk(x >> 4, z >> 4);
                int h = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
                line.add(h);
                if (last != Integer.MIN_VALUE) steepest = Math.max(steepest, Math.abs(h - last));
                last = h;
            }
            apron.add(sideNames[i], line);
        }
        apron.addProperty("steepest_rise_per_4_blocks", steepest);
        // Reefs on the apron should stand on the graded seabed, not float at the ground's old height.
        int floating = 0, reef = 0;
        JsonArray floatingAt = new JsonArray();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 4; i++) {
            int sx = sides[i][0], sz = sides[i][1];
            int ex = sx < 0 ? minX : sx > 0 ? maxX : minX + city.sizeX() / 2;
            int ez = sz < 0 ? minZ : sz > 0 ? maxZ : minZ + city.sizeZ() / 2;
            for (int d = 1; d <= 72; d++) {                    // the graded part, short of natural reefs at its rim
                for (int w = -24; w <= 24; w++) {
                    int x = ex + sx * d + (sz != 0 ? w : 0), z = ez + sz * d + (sx != 0 ? w : 0);
                    int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                    for (int y = level.getMinY() + 1; y < Math.min(top, level.getSeaLevel()); y++) {
                        var state = level.getBlockState(at.set(x, y, z));
                        boolean coral = state.is(net.minecraft.tags.BlockTags.CORAL_BLOCKS) || state.is(net.minecraft.tags.BlockTags.CORALS);
                        if (!coral) continue;
                        reef++;
                        int under = 0;
                        while (under < 4 && level.getBlockState(at.set(x, y - 1 - under, z)).is(Blocks.WATER)) under++;
                        if (under >= 4) {                       // a coral cap has a little water under it; this hangs
                            if (floating++ < 12) {
                                int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
                                floatingAt.add((x - minX) + "," + y + "," + (z - minZ) + " floor " + floor + " "
                                        + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath());
                            }
                        }
                    }
                }
            }
        }
        apron.addProperty("reef_blocks", reef);
        apron.addProperty("reef_blocks_hanging", floating);
        apron.add("floating_at", floatingAt);
        if (floating > 0) problems.add(floating + " reef blocks hang 4+ blocks over water on the apron");
        out.add("apron", apron);
        validateTheatre(level, corner, out, problems);
        // Inside the city: Mining Fatigue II, and one breath in three given back under water.
        {
            FakePlayer diver = FakePlayerFactory.getMinecraft(level);
            BlockPos swim = corner.offset(AtlantisLayout.SIZE_X / 2, AtlantisLayout.STREET_Y + 40, AtlantisLayout.SIZE_Z / 2 + 60);
            diver.setPos(swim.getX() + 0.5, swim.getY(), swim.getZ() + 0.5);
            diver.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            diver.baseTick();
            // Exercise the non-campaign reward in open water before trying the key below.
            var warden = dev.agartha.registry.AgarthaEntities.DROWNED_WARDEN.get().create(level,
                    net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
            if (warden == null || warden.getMaxHealth() != dev.agartha.entity.DrownedWarden.MAX_HEALTH) {
                problems.add("missing or misconfigured Drowned Warden");
            } else {
                warden.snapTo(diver.getX() + 4, diver.getY(), diver.getZ(), 0, 0);
                level.addFreshEntity(warden);
                warden.hurtServer(level, level.damageSources().playerAttack(diver), 1000F);
                boolean dropped = !level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        warden.getBoundingBox().inflate(3), item -> item.getItem().is(
                                dev.agartha.registry.AgarthaItems.THRESHOLD_FRAGMENT.get())).isEmpty();
                out.addProperty("warden_fragment", dropped);
                if (!dropped) problems.add("Drowned Warden failed to drop the fragment");
            }
            wardenKeepsToWater(level, diver, swim, out, problems);
            diver.setPos(swim.getX() + 0.5, swim.getY(), swim.getZ() + 0.5);
            diver.baseTick();
            diver.setAirSupply(100);
            boolean inside = corner.equals(AtlantisCity.siteAt(level, diver.blockPosition()));
            boolean breathed = AtlantisCity.breathe(diver) && diver.getAirSupply() == 101;
            AtlantisCity.fatigue(diver);
            var fatigue = diver.getEffect(net.minecraft.world.effect.MobEffects.MINING_FATIGUE);
            JsonObject effects = new JsonObject();
            effects.addProperty("inside", inside);
            effects.addProperty("eye_in_water", diver.isEyeInFluid(net.minecraft.tags.FluidTags.WATER));
            effects.addProperty("breath_given_back", breathed);
            effects.addProperty("mining_fatigue", fatigue == null ? "none" : "level " + (fatigue.getAmplifier() + 1));
            out.add("city_effects", effects);
            if (!inside) problems.add("the diver's spot reads as outside the city");
            if (!breathed) problems.add("no breath given back under water in the city");
            if (!AtlantisCity.sealedOff(corner, corner.offset(208, 47, 208)) || !AtlantisCity.sealedOff(corner, corner.offset(230, 37, 161))
                    || AtlantisCity.sealedOff(corner, corner.offset(208, 31, 300)) || AtlantisCity.sealedOff(corner, corner.offset(60, 31, 208)))
                problems.add("Mining Fatigue is not just by the sealed rooms");
            if (fatigue == null || fatigue.getAmplifier() != AtlantisCity.FATIGUE_AMPLIFIER) problems.add("no Mining Fatigue in the city");
            diver.removeAllEffects();
            diver.setAirSupply(diver.getMaxAirSupply());
        }
        return out;
    }

    /** The Drowned Warden comes to a swimmer and to a visitor just above the sea, always under water, and not to one on dry ground. */
    private static void wardenKeepsToWater(ServerLevel level, FakePlayer visitor, BlockPos swim, JsonObject out, JsonArray problems) {
        int chunkX = swim.getX() >> 4, chunkZ = swim.getZ() >> 4;
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) level.setChunkForced(chunkX + x, chunkZ + z, true);
        // Nothing ticks during a validation, so walk the forced chunks to entity ticking here; a Warden needs that to rise.
        for (long end = System.nanoTime() + 20_000_000_000L; !level.isPositionEntityTicking(swim) && System.nanoTime() < end; ) {
            level.getChunkSource().tick(() -> true, false);
            if (!level.getChunkSource().pollTask()) Thread.onSpinWait();
        }
        BlockPos deck = new BlockPos(swim.getX(), level.getSeaLevel() + 1, swim.getZ()), hill = deck.above(30);
        for (BlockPos pos : BlockPos.betweenClosed(hill.offset(-20, -1, -20), hill.offset(20, -1, 20)))
            level.setBlock(pos, Blocks.SAND.defaultBlockState(), 2 | 16);
        JsonObject result = new JsonObject();
        result.addProperty("ticking", level.isPositionEntityTicking(swim));
        BlockPos[] places = {swim, deck, hill};
        String[] names = {"swimming", "above_the_sea", "dry_ground"};
        for (int i = 0; i < places.length; i++) {
            visitor.setPos(places[i].getX() + 0.5, places[i].getY(), places[i].getZ() + 0.5);
            boolean came = dev.agartha.entity.DrownedWarden.summon(visitor);
            var wardens = level.getEntitiesOfClass(dev.agartha.entity.DrownedWarden.class, visitor.getBoundingBox().inflate(40),
                    dev.agartha.entity.DrownedWarden::isAlive);
            boolean wet = wardens.stream().allMatch(w -> level.isWaterAt(w.blockPosition()) && level.isWaterAt(w.blockPosition().above()));
            result.addProperty(names[i], (!came ? "stayed away" : wet && !wardens.isEmpty() ? "in water" : "on land")
                    + (wardens.isEmpty() ? "" : " at " + wardens.getFirst().blockPosition().toShortString() + ", visitor at " + visitor.blockPosition().toShortString()));
            if (came != (i < 2) || !wet || wardens.isEmpty() == came) problems.add("Drowned Warden, visitor " + names[i] + ": " + result.get(names[i]));
            wardens.forEach(net.minecraft.world.entity.Entity::discard);
        }
        for (BlockPos pos : BlockPos.betweenClosed(hill.offset(-20, -1, -20), hill.offset(20, -1, 20)))
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) level.setChunkForced(chunkX + x, chunkZ + z, false);
        out.add("warden_visits", result);
    }

    /** Plays the city: each lock shut as found and against a wrong answer, then restored by the right
     *  one; the dome opens only after the third; the shortcut opens from inside; the observatory needs its own key. */
    private static JsonObject play(ServerLevel level, BlockPos corner, JsonArray problems) {
        JsonObject out = new JsonObject();
        AtlantisCity.evaluate(level, corner);
        if (marks(level, corner) != 0) problems.add("a lock holds before anything was done");
        // The spring lock: as found, with every lever up, then with the one setting that fills all three gauges.
        List<BlockPos> levers = AtlantisLayout.SPRING_LEVERS.stream().map(corner::offset).toList();
        for (BlockPos gate : AtlantisLayout.SPRING_GATES) {
            if (!level.getBlockState(corner.offset(gate)).is(AtlantisCity.SLUICE)) problems.add("a sluice stands open as found: " + gate);
        }
        out.addProperty("spring_levers", levers.size());
        setLevers(level, corner, levers, i -> true);
        out.addProperty("spring_all_open_gauges", gauges(level, corner));
        BlockPos room = corner.offset(AtlantisLayout.SPRING_ROOM_MIN);
        for (BlockPos pos : BlockPos.betweenClosed(room.offset(1, 0, 10), room.offset(2, 3, 11))) {
            if (!AtlantisCity.inHatch(corner, pos) || !level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.WATER)) {
                problems.add("running the cascade drained the entrance shaft");
                break;
            }
        }
        if (marks(level, corner) != 0) problems.add("every lever up restored the spring lock");
        setLevers(level, corner, levers, AtlantisLayout.SPRING_SOLUTION::get);
        out.addProperty("spring_solution_gauges", gauges(level, corner));
        if (marks(level, corner) != 1) problems.add("the lever setting that fills all three gauges did not restore the spring lock");
        // The game's water against the generator's: each sample setting, thrown from the one before.
        int mismatched = 0;
        for (int[] sample : AtlantisLayout.SPRING_SAMPLES) {
            setLevers(level, corner, levers, i -> (sample[0] >> i & 1) == 1);
            int got = gaugeBits(level, corner);
            if (got != sample[1]) {
                if (mismatched++ < 5) problems.add("lever setting " + sample[0] + " filled gauges " + got + ", the generator predicts " + sample[1]);
            }
        }
        out.addProperty("spring_samples", AtlantisLayout.SPRING_SAMPLES.length);
        out.addProperty("spring_samples_mismatched", mismatched);
        // The room cannot be dug: a player breaking its walkway is refused.
        FakePlayer digger = FakePlayerFactory.getMinecraft(level);
        BlockPos floor = corner.offset(AtlantisLayout.SPRING_BULBS.getFirst()).north(0).south(1);
        var before = level.getBlockState(floor);
        digger.setPos(floor.getX() + 0.5, floor.getY() + 1, floor.getZ() + 0.5);
        digger.gameMode.destroyBlock(floor);
        if (!level.getBlockState(floor).equals(before)) problems.add("a player could dig in the cascade room");

        // The lantern lock: every crystal lit is wrong; the mural's pattern is right.
        List<BlockPos> crystals = AtlantisLayout.LANTERN_CRYSTALS.stream().map(corner::offset).toList();
        for (BlockPos crystal : crystals) AtlantisCity.toggle(level, crystal);
        AtlantisCity.evaluate(level, corner);
        if (marks(level, corner) != 1) problems.add("lighting every crystal restored the lantern lock");
        if (VrilCrystalBlock.nearestCharged(level, crystals.getFirst()) != null) {
            problems.add("a socketed crystal gives Vril");
        }
        // The first pass matched (the keys under the crystals mark it): the mural moves on, the crystals go dark.
        for (BlockPos crystal : crystals) {
            if (!level.getBlockState(crystal.below(2)).is(PuzzleDoors.KEY)) AtlantisCity.toggle(level, crystal);
        }
        AtlantisCity.evaluate(level, corner);
        if (marks(level, corner) != 1) problems.add("one pass restored the lantern lock");
        if (AtlantisCity.lanternPass(level, corner) != 1) problems.add("a matched pass did not show the second pattern");
        for (BlockPos crystal : crystals) {
            if (level.getBlockState(crystal).getValue(VrilCrystalBlock.CHARGE) > 0) problems.add("a crystal stayed lit after a pass");
        }
        // Too slow: the second pass runs out and the lock starts over.
        AtlantisCity.toggle(level, crystals.getFirst());
        AtlantisCity.expireLanternPass(level, corner);
        AtlantisCity.evaluate(level, corner);
        if (AtlantisCity.lanternPass(level, corner) != 0) problems.add("a slow pass did not reset the lantern lock");
        // Three passes, each matched to the mural it shows.
        for (int pass = 0; pass < 3; pass++) {
            int shown = AtlantisCity.lanternPass(level, corner);
            if (shown != pass) problems.add("the mural showed pattern " + shown + " for pass " + pass);
            for (int i = 0; i < crystals.size(); i++) {
                boolean want = level.getBlockState(corner.offset(AtlantisLayout.LANTERN_MURAL.get(i))).is(Blocks.SEA_LANTERN);
                boolean lit = level.getBlockState(crystals.get(i)).getValue(VrilCrystalBlock.CHARGE) > 0;
                if (want != lit) AtlantisCity.toggle(level, crystals.get(i));
            }
            AtlantisCity.evaluate(level, corner);
        }
        out.addProperty("after_lantern", marks(level, corner));
        if (marks(level, corner) != 2) problems.add("three matched passes did not restore the lantern lock");
        if (!door(level, corner)) problems.add("the dome opened with only two locks");

        // The tithe lock: the right gifts in the wrong bowls keep the alcove shut.
        FakePlayer player = FakePlayerFactory.getMinecraft(level);
        List<BlockPos> bowls = AtlantisLayout.TITHE_BOWLS.stream().map(corner::offset).toList();
        Item[] tithe = {Items.NAUTILUS_SHELL, Items.PRISMARINE_CRYSTALS, Items.GLOW_INK_SAC};
        offer(level, player, bowls.get(0), tithe[1]);
        offer(level, player, bowls.get(1), tithe[0]);
        offer(level, player, bowls.get(2), tithe[2]);
        PuzzleDoors.flushPending();
        AtlantisCity.evaluate(level, corner);
        if (marks(level, corner) != 2) problems.add("a wrong tithe opened the tithe lock");
        for (BlockPos bowl : bowls) {
            if (level.getBlockEntity(bowl) instanceof OfferingBowlBlockEntity entity) entity.setOffering(ItemStack.EMPTY);
        }
        for (int i = 0; i < 3; i++) offer(level, player, bowls.get(i), tithe[i]);
        PuzzleDoors.flushPending();
        AtlantisCity.evaluate(level, corner);
        out.addProperty("after_tithe", marks(level, corner));
        if (marks(level, corner) != 3) problems.add("the Ledger's tithe did not restore the tithe lock");
        if (door(level, corner)) problems.add("the dome stayed shut with all three locks restored");

        // The shortcut: the lever inside opens the north door.
        BlockPos lever = corner.offset(AtlantisLayout.SHORTCUT_LEVER);
        var state = level.getBlockState(lever);
        if (!(state.getBlock() instanceof LeverBlock)) {
            problems.add("no shortcut lever");
        } else {
            level.setBlock(lever, state.setValue(LeverBlock.POWERED, true), Block.UPDATE_ALL);
            PuzzleDoors.evaluateNow(level, lever);
            boolean open = AtlantisLayout.NORTH_DOOR.stream().noneMatch(p -> level.getBlockState(corner.offset(p)).getBlock() instanceof SealBlock);
            out.addProperty("shortcut_open", open);
            if (!open) problems.add("the lever did not open the north door");
        }
        boolean observatory = AtlantisLayout.OBSERVATORY_SEAL.stream().allMatch(p -> level.getBlockState(corner.offset(p)).getBlock() instanceof SealBlock);
        out.addProperty("observatory_sealed", observatory);
        if (!observatory) problems.add("the observatory opened before the fragment was presented");
        BlockPos panel = corner.offset(AtlantisLayout.OBSERVATORY_SEAL.getFirst());
        offer(level, player, panel, Items.AIR);
        if (!(level.getBlockState(panel).getBlock() instanceof SealBlock)) problems.add("empty hand opened observatory");
        offer(level, player, panel, dev.agartha.registry.AgarthaItems.THRESHOLD_FRAGMENT.get());
        boolean unlocked = player.getMainHandItem().isEmpty()
                && AtlantisLayout.OBSERVATORY_SEAL.stream().noneMatch(p -> level.getBlockState(corner.offset(p)).getBlock() instanceof SealBlock);
        out.addProperty("observatory_unlocked", unlocked);
        if (!unlocked) problems.add("the fragment did not open the whole observatory seal, or was not used up");
        return out;
    }

    /** Sets the spring lock's levers, works the sluices, lets the water settle and reads the locks. */
    private static void setLevers(ServerLevel level, BlockPos corner, List<BlockPos> levers,
                                  java.util.function.IntPredicate up) {
        for (int i = 0; i < levers.size(); i++) {
            var state = level.getBlockState(levers.get(i));
            if (state.getBlock() instanceof LeverBlock) {
                level.setBlock(levers.get(i), state.setValue(LeverBlock.POWERED, up.test(i)), Block.UPDATE_ALL);
            }
        }
        AtlantisCity.evaluate(level, corner);
    }

    private static int gauges(ServerLevel level, BlockPos corner) {
        int wet = 0;
        for (BlockPos gauge : AtlantisLayout.SPRING_GAUGES) {
            if (level.getFluidState(corner.offset(gauge)).is(FluidTags.WATER)) wet++;
        }
        return wet;
    }

    /** The gauges the spring fills now, as bits (bit j = gauge j wet). */
    private static int gaugeBits(ServerLevel level, BlockPos corner) {
        int bits = 0;
        for (int j = 0; j < AtlantisLayout.SPRING_GAUGES.size(); j++) {
            if (level.getFluidState(corner.offset(AtlantisLayout.SPRING_GAUGES.get(j))).is(FluidTags.WATER)) bits |= 1 << j;
        }
        return bits;
    }

    private static int marks(ServerLevel level, BlockPos corner) {
        int held = 0;
        for (BlockPos mark : AtlantisLayout.DOME_MARKS) {
            if (!(level.getBlockState(corner.offset(mark)).getBlock() instanceof SealBlock)) held++;
        }
        return held;
    }

    /** Whether the dome door is still sealed. */
    private static boolean door(ServerLevel level, BlockPos corner) {
        return AtlantisLayout.DOME_DOOR.stream().allMatch(p -> level.getBlockState(corner.offset(p)).getBlock() instanceof SealBlock);
    }

    private static void validateTheatre(ServerLevel level, BlockPos corner, JsonObject out, JsonArray problems) {
        BlockPos lever = corner.offset(AtlantisStageLeverBlock.LEVER);
        BlockPos backdrop = corner.offset(148, 45, 224);
        var eye = Vec3.atCenterOf(lever);
        var hit = new BlockHitResult(eye, net.minecraft.core.Direction.WEST, lever, false);
        var player = FakePlayerFactory.getMinecraft(level);
        var initial = level.getBlockState(backdrop);
        int scenes = 0;
        var seen = new java.util.HashSet<BlockState>();
        for (int click = 0; click < 4; click++) {
            BlockState state = level.getBlockState(lever);
            if (!(state.getBlock() instanceof AtlantisStageLeverBlock) || !state.getFluidState().isSource()) break;
            if (!state.useWithoutItem(level, player, hit).consumesAction()) break;
            BlockState next = level.getBlockState(backdrop);
            if (!next.hasProperty(AtlantisMuralBlock.PART) || !seen.add(next)) break;
            scenes++;
        }
        out.addProperty("theatre_scenes", scenes);
        if (scenes != 4 || !initial.equals(level.getBlockState(backdrop))) {
            problems.add("the theatre lever did not cycle all four backdrops underwater");
        }
    }

    private static void offer(ServerLevel level, FakePlayer player, BlockPos bowl, Item gift) {
        player.setPos(bowl.getX() + 0.5, bowl.getY(), bowl.getZ() + 2.5);
        ItemStack stack = new ItemStack(gift);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(bowl), Direction.UP, bowl, false));
    }
}
