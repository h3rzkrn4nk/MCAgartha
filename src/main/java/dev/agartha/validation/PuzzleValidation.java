package dev.agartha.validation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.agartha.Agartha;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.registry.AgarthaVrilItems;
import dev.agartha.vril.OfferingBowlBlockEntity;
import dev.agartha.world.puzzle.PuzzleDoors;
import dev.agartha.world.puzzle.SealBlock;
import dev.agartha.world.puzzle.SunOpticBlock;
import dev.agartha.world.puzzle.SunTempleTrial;
import dev.agartha.world.structure.SunCourtProcessor;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/** Solves each sealed door in a generated structure the way a player would, and checks that the
 *  door stays shut while unsolved and opens once solved. */
final class PuzzleValidation {
    private PuzzleValidation() {}

    static JsonObject run(ServerLevel level) {
        BlockPos hub = dev.agartha.crossing.AgarthaCrossing.agarthaHubMaw(level);
        JsonObject out = new JsonObject();
        for (String name : new String[] {"sun_temple_canopy", "sun_temple_ember", "icebound_pyramid", "keeper_library_canopy", "keeper_library_frost"}) {
            Agartha.LOGGER.info("[SeedValidator] solving the puzzles of {}", name);
            out.add(name, structure(level, hub, name));
        }
        Agartha.LOGGER.info("[SeedValidator] joining the Sun-Lens");
        out.add("sun_lens", sunLens(level, hub));
        return out;
    }

    /** The Sun-Lens: a stand-in player lifts both halves from their cradles and joins them on the
     *  High Archive's Star Lens, refused while the Seekers don't trust them. */
    private static JsonObject sunLens(ServerLevel level, BlockPos hub) {
        JsonObject out = new JsonObject();
        JsonArray problems = new JsonArray();
        out.add("problems", problems);
        BlockPos keeperCradle = find(level, hub, "keeper_library_canopy", dev.agartha.registry.AgarthaBlocks.SUN_LENS_CRADLE.get(), problems);
        BlockPos templeCradle = find(level, hub, "sun_temple_canopy", dev.agartha.registry.AgarthaBlocks.SUN_LENS_CRADLE.get(), problems);
        BlockPos lens = find(level, hub, "seeker_observatory", null, problems);
        out.addProperty("keeper_cradle", String.valueOf(keeperCradle));
        out.addProperty("temple_cradle", String.valueOf(templeCradle));
        out.addProperty("archive_lens", String.valueOf(lens));
        if (keeperCradle == null || templeCradle == null || lens == null) return out;
        var keeperHalf = level.getBlockState(keeperCradle).getValue(dev.agartha.world.puzzle.SunLensCradleBlock.HALF);
        var templeHalf = level.getBlockState(templeCradle).getValue(dev.agartha.world.puzzle.SunLensCradleBlock.HALF);
        if (keeperHalf != dev.agartha.world.puzzle.SunLensCradleBlock.Half.KEEPER) problems.add("the library's cradle holds the wrong half");
        if (templeHalf != dev.agartha.world.puzzle.SunLensCradleBlock.Half.TEMPLE) problems.add("the temple's cradle holds the wrong half");
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
        player.getInventory().clearContent();
        dev.agartha.vril.Standing.set(player, dev.agartha.vril.Faction.SEEKERS, 0);
        var keeper = dev.agartha.registry.AgarthaVrilItems.SUN_LENS_HALF_KEEPER.get();
        var temple = dev.agartha.registry.AgarthaVrilItems.SUN_LENS_HALF_TEMPLE.get();
        dev.agartha.quest.SunLens.takeHalf(player, keeperCradle, keeperHalf);
        dev.agartha.quest.SunLens.takeHalf(player, keeperCradle, keeperHalf);
        int keepers = player.getInventory().countItem(keeper);
        out.addProperty("keeper_halves_after_two_touches", keepers);
        if (keepers != 1) problems.add(keepers + " keeper halves after touching the cradle twice");
        if (dev.agartha.quest.SunLens.assemble(player, lens)) problems.add("joined with one half");
        dev.agartha.quest.SunLens.takeHalf(player, templeCradle, templeHalf);
        if (dev.agartha.quest.SunLens.assemble(player, templeCradle)) problems.add("joined away from the High Archive");
        // With reputation off (this build's default) the lens takes anyone, so there is no refusal to check.
        if (dev.agartha.vril.Standing.enabled() && dev.agartha.quest.SunLens.assemble(player, lens))
            problems.add("joined without the Seekers' trust");
        dev.agartha.vril.Standing.set(player, dev.agartha.vril.Faction.SEEKERS, dev.agartha.vril.VrilBalance.TRUSTED);
        boolean joined = dev.agartha.quest.SunLens.assemble(player, lens);
        out.addProperty("joined", joined);
        // A stand-in player keeps no advancements, so the award itself can only be checked in game;
        // here the advancement must exist with the criterion the join awards.
        var advancement = level.getServer().getAdvancements().get(dev.agartha.quest.SunLens.ADVANCEMENT);
        boolean criterion = advancement != null && advancement.value().criteria().containsKey("assembled");
        out.addProperty("advancement_ready", criterion);
        if (!criterion) problems.add("no " + dev.agartha.quest.SunLens.ADVANCEMENT + " advancement with an 'assembled' criterion");
        out.addProperty("halves_left", player.getInventory().countItem(keeper) + player.getInventory().countItem(temple));
        if (!joined) problems.add("the trusted player could not join the lens");
        if (player.getInventory().countItem(keeper) + player.getInventory().countItem(temple) != 0) problems.add("halves left after joining");
        dev.agartha.vril.Standing.set(player, dev.agartha.vril.Faction.SEEKERS, 0);
        return out;
    }

