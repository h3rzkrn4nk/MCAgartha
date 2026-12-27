package dev.agartha.validation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.agartha.Agartha;
import dev.agartha.vril.OfferingBowlBlockEntity;
import dev.agartha.world.structure.SunkenSanctuary;
import dev.agartha.world.structure.TiledSiteStructure;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/** Finds, generates and checks the Sunken Sanctuary and the Heart of the Sun ({@code sun_sites}). */
final class SunSiteValidation {
    private SunSiteValidation() {}

    static JsonObject run(ServerLevel level) {
        JsonObject out = new JsonObject();
        out.add("census", census(level));
        Agartha.LOGGER.info("[SeedValidator] generating sunken_sanctuary");
        out.add("sunken_sanctuary", sanctuary(level));
        Agartha.LOGGER.info("[SeedValidator] generating heart_of_the_sun");
        out.add("heart_of_the_sun", heart(level));
        return out;
    }

    private static Structure structure(ServerLevel level, String name) {
        return level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolderOrThrow(
                ResourceKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, name))).value();
    }

    /** The nearest sanctuary in full: on the seabed, its caches and seals in place, flooded below and dry above
     *  with no water beside or over a dry cell, so nothing will flow into the air rooms. */
    private static JsonObject sanctuary(ServerLevel level) {
        JsonObject out = new JsonObject();
        JsonArray problems = new JsonArray();
        out.add("problems", problems);
        var holder = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolderOrThrow(ResourceKey.create(
                Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "sunken_sanctuary")));
        var found = level.getChunkSource().getGenerator()
                .findNearestMapStructure(level, HolderSet.direct(holder), BlockPos.ZERO, 64, false);
        if (found == null) {
            problems.add("no start found");
            return out;
        }
        BlockPos at = found.getFirst();
        StructureStart start = level.getChunk(at.getX() >> 4, at.getZ() >> 4).getStartForStructure(holder.value());
        if (start == null || !start.isValid()) {
            problems.add("locate returned a chunk without a valid start");
            return out;
        }
        BoundingBox box = start.getPieces().getFirst().getBoundingBox();
        load(level, box, 1);
        out.addProperty("bounds", box.toString());
        int sea = level.getChunkSource().getGenerator().getSeaLevel();
        int water = 0, dry = 0, leaks = 0;
        Map<String, Integer> caches = new HashMap<>();
        var bowls = new ArrayList<BlockPos>();
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            var state = level.getBlockState(pos);
            if (state.getFluidState().is(FluidTags.WATER)) water++;
            if (state.isAir() && pos.getY() < sea) {
                dry++;
                for (Direction side : new Direction[] {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.UP}) {
                    if (level.getFluidState(pos.relative(side)).is(FluidTags.WATER)) {
                        if (leaks++ < 5) problems.add("water beside dry cell " + pos.toShortString());
                        break;
                    }
                }
            }
            if (level.getBlockEntity(pos) instanceof RandomizableContainer container && container.getLootTable() != null) {
                caches.merge(container.getLootTable().location().getPath(), 1, Integer::sum);
            }
            if (level.getBlockEntity(pos) instanceof OfferingBowlBlockEntity) bowls.add(pos.immutable());
        }
        out.addProperty("water_cells", water);
        out.addProperty("dry_cells_below_sea_level", dry);
        out.addProperty("leaks", leaks);
        out.addProperty("caches", caches.toString());
        if (water < 1000) problems.add("the ground floor is not flooded");
        if (dry < 400) problems.add("the upper hall and vault are not dry below sea level");
        if (caches.getOrDefault("chests/sunken_sanctuary", 0) != 1 || caches.getOrDefault("chests/sunken_sanctuary_hall", 0) != 2
                || caches.getOrDefault("chests/sunken_sanctuary_vault", 0) != 1) {
            problems.add("expected one shrine cache, two hall caches and one vault cache");
        }
        int seals = SunkenSanctuary.sealCount(level, box);
        out.addProperty("seals", seals);
        if (seals != 8) problems.add("expected 8 seal blocks over the two hall currents, found " + seals);
        int hanging = 0;
        for (int x = box.minX(); x <= box.maxX(); x++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                if (!level.getBlockState(new BlockPos(x, box.minY(), z)).isAir()
                        && level.getBlockState(new BlockPos(x, box.minY() - 1, z)).canBeReplaced()) hanging++;
            }
        }
        out.addProperty("columns_over_water_or_air", hanging);
        if (hanging > 0) problems.add(hanging + " floor columns stand over water or air");
        if (bowls.size() == 4 && seals == 8) {
            var player = FakePlayerFactory.getMinecraft(level);
            BlockPos first = bowls.getFirst();
            BlockPos second = bowls.get(1);
            BlockPos third = bowls.get(2);
            BlockPos fourth = bowls.get(3);
            offer(level, player, first, Items.STICK);
            offer(level, player, first, Items.DRIED_KELP);
            offer(level, player, first, Items.DRIED_KELP);
            offer(level, player, second, Items.DRIED_KELP);
            offer(level, player, second, Items.COD);
            offer(level, player, third, Items.SEAGRASS);
            int before = SunkenSanctuary.sealCount(level, box);
            out.addProperty("seals_after_three_distinct_sea_gifts", before);
            if (before != seals) problems.add("duplicate gifts opened the seals before four distinct gifts were present");
            offer(level, player, fourth, Items.NAUTILUS_SHELL);
            int after = SunkenSanctuary.sealCount(level, box);
            out.addProperty("seals_after_four_distinct_sea_gifts", after);
            if (after != 0) problems.add("four distinct sea gifts did not open the seals");
            var leftovers = new HashMap<Item, Integer>();
            for (BlockPos pos : bowls) {
                if (level.getBlockEntity(pos) instanceof OfferingBowlBlockEntity bowl) {
                    for (ItemStack stack : bowl.stacks()) leftovers.merge(stack.getItem(), stack.getCount(), Integer::sum);
                }
            }
            if (!leftovers.equals(Map.of(Items.STICK, 1, Items.DRIED_KELP, 2))) {
                problems.add("the sanctuary did not take exactly one of each gift and leave the spares");
            }
        } else if (bowls.size() != 4) {
            problems.add("expected four offering bowls");
        }
        return out;
    }

    private static void offer(ServerLevel level, FakePlayer player, BlockPos bowl, Item gift) {
        player.setPos(bowl.getX() + 0.5, bowl.getY(), bowl.getZ() + 2.5);
        ItemStack stack = new ItemStack(gift);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(bowl), Direction.UP, bowl, false));
    }

    /** The grounded sites within 8,192 blocks of the origin, and the nearest one generated in full:
     *  every tile in place and nothing hanging over air. */
    private static JsonObject heart(ServerLevel level) {
        JsonObject out = new JsonObject();
        JsonArray problems = new JsonArray();
        out.add("problems", problems);
        if (!(structure(level, "heart_of_the_sun") instanceof TiledSiteStructure heart) || !heart.grounded()) {
            problems.add("not a grounded tiled site");
            return out;
        }
        var source = level.getChunkSource();
        var generator = source.getGenerator();
        JsonArray standing = new JsonArray();
        ChunkPos nearest = null;
        int candidates = 0;
        for (var centre : heart.centres(level.getSeed(), -1024, -1024, 1023, 1023)) {
            candidates++;
            var context = new Structure.GenerationContext(level.registryAccess(), generator, generator.getBiomeSource(),
                    source.randomState(), level.getStructureManager(), level.getSeed(), heart.firstTile(centre), level,
                    heart.biomes()::contains);
            if (heart.findValidGenerationPoint(context).isEmpty()) continue;
            standing.add(centre.getMiddleBlockX() + "," + centre.getMiddleBlockZ());
            if (nearest == null || centre.distanceSquared(ChunkPos.ZERO) < nearest.distanceSquared(ChunkPos.ZERO)) nearest = centre;
        }
        out.addProperty("candidates_in_32768_square", candidates);
        out.add("standing_in_32768_square", standing);
        // As /locate structure does it (radius 100, from the origin).
        var heartHolder = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).wrapAsHolder(heart);
        var located = level.getChunkSource().getGenerator().findNearestMapStructure(level,
                net.minecraft.core.HolderSet.direct(heartHolder), net.minecraft.core.BlockPos.ZERO, 100, false);
        out.addProperty("locate", located == null ? "none" : located.getFirst().toShortString());
        if (located == null && nearest != null) problems.add("/locate finds no Heart of the Sun though one stands");
        if (nearest == null) {
            problems.add("no Heart of the Sun stands within 16,384 blocks of the origin");
            return out;
        }
        var corner = heart.firstTile(nearest);
        int minX = corner.getMinBlockX(), minZ = corner.getMinBlockZ();
        int maxX = minX + heart.sizeX() - 1, maxZ = minZ + heart.sizeZ() - 1;
        BoundingBox footprint = new BoundingBox(minX, 0, minZ, maxX, 0, maxZ);
        load(level, footprint, 1);
        StructureStart first = level.getChunk(corner.x, corner.z).getStartForStructure(heart);
        if (first == null || !first.isValid()) {
            problems.add("no tile start in chunk " + corner.x + "," + corner.z);
            return out;
        }
        int minY = first.getPieces().getFirst().getBoundingBox().minY(), maxY = minY + heart.sizeY() - 1;
        out.addProperty("bounds", minX + "," + minY + "," + minZ + " .. " + maxX + "," + maxY + "," + maxZ);
        int starts = 0, hanging = 0;
        long blocks = 0;
        for (int cx = corner.x; (cx - corner.x) * 16 < heart.sizeX(); cx++) {
            for (int cz = corner.z; (cz - corner.z) * 16 < heart.sizeZ(); cz++) {
                StructureStart start = level.getChunk(cx, cz).getStartForStructure(heart);
                if (start != null && start.isValid()) starts++;
            }
        }
        int seals = 0;
        for (BlockPos pos : BlockPos.betweenClosed(minX, minY, minZ, maxX, maxY, maxZ)) {
            var state = level.getBlockState(pos);
            if (!state.isAir()) blocks++;
            if (state.is(dev.agartha.registry.AgarthaBlocks.VAEL_SEAL.get())) seals++;
        }
        out.addProperty("seals", seals);
        // The inner gate (brazier rose) and the Sun Gate (three bowls): 128 seal blocks in the source tiles.
        if (seals != 128) problems.add("expected 128 seal blocks, found " + seals);
        // Both gates shut as found, and open once the rose's fires and the Sun Gate's gifts are set right.
        out.add("puzzles", PuzzleValidation.solve(level,
                new net.minecraft.world.level.levelgen.structure.BoundingBox(minX, minY, minZ, maxX, maxY, maxZ), problems));
        // The Black Sun's Avatar: found from its chamber, every ending set up and put back.
        out.add("avatar", dev.agartha.boss.HeartOfTheSun.validate(level, new BlockPos(minX, minY, minZ), problems));
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (level.getBlockState(new BlockPos(x, minY - 1, z)).canBeReplaced()) {
                    if (hanging++ < 3) {
                        StringBuilder column = new StringBuilder("hanging " + x + "," + z + ":");
                        for (int y = minY + 3; y >= minY - 4; y--) {
                            column.append(' ').append(y - minY).append('=')
                                    .append(level.getBlockState(new BlockPos(x, y, z)).getBlock().getDescriptionId());
                        }
                        column.append(" structures=").append(level.structureManager().getAllStructuresAt(new BlockPos(x, minY, z)).keySet());
                        problems.add(column.toString());
                    }
                }
            }
        }
        // The highest ground left within the skirt: a cliff at the edge would stand far above the terrace.
        int edge = 0;
        for (int x = minX - 12; x <= maxX + 12; x += 4) {
            for (int z = minZ - 12; z <= maxZ + 12; z += 4) {
                if (x >= minX && x <= maxX && z >= minZ && z <= maxZ) continue;
                edge = Math.max(edge, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR, x, z) - 1 - (minY + 1));
            }
        }
        out.addProperty("tile_starts", starts);
        out.addProperty("blocks", blocks);
        out.addProperty("columns_over_air", hanging);
        out.addProperty("highest_ground_around_above_terrace", edge);
        if (starts != 144) problems.add("only " + starts + " of 144 tiles");
        // The source tiles contain 212,666 non-air blocks.
        if (blocks < 210_000) problems.add("only " + blocks + " blocks");
        if (hanging > 0) problems.add(hanging + " columns hang over air");
        if (maxY > (level.getMaxBuildHeight() - 1)) problems.add("above the build height");
        return out;
    }

    /** Why candidates fail, read from the terrain alone: for each structure's candidates, whether
     *  its biome is under the centre, then the depth (sanctuary) or dryness and relief (Heart) found
     *  over 5 x 5 samples of its footprint. */
    private static JsonObject census(ServerLevel level) {
        JsonObject out = new JsonObject();
        var source = level.getChunkSource();
        var generator = source.getGenerator();
        var heights = level;
        var random = source.randomState();
        var set = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).getHolderOrThrow(ResourceKey.create(
                Registries.STRUCTURE_SET, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "sunken_sanctuary"))).value();
        var placement = (net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement) set.placement();
        Structure sanctuary = structure(level, "sunken_sanctuary");
        int inBiome = 0, candidates = 0;
        Map<String, Integer> depths = new java.util.TreeMap<>(), slopes = new java.util.TreeMap<>();
        for (int rx = -16; rx < 16; rx++) {
            for (int rz = -16; rz < 16; rz++) {
                ChunkPos c = placement.getPotentialStructureChunk(level.getSeed(), rx * placement.spacing(), rz * placement.spacing());
                candidates++;
                int x0 = c.getMinBlockX(), z0 = c.getMinBlockZ();
                int y = generator.getBaseHeight(x0, z0, net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, heights, random);
                if (!sanctuary.biomes().contains(generator.getBiomeSource().getNoiseBiome(x0 >> 2, y >> 2, z0 >> 2, random.sampler()))) continue;
                inBiome++;
                int minDepth = Integer.MAX_VALUE, lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
                for (int i = 0; i < 5; i++) {
                    for (int j = 0; j < 5; j++) {
                        int x = x0 + 31 * i / 4, z = z0 + 31 * j / 4;
                        int surface = generator.getBaseHeight(x, z, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, heights, random);
                        int floor = generator.getBaseHeight(x, z, net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, heights, random);
                        minDepth = Math.min(minDepth, surface - floor);
                        lo = Math.min(lo, floor);
                        hi = Math.max(hi, floor);
                    }
                }
                depths.merge(String.format("%02d", Math.min(minDepth, 30)), 1, Integer::sum);
                slopes.merge(String.format("%02d", Math.min(hi - lo, 30)), 1, Integer::sum);
            }
        }
        JsonObject sun = new JsonObject();
        sun.addProperty("candidates", candidates);
        sun.addProperty("in_biome", inBiome);
        sun.addProperty("min_water_depth_counts", depths.toString());
        sun.addProperty("seabed_relief_counts", slopes.toString());
        out.add("sunken_sanctuary", sun);

        if (structure(level, "heart_of_the_sun") instanceof TiledSiteStructure heart) {
            int all = 0, biome = 0, wet = 0;
            Map<String, Integer> relief = new java.util.TreeMap<>();
            for (var centre : heart.centres(level.getSeed(), -1024, -1024, 1023, 1023)) {
                all++;
                int cx = centre.getMiddleBlockX(), cz = centre.getMiddleBlockZ();
                int y = generator.getBaseHeight(cx, cz, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, heights, random);
                if (!heart.biomes().contains(generator.getBiomeSource().getNoiseBiome(cx >> 2, y >> 2, cz >> 2, random.sampler()))) continue;
                biome++;
                int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
                boolean dry = true;
                for (int i = 0; i < 5; i++) {
                    for (int j = 0; j < 5; j++) {
                        int x = cx - 96 + 191 * i / 4, z = cz - 96 + 191 * j / 4;
                        int surface = generator.getBaseHeight(x, z, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, heights, random);
                        int floor = generator.getBaseHeight(x, z, net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, heights, random);
                        dry &= surface == floor;
                        lo = Math.min(lo, surface);
                        hi = Math.max(hi, surface);
                    }
                }
                if (!dry) wet++;
                relief.merge(String.format("%03d", Math.min((hi - lo) / 4 * 4, 120)), 1, Integer::sum);
            }
            JsonObject h = new JsonObject();
            h.addProperty("candidates", all);
            h.addProperty("in_biome", biome);
            h.addProperty("wet", wet);
            h.addProperty("relief_counts", relief.toString());
            out.add("heart_of_the_sun", h);
        }
        return out;
    }

    private static void load(ServerLevel level, BoundingBox box, int margin) {
        for (int x = (box.minX() >> 4) - margin; x <= (box.maxX() >> 4) + margin; x++) {
            for (int z = (box.minZ() >> 4) - margin; z <= (box.maxZ() >> 4) + margin; z++) level.getChunk(x, z);
        }
    }
}