    /** The first {@code block} (or Star Lens, when null) in the nearest {@code name}. */
    private static BlockPos find(ServerLevel level, BlockPos hub, String name, Block block, JsonArray problems) {
        Holder<Structure> holder = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(ResourceKey.create(
                Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, name))).orElse(null);
        var found = holder == null ? null : level.getChunkSource().getGenerator()
                .findNearestMapStructure(level, HolderSet.direct(holder), hub, 256, false);
        if (found == null) {
            problems.add("no " + name + " within 256 chunks");
            return null;
        }
        int cx = found.getFirst().getX() >> 4, cz = found.getFirst().getZ() >> 4;
        StructureStart start = level.getChunk(cx, cz).getStartForStructure(holder.value());
        if (start == null || !start.isValid()) {
            problems.add("no " + name + " start in chunk " + cx + "," + cz);
            return null;
        }
        BoundingBox box = start.getBoundingBox();
        for (int x = (box.minX() >> 4) - 1; x <= (box.maxX() >> 4) + 1; x++) {
            for (int z = (box.minZ() >> 4) - 1; z <= (box.maxZ() >> 4) + 1; z++) level.getChunk(x, z);
        }
        int count = 0;
        BlockPos first = null;
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            Block here = level.getBlockState(pos).getBlock();
            if (block == null ? here instanceof dev.agartha.vril.StarLensBlock : here == block) {
                count++;
                if (first == null) first = pos.immutable();
            }
        }
        if (count != 1) problems.add(name + ": expected 1 " + (block == null ? "Star Lens" : "cradle") + ", found " + count);
        return first;
    }

    private static JsonObject structure(ServerLevel level, BlockPos hub, String name) {
        JsonObject out = new JsonObject();
        JsonArray problems = new JsonArray();
        out.add("problems", problems);
        Holder<Structure> holder = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(ResourceKey.create(
                Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, name))).orElse(null);
        var found = holder == null ? null : level.getChunkSource().getGenerator()
                .findNearestMapStructure(level, HolderSet.direct(holder), hub, 256, false);
        if (found == null) {
            problems.add("none within 256 chunks of the hub Maw");
            return out;
        }
        int cx = found.getFirst().getX() >> 4, cz = found.getFirst().getZ() >> 4;
        StructureStart start = level.getChunk(cx, cz).getStartForStructure(holder.value());
        if (start == null || !start.isValid()) {
            problems.add("no structure start in chunk " + cx + "," + cz);
            return out;
        }
        BoundingBox box = start.getPieces().getFirst().getBoundingBox();
        for (int x = (box.minX() >> 4) - 1; x <= (box.maxX() >> 4) + 1; x++) {
            for (int z = (box.minZ() >> 4) - 1; z <= (box.maxZ() >> 4) + 1; z++) level.getChunk(x, z);
        }
        out.addProperty("bounds", box.minX() + "," + box.minY() + "," + box.minZ() + " .. " + box.maxX() + "," + box.maxY() + "," + box.maxZ());
        if (name.startsWith("sun_temple") && start.getPieces().getFirst() instanceof PoolElementStructurePiece piece) {
            out.add("light", light(level, box, piece, problems));
        }
        if (name.startsWith("sun_temple") && start.getPieces().getFirst() instanceof PoolElementStructurePiece piece) {
            out.add("hall_of_hands", hallOfHands(level, box, piece, problems));
        }
        if (name.startsWith("keeper_library") && start.getPieces().getFirst() instanceof PoolElementStructurePiece piece) {
            out.add("played", playLibrary(level, box, piece, problems));
            int lights = 0, columns = 0;
            for (int x = box.minX(); x <= box.maxX(); x++) {
                for (int z = box.minZ(); z <= box.maxZ(); z++) {
                    if (Math.floorMod(x, 4) != 0 || Math.floorMod(z, 4) != 0) continue;
                    columns++;
                    for (int y = box.minY() - 1; y > level.getMinBuildHeight(); y--) {
                        if (level.getBlockState(new BlockPos(x, y, z)).is(Blocks.LIGHT)) {
                            lights++;
                            break;
                        }
                    }
                }
            }
            out.addProperty("underglow_lights", lights + " of " + columns + " grid columns");
            if (lights == 0) problems.add("no underglow under the library");
        }
        out.add("doors", solve(level, box, problems));
        if (name.startsWith("sun_temple") && start.getPieces().getFirst() instanceof PoolElementStructurePiece piece) {
            JsonObject trial = new JsonObject();
            if (SunTempleTrial.won(level, piece)) problems.add("the balcony stair stands before the trial");
            int before = count(level, box).getOrDefault(SealBlock.Puzzle.TRIAL, 0);
            var simulation = SunTempleTrial.simulate(level, piece);
            trial.addProperty("phases", simulation.phases().toString());
            trial.addProperty("seals_before", before);
            trial.addProperty("seals_after", count(level, box).getOrDefault(SealBlock.Puzzle.TRIAL, 0));
            trial.addProperty("stair", SunTempleTrial.won(level, piece));
            boolean freed = SunTempleTrial.stairFreesStandingEntity(level, piece);
            trial.addProperty("standing_entity_freed", freed);
            trial.addProperty("waited_for_clear_entrance", simulation.waitedForClearEntrance());
            trial.addProperty("entrance_closed_during_fight", simulation.entranceClosedDuringFight());
            trial.addProperty("boss_spawned", simulation.bossSpawned());
            trial.addProperty("free_to_fight", simulation.freeToFight());
            trial.addProperty("props_removed_on_reset", simulation.propsRemovedOnReset());
            trial.addProperty("entrance_reopened_on_reset", simulation.entranceReopenedOnReset());
            trial.addProperty("entrance_reopened_on_victory", simulation.entranceReopenedOnVictory());
            if (!simulation.waitedForClearEntrance()) problems.add("the trial sealed an occupied entrance");
            if (!simulation.entranceClosedDuringFight()) problems.add("the entrance was open during the fight");
            if (!simulation.bossSpawned()) problems.add("the Sunwarden did not appear");
            if (!simulation.freeToFight()) problems.add("the fighters are slowed, or can break the dome");
            if (!simulation.propsRemovedOnReset()) problems.add("abandoning the fight left its mirrors or pillars");
            if (!simulation.entranceReopenedOnReset()) problems.add("abandoning the fight did not reopen the entrance");
            if (!simulation.entranceReopenedOnVictory()) problems.add("winning the fight did not reopen the entrance");
            if (!simulation.phases().equals(dev.agartha.boss.SunwardenFight.PHASES)) problems.add("the fight's phases ran " + simulation.phases());
            if (!freed) problems.add("an entity standing where the stair rises stays stuck in it");
            if (!SunTempleTrial.won(level, piece)) problems.add("no stair after the trial");
            if (before == 0 || count(level, box).getOrDefault(SealBlock.Puzzle.TRIAL, 0) != 0) {
                problems.add("the balcony seal did not open with the trial");
            }
            out.add("trial", trial);
        }
        Map<SealBlock.Puzzle, Integer> left = count(level, box);
        out.addProperty("seals_left", left.toString());
        if (!left.isEmpty()) problems.add("seals still standing: " + left);
        return out;
    }

    /** Check the generated pieces, play the route with spares from the rack, and test the two-beam gate. */
    private static JsonObject light(ServerLevel level, BoundingBox box, PoolElementStructurePiece piece, JsonArray problems) {
        JsonObject out = new JsonObject();
        var court = SunCourtProcessor.court(level.getSeed(), piece.getPosition());
        int seals = count(level, box).getOrDefault(SealBlock.Puzzle.LIGHT, 0);
        out.addProperty("seals", seals);
        out.addProperty("mirrors", court.mirrors().size());
        for (var entry : court.mirrors().entrySet()) {
            BlockState state = level.getBlockState(world(piece, entry.getKey()));
            if (!state.is(AgarthaBlocks.SUN_TEMPLE_MIRROR.get())
                    || state.getValue(SunOpticBlock.FACING) != piece.getRotation().rotate(entry.getValue())
                    || !state.getValue(SunOpticBlock.DIAGONAL)) {
                problems.add("generated mirror differs from the seeded layout at " + entry.getKey().toShortString());
            }
        }
        for (BlockPos shade : court.shades()) {
            if (level.getBlockState(world(piece, shade)).isAir()) problems.add("missing shade pillar at " + shade.toShortString());
        }
        List<BlockPos> lenses = List.of(world(piece, new BlockPos(13, 8, 52)), world(piece, new BlockPos(65, 8, 52)));
        out.addProperty("court_origin", piece.getPosition().toShortString());
        out.addProperty("court_rotation", piece.getRotation().name());
        out.addProperty("lenses", lenses.toString());
        if (seals == 0 || !lenses.stream().allMatch(pos -> level.getBlockState(pos).is(AgarthaBlocks.DAWN_LENS.get())
                && level.getBlockState(pos).getLightEmission() > 0
                && PuzzleDoors.keyedLens(level, pos))) {
            problems.add("light puzzle missing its two lenses or closed seals");
            return out;
        }
        if (lenses.stream().anyMatch(pos -> PuzzleDoors.beamHit(level, pos) != null)) {
            problems.add("a lens strikes the sealed door with the court as found");
        }
        int idleBeams = PuzzleDoors.pulseLightCourt(level, piece);
        out.addProperty("idle_beams", idleBeams);
        if (idleBeams != 2) problems.add("both lenses should pulse before the first interaction");

        BlockPos rack = world(piece, new BlockPos(51, 7, 58));
        ItemStack rackMirrors = ItemStack.EMPTY;
        if (level.getBlockEntity(rack) instanceof Container barrel
                && barrel.getItem(0).is(AgarthaBlocks.SUN_TEMPLE_MIRROR.get().asItem())) {
            rackMirrors = barrel.getItem(0).copy();
        }
        int spareCount = rackMirrors.getCount();
        List<BlockPos> spares = court.solution().keySet().stream().filter(pos -> !court.mirrors().containsKey(pos)).toList();
        out.addProperty("spares_in_rack", spareCount);
        out.addProperty("spares_needed", spares.size());
        out.addProperty("spare_sockets", spares.toString());
        if (spares.size() != 4 || spareCount != 6) problems.add("incorrect number of spare mirrors");
        ServerPlayer player = FakePlayerFactory.getMinecraft(level);
        for (var entry : court.solution().entrySet()) {
            BlockPos local = entry.getKey();
            BlockPos at = world(piece, local);
            if (!level.getBlockState(at.below()).is(Blocks.CHISELED_QUARTZ_BLOCK)) {
                problems.add("no socket under " + at.toShortString());
            }
            if (spares.contains(local)) {
                if (!level.getBlockState(at).isAir()) problems.add("spare socket is occupied at " + at.toShortString());
                continue;
            }
            aimMirror(level, player, at, piece.getRotation().rotate(entry.getValue()), ItemStack.EMPTY, problems);
        }
        if (lenses.stream().anyMatch(pos -> PuzzleDoors.beamHit(level, pos) != null)) {
            problems.add("the route works before using spare mirrors");
        }
        for (BlockPos spare : spares) {
            if (spare.getX() >= 39) {
                aimMirror(level, player, world(piece, spare), piece.getRotation().rotate(court.solution().get(spare)),
                        rackMirrors, problems);
            }
        }
        if (lenses.stream().filter(pos -> PuzzleDoors.beamHit(level, pos) != null).count() != 1) {
            problems.add("completing only the east route did not give exactly one beam");
        }
        PuzzleDoors.flushPending();
        if (count(level, box).getOrDefault(SealBlock.Puzzle.LIGHT, 0) != seals) problems.add("one beam alone opened the door");
        BlockPos westLens = lenses.getFirst();
        BlockState westLensState = level.getBlockState(westLens);
        level.setBlock(westLens, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        PuzzleDoors.evaluateNow(level, world(piece, new BlockPos(39, 8, 48)));
        if (count(level, box).getOrDefault(SealBlock.Puzzle.LIGHT, 0) != seals) {
            problems.add("the east beam opened the door after the west Dawn Lens was removed");
        }
        level.setBlock(westLens, westLensState, Block.UPDATE_CLIENTS);
        for (BlockPos spare : spares) {
            if (spare.getX() < 39) {
                aimMirror(level, player, world(piece, spare), piece.getRotation().rotate(court.solution().get(spare)),
                        rackMirrors, problems);
            }
        }
        long striking = lenses.stream().filter(pos -> PuzzleDoors.beamHit(level, pos) != null).count();
        out.addProperty("lenses_striking", striking);
        out.addProperty("spares_remaining", rackMirrors.getCount());
        if (rackMirrors.getCount() != spareCount - spares.size()) problems.add("player placement did not consume four mirrors");
        PuzzleDoors.flushPending();
        int after = count(level, box).getOrDefault(SealBlock.Puzzle.LIGHT, 0);
        out.addProperty("seals_after", after);
        if (striking != 2 || after != 0) problems.add("both completed beams did not open the great door");
        int solvedBeams = PuzzleDoors.pulseLightCourt(level, piece);
        out.addProperty("solved_beams", solvedBeams);
        if (solvedBeams != 0) problems.add("lens particles kept pulsing after the seals opened");
        return out;
    }

    private static void aimMirror(ServerLevel level, ServerPlayer player, BlockPos pos, Direction facing,
            ItemStack spares, JsonArray problems) {
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 2.5);
        if (level.getBlockState(pos).isAir() && !spares.isEmpty()) useOptic(level, player, pos.below(), spares);
        if (!level.getBlockState(pos).is(AgarthaBlocks.SUN_TEMPLE_MIRROR.get())) {
            problems.add("missing mirror after player placement at " + pos.toShortString());
            return;
        }
        // Eighth turns: the target is a diagonal position, at most seven clicks away.
        for (int turns = 0; turns < 7 && !aimed(level.getBlockState(pos), facing); turns++) {
            useOptic(level, player, pos, ItemStack.EMPTY);
        }
        if (!aimed(level.getBlockState(pos), facing)) {
            problems.add("empty-hand turn did not aim the mirror at " + pos.toShortString());
        }
    }

    private static boolean aimed(BlockState state, Direction facing) {
        return state.getValue(SunOpticBlock.FACING) == facing && state.getValue(SunOpticBlock.DIAGONAL);
    }

    private static void useOptic(ServerLevel level, ServerPlayer player, BlockPos pos, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false));
    }

    /** The Keeper Library as a player meets it: each answer is put in its bowl and each wrong lever
     *  flipped by a click through the game's own handling (events, item use, block use), and the
     *  door checks run as the end of the tick runs them. Every door must open. */
    private static JsonObject playLibrary(ServerLevel level, BoundingBox box, PoolElementStructurePiece piece, JsonArray problems) {
        JsonObject out = new JsonObject();
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
        List<BlockPos> bowls = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (level.getBlockEntity(pos) instanceof OfferingBowlBlockEntity) bowls.add(pos.immutable());
        }
        Map<SealBlock.Puzzle, Integer> before = count(level, box);
        JsonArray steps = new JsonArray();
        for (BlockPos bowl : bowls) {
            Block key = level.getBlockState(bowl.below(2)).getBlock();
            ItemStack answer = key == Blocks.DRIED_KELP_BLOCK ? new ItemStack(Items.MAP)
                    : key == Blocks.HONEYCOMB_BLOCK ? new ItemStack(Items.CLOCK)
                    : key == Blocks.MOSS_BLOCK ? new ItemStack(AgarthaVrilItems.GLYPH_FRAGMENT.get()) : ItemStack.EMPTY;
            if (answer.isEmpty()) continue;
            String name = answer.getItem().toString();
            player.setPos(bowl.getX() + 0.5, bowl.getY(), bowl.getZ() + 2.5);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, answer);
            var result = player.gameMode.useItemOn(player, level, answer, net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(bowl), Direction.UP, bowl, false));
            String given = name;
            PuzzleDoors.flushPending();
            String contents = level.getBlockEntity(bowl) instanceof OfferingBowlBlockEntity entity ? entity.stacks().toString() : "?";
            steps.add(key + " " + bowl.toShortString() + ": " + given + " -> " + result.getClass().getSimpleName()
                    + ", bowl now " + contents + ", seals " + count(level, box));
        }
        int[][] controls = {{20, 17, 20, 16}, {23, 19, 24, 19}, {22, 22, 23, 24},
                {18, 22, 17, 24}, {17, 19, 16, 19}};
        BlockPos hatch = world(piece, new BlockPos(20, 8, 20));
        for (int[] control : controls) {
            BlockPos lever = world(piece, new BlockPos(control[0], 9, control[1]));
            BlockState state = level.getBlockState(lever);
            if (!(state.getBlock() instanceof LeverBlock)) {
                problems.add("missing library vault lever at " + lever.toShortString());
                return out;
            }
            level.setBlock(lever, state.setValue(LeverBlock.POWERED, false), Block.UPDATE_ALL);
        }
        PuzzleDoors.evaluateNow(level, hatch);
        if (count(level, box).getOrDefault(SealBlock.Puzzle.LEVERS, 0) != 9) {
            problems.add("the library vault opened with every lever off");
        }

        BlockPos candle = world(piece, new BlockPos(20, 10, 16));
        BlockState candleState = level.getBlockState(candle);
        if (!candleState.is(Blocks.CANDLE)) {
            problems.add("missing north verse candle");
            return out;
        }
        level.setBlock(candle, candleState.setValue(BlockStateProperties.LIT, false), Block.UPDATE_ALL);
        int flipped = 0;
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        for (int[] control : controls) {
            BlockPos lever = world(piece, new BlockPos(control[0], 9, control[1]));
            BlockPos verse = world(piece, new BlockPos(control[2], 9, control[3]));
            if (!level.getBlockState(verse).is(Blocks.BOOKSHELF)) continue;
            player.setPos(lever.getX() + 0.5, lever.getY(), lever.getZ() + 1.5);
            player.gameMode.useItemOn(player, level, ItemStack.EMPTY, net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(lever), Direction.UP, lever, false));
            PuzzleDoors.flushPending();
            flipped++;
        }
        if (count(level, box).getOrDefault(SealBlock.Puzzle.LEVERS, 0) != 9) {
            problems.add("the library vault opened while a verse candle was out");
        }
        player.setPos(candle.getX() + 0.5, candle.getY(), candle.getZ() + 1.5);
        var flint = new ItemStack(Items.FLINT_AND_STEEL);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, flint);
        player.gameMode.useItemOn(player, level, flint, net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(candle), Direction.UP, candle, false));
        PuzzleDoors.flushPending();
        Map<SealBlock.Puzzle, Integer> after = count(level, box);
        out.add("steps", steps);
        out.addProperty("levers_flipped", flipped);
        out.addProperty("seals_before", before.toString());
        out.addProperty("seals_after", after.toString());
        if (after.getOrDefault(SealBlock.Puzzle.OFFERING, 0) > 0) problems.add("played: offering doors stayed shut " + after);
        if (after.getOrDefault(SealBlock.Puzzle.LEVERS, 0) > 0) problems.add("played: the lever hatch stayed shut " + after);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return out;
    }

    /** Template layout of the Sun Temple's hall of hands (generate_sun_temple.py). */
    private static final int[] HAND_ROWS = {33, 35, 37, 39};
    private static final int[] HAND_COLUMNS = {15, 16, 17, 18, 20, 21, 22, 23, 24, 26, 27, 28, 29, 30};
    private static final int HAND_Y = 6, MURAL_Y = 9, MURAL_Z = 31;

    /** The dealt lever puzzle: every lever's key agrees with its mural tile, some start wrong, no
     *  marker block is left, and the answer differs from an all-up or all-down wall. */
    private static JsonObject hallOfHands(ServerLevel level, BoundingBox box, PoolElementStructurePiece piece, JsonArray problems) {
        JsonObject out = new JsonObject();
        int levers = 0, up = 0, wrong = 0, disagree = 0;
        StringBuilder wall = new StringBuilder();
        for (int row = 0; row < HAND_ROWS.length; row++) {
            if (row > 0) wall.append('/');
            for (int x : HAND_COLUMNS) {
                BlockPos lever = world(piece, new BlockPos(x, HAND_Y, HAND_ROWS[row]));
                BlockPos tile = world(piece, new BlockPos(x, MURAL_Y + row, MURAL_Z));
                BlockState state = level.getBlockState(lever);
                if (!(state.getBlock() instanceof LeverBlock)) continue;
                levers++;
                boolean key = level.getBlockState(lever.below(2)).is(PuzzleDoors.KEY);
                boolean sun = level.getBlockState(tile).is(dev.agartha.registry.AgarthaBlocks.SUN_INLAY.get());
                wall.append(sun ? 'S' : '.');
                if (key != sun) disagree++;
                if (key) up++;
                if (state.getValue(LeverBlock.POWERED) != key) wrong++;
            }
        }
        int markers = 0;
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            BlockState state = level.getBlockState(pos);
            if (state.is(Blocks.RAW_IRON_BLOCK) || state.is(Blocks.RAW_COPPER_BLOCK)) markers++;
        }
        out.addProperty("levers", levers);
        out.addProperty("answer_up", up);
        out.addProperty("start_wrong", wrong);
        out.addProperty("mural", wall.toString());
        out.addProperty("key_mural_disagree", disagree);
        out.addProperty("markers_left", markers);
        if (levers != HAND_ROWS.length * HAND_COLUMNS.length) problems.add("hall of hands has " + levers + " levers");
        if (disagree > 0) problems.add(disagree + " levers' keys disagree with the mural");
        if (wrong == 0) problems.add("every hand starts in place");
        if (up == 0 || up == levers) problems.add("the dealt answer is all one way");
        if (markers > 0) problems.add(markers + " lever-puzzle markers left unprocessed");
        return out;
    }

    private static BlockPos world(PoolElementStructurePiece piece, BlockPos local) {
        return piece.getPosition().offset(net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.transform(
                local, net.minecraft.world.level.block.Mirror.NONE, piece.getRotation(), BlockPos.ZERO));
    }

    /** The lever, fire and offering doors: shut as found, open once every element is set to its key. */
    static JsonObject solve(ServerLevel level, BoundingBox box, JsonArray problems) {
        JsonObject out = new JsonObject();
        List<BlockPos> levers = new ArrayList<>(), fires = new ArrayList<>(), bowls = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof LeverBlock && state.getValue(LeverBlock.FACE) == AttachFace.FLOOR) levers.add(pos.immutable());
            else if (state.getBlock() instanceof CampfireBlock) fires.add(pos.immutable());
            else if (level.getBlockEntity(pos) instanceof OfferingBowlBlockEntity) bowls.add(pos.immutable());
        }
        Map<SealBlock.Puzzle, Integer> before = count(level, box);
        out.addProperty("seals_before", before.toString());
        out.addProperty("levers", levers.size());
        out.addProperty("fires", fires.size());
        out.addProperty("bowls", bowls.size());
        List<BlockPos> elements = new ArrayList<>(levers);
        elements.addAll(fires);
        elements.addAll(bowls);
        // As found, no door may open.
        for (BlockPos pos : elements) PuzzleDoors.evaluateNow(level, pos);
        Map<SealBlock.Puzzle, Integer> asFound = count(level, box);
        for (SealBlock.Puzzle puzzle : new SealBlock.Puzzle[] {SealBlock.Puzzle.LEVERS, SealBlock.Puzzle.FIRES, SealBlock.Puzzle.OFFERING}) {
            if (!before.getOrDefault(puzzle, 0).equals(asFound.getOrDefault(puzzle, 0))) {
                problems.add("a " + puzzle.getSerializedName() + " door opened before it was solved");
            }
        }
        // A wrong offering must not open a bowl door either.
        for (BlockPos bowl : bowls) {
            if (level.getBlockEntity(bowl) instanceof OfferingBowlBlockEntity entity) entity.setOffering(new ItemStack(Items.DIRT));
        }
        for (BlockPos bowl : bowls) PuzzleDoors.evaluateNow(level, bowl);
        if (!before.getOrDefault(SealBlock.Puzzle.OFFERING, 0).equals(count(level, box).getOrDefault(SealBlock.Puzzle.OFFERING, 0))) {
            problems.add("an offering door opened for dirt");
        }
        // Solve.
        // Levers and bowls are used as a player uses them: a click on the lever, an item put in the bowl.
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
        for (BlockPos lever : levers) {
            BlockState state = level.getBlockState(lever);
            if (state.getValue(LeverBlock.POWERED) != keyed(level, lever)) {
                state.useWithoutItem(level, player, new net.minecraft.world.phys.BlockHitResult(
                        net.minecraft.world.phys.Vec3.atCenterOf(lever), Direction.UP, lever, false));
            }
        }
        for (BlockPos fire : fires) {
            level.setBlock(fire, level.getBlockState(fire).setValue(CampfireBlock.LIT, keyed(level, fire)), Block.UPDATE_ALL);
        }
        for (BlockPos bowl : bowls) {
            if (level.getBlockEntity(bowl) instanceof OfferingBowlBlockEntity entity) entity.setOffering(ItemStack.EMPTY);
            ItemStack answer = answer(level.getBlockState(bowl.below(2)).getBlock());
            if (answer.isEmpty()) continue;
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, answer);
            level.getBlockState(bowl).useItemOn(answer, level, player, net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(bowl), Direction.UP, bowl, false));
            if (level.getBlockEntity(bowl) instanceof OfferingBowlBlockEntity entity && entity.stacks().isEmpty()) {
                problems.add("the bowl at " + bowl.toShortString() + " refused " + answer.getHoverName().getString());
            }
        }
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        for (BlockPos pos : elements) PuzzleDoors.evaluateNow(level, pos);
        Map<SealBlock.Puzzle, Integer> after = count(level, box);
        out.addProperty("seals_after", after.toString());
        for (SealBlock.Puzzle puzzle : new SealBlock.Puzzle[] {SealBlock.Puzzle.LEVERS, SealBlock.Puzzle.FIRES, SealBlock.Puzzle.OFFERING}) {
            if (after.getOrDefault(puzzle, 0) > 0) problems.add(after.get(puzzle) + " " + puzzle.getSerializedName() + " seal blocks stay once solved");
        }
        return out;
    }

    private static boolean keyed(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos.below(2)).is(PuzzleDoors.KEY);
    }

    private static ItemStack answer(Block key) {
        if (key == Blocks.AMETHYST_BLOCK) return new ItemStack(Items.AMETHYST_SHARD);
        if (key == Blocks.GLOWSTONE) return new ItemStack(AgarthaVrilItems.SUNSHARD.get());
        if (key == Blocks.WHITE_WOOL) return new ItemStack(Items.WHITE_WOOL);
        if (key == Blocks.DRIED_KELP_BLOCK) return new ItemStack(Items.MAP);
        if (key == Blocks.HONEYCOMB_BLOCK) return new ItemStack(Items.CLOCK);
        if (key == Blocks.MOSS_BLOCK) return new ItemStack(AgarthaVrilItems.GLYPH_FRAGMENT.get());
        if (key == Blocks.HAY_BLOCK) return new ItemStack(Items.FEATHER);
        return ItemStack.EMPTY;
    }

    static Map<SealBlock.Puzzle, Integer> count(ServerLevel level, BoundingBox box) {
        Map<SealBlock.Puzzle, Integer> out = new EnumMap<>(SealBlock.Puzzle.class);
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof SealBlock) out.merge(state.getValue(SealBlock.PUZZLE), 1, Integer::sum);
        }
        return out;
    }
}
