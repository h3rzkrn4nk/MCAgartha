package dev.agartha.world.puzzle;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.registry.AgarthaVrilItems;
import dev.agartha.vril.OfferingBowlBlockEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Puzzle doors in the temples. A door is a wall of {@link SealBlock}s; the puzzle that opens it
 * stands within {@link #REACH} blocks. Its answer is in the build itself, hidden under the floor:
 * the block two below each lever, campfire or Offering Bowl is its key. Nothing is stored, so a
 * door is open exactly when its seals are gone.
 *
 * <ul>
 *   <li>Floor levers use their hidden keys or, in the Keeper Library, the adjacent verse posts.</li>
 *   <li>Campfires must burn over {@link #KEY} and be out elsewhere.</li>
 *   <li>Each Offering Bowl must hold the item its key block names ({@link #ANSWERS}); the offering is used up.</li>
 *   <li>A beam leaves each dawn lens along its facing. A Sun Temple Mirror is a diagonal pane that
 *       turns the beam a right angle from its reflective side ({@link MirrorOptics#reflect}). Players turn mirrors by hand to aim the light at a seal.</li>
 * </ul>
 */
public final class PuzzleDoors {
    /** How far around the touched block the check looks for seals and their puzzle. */
    public static final int REACH = 24;
    private static final int BEAM_STEPS = 96;
    private static final int BEAM_PARTICLE_INTERVAL = 5;
    private static final int BEAM_PULSE_PERIOD = 45;
    private static final BlockPos LIGHT_DOOR_MIN = new BlockPos(37, 6, 44);
    private static final BlockPos LIGHT_DOOR_MAX = new BlockPos(41, 12, 44);
    private static final List<BlockPos> DAWN_LENSES = List.of(new BlockPos(13, 8, 52), new BlockPos(65, 8, 52));
    /** A lever, fire or bowl belongs to a door only this close to one of its seals. */
    private static final int DOOR_REACH = 16;
    /** How far along the touched block's level a light source may stand. */
    private static final int BEAM_REACH = 56;
    /** Under a lever or campfire: it must be on or lit. */
    public static final Block KEY = Blocks.RAW_GOLD_BLOCK;
    /** Under an Offering Bowl: what the bowl must hold. */
    private static final Map<Block, Predicate<ItemStack>> ANSWERS = new HashMap<>();
    private static final Map<ServerLevel, Set<BlockPos>> PENDING = new HashMap<>();

    static {
        // Heart of the Sun, the Sun Gate: Song, Light and Silence.
        ANSWERS.put(Blocks.AMETHYST_BLOCK, stack -> stack.is(Items.AMETHYST_SHARD));
        ANSWERS.put(Blocks.GLOWSTONE, stack -> stack.is(AgarthaVrilItems.SUNSHARD.get()));
        ANSWERS.put(Blocks.WHITE_WOOL, stack -> stack.is(ItemTags.WOOL));
        // Keeper Library riddles.
        ANSWERS.put(Blocks.DRIED_KELP_BLOCK, stack -> stack.is(Items.MAP) || stack.is(Items.FILLED_MAP));
        ANSWERS.put(Blocks.HONEYCOMB_BLOCK, stack -> stack.is(Items.CLOCK));
        ANSWERS.put(Blocks.MOSS_BLOCK, stack -> stack.is(AgarthaVrilItems.GLYPH_FRAGMENT.get()));
        ANSWERS.put(Blocks.HAY_BLOCK, stack -> stack.is(Items.FEATHER));
        // Atlantis, the tithe lock: the Tide-Keeper's Ledger, west to east.
        ANSWERS.put(Blocks.CHISELED_TUFF, stack -> stack.is(Items.NAUTILUS_SHELL));
        ANSWERS.put(Blocks.POLISHED_TUFF, stack -> stack.is(Items.PRISMARINE_CRYSTALS));
        ANSWERS.put(Blocks.TUFF_BRICKS, stack -> stack.is(Items.GLOW_INK_SAC));
    }

    private PuzzleDoors() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(PuzzleDoors::onUse);
        // A mirror set on a socket can complete the light's path.
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent.class, event -> {
            if (event.getLevel() instanceof ServerLevel level && (isMirror(event.getPlacedBlock()) || isLens(event.getPlacedBlock()))
                    && nearest(level, event.getPos(), SealBlock.Puzzle.LIGHT) != null) {
                check(level, event.getPos());
            }
        });
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, PuzzleDoors::onServerTick);
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        flushPending();
        if (event.getServer().getTickCount() % BEAM_PARTICLE_INTERVAL != 0) return;
        for (ServerLevel level : event.getServer().getAllLevels()) {
            Set<StructureStart> visibleTemples = new HashSet<>();
            for (ServerPlayer player : level.players()) {
                visibleTemples.addAll(SunTempleTrial.templeStarts(level, player.chunkPosition()));
            }
            for (StructureStart temple : visibleTemples) {
                if (temple.getPieces().getFirst() instanceof PoolElementStructurePiece piece) pulseLightCourt(level, piece);
            }
        }
    }

    /** Emit one pulse from each loaded lens while the temple's great door has any light seals. */
    public static int pulseLightCourt(ServerLevel level, PoolElementStructurePiece piece) {
        boolean sealed = false;
        for (BlockPos local : BlockPos.betweenClosed(LIGHT_DOOR_MIN, LIGHT_DOOR_MAX)) {
            BlockPos pos = SunTempleTrial.world(piece, local);
            if (!level.isLoaded(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof SealBlock && state.getValue(SealBlock.PUZZLE) == SealBlock.Puzzle.LIGHT) {
                sealed = true;
                break;
            }
        }
        if (!sealed) return 0;

        int beams = 0;
        for (int i = 0; i < DAWN_LENSES.size(); i++) {
            BlockPos lens = SunTempleTrial.world(piece, DAWN_LENSES.get(i));
            if (!level.isLoaded(lens) || !isLens(level.getBlockState(lens))) continue;
            long tick = Math.floorMod(level.getGameTime() + i * (BEAM_PULSE_PERIOD / 2), BEAM_PULSE_PERIOD);
            float pulse = (float) Math.cos(2.0 * Math.PI * tick / BEAM_PULSE_PERIOD);
            var glow = new DustColorTransitionOptions(
                    new org.joml.Vector3f(1F, 0.957F, 0.804F), new org.joml.Vector3f(1F, 0.718F, 0.42F), 1.0F + 0.16F * pulse);
            beam(level, lens, (pos, direction, half) -> {
                // A whole block of beam, or (at a mirror) the half from the entry face to the
                // mirror's centre or from the centre out: the light visibly turns the corner there.
                double cx = pos.getX() + 0.5 + half * 0.25 * direction.getStepX();
                double cz = pos.getZ() + 0.5 + half * 0.25 * direction.getStepZ();
                double spread = half == 0 ? 0.17 : 0.08;
                level.sendParticles(glow, cx, pos.getY() + 0.5, cz, half == 0 ? 2 : 1,
                        direction.getAxis() == Direction.Axis.X ? spread : 0.025, 0.025,
                        direction.getAxis() == Direction.Axis.Z ? spread : 0.025, 0);
            });
            beams++;
        }
        return beams;
    }

    /** Check the puzzles around {@code pos} at the end of this tick, once the change has settled. */
    public static void check(ServerLevel level, BlockPos pos) {
        PENDING.computeIfAbsent(level, l -> new LinkedHashSet<>()).add(pos.immutable());
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()
                || event.getHand() != InteractionHand.MAIN_HAND) return;
        ServerLevel level = player.serverLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        if (isMirror(state) && !player.isShiftKeyDown() && event.getItemStack().isEmpty()) {
            boolean nearSeal = nearest(level, pos, SealBlock.Puzzle.LIGHT) != null;
            if (!nearSeal && !state.is(AgarthaBlocks.SUN_TEMPLE_MIRROR.get())) return;
            EnumProperty<Direction> property = facingProperty(state);
            Direction facing = state.getValue(property);
            if (state.is(AgarthaBlocks.SUN_TEMPLE_MIRROR.get())) {
                // An eighth of a turn clockwise: square, diagonal, the next square, and so on.
                level.setBlock(pos, state.getValue(SunOpticBlock.DIAGONAL)
                        ? state.setValue(property, facing.getClockWise()).setValue(SunOpticBlock.DIAGONAL, false)
                        : state.setValue(SunOpticBlock.DIAGONAL, true), Block.UPDATE_ALL);
            } else {
                Direction next = facing.getAxis().isHorizontal() ? facing.getClockWise() : Direction.NORTH;
                level.setBlock(pos, state.setValue(property, next), Block.UPDATE_ALL);
            }
            level.playSound(null, pos, AgarthaSounds.cue("block.puzzle.turn"), SoundSource.BLOCKS, 1F, 1F);
            event.setCancellationResult(InteractionResult.CONSUME);
            event.setCanceled(true);
            if (nearSeal) check(level, pos);
            return;
        }
        if (state.getBlock() instanceof LeverBlock || state.getBlock() instanceof CampfireBlock
                || isLens(state) || state.getBlock() instanceof CandleBlock) {
            check(level, pos);
        }
    }

    private static BlockPos nearest(ServerLevel level, BlockPos center, SealBlock.Puzzle puzzle) {
        for (BlockPos pos : BlockPos.withinManhattan(center, REACH, REACH, REACH)) {
            if (!level.isLoaded(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof SealBlock && state.getValue(SealBlock.PUZZLE) == puzzle) return pos.immutable();
        }
        return null;
    }

    /** Run the checks queued by {@link #check} (the end of each server tick; validation calls it too). */
    public static void flushPending() {
        if (PENDING.isEmpty()) return;
        Map<ServerLevel, Set<BlockPos>> work = new HashMap<>(PENDING);
        PENDING.clear();
        work.forEach((level, positions) -> positions.forEach(pos -> evaluate(level, pos)));
    }

    /** For validation: check the puzzles around a point now rather than at the end of the tick. */
    public static void evaluateNow(ServerLevel level, BlockPos center) {
        evaluate(level, center);
    }

    /** For validation: whether a lens has the light key under it (it must reach the door). */
    public static boolean keyedLens(ServerLevel level, BlockPos rod) {
        return keyed(level, rod);
    }

    /** For validation: the light seal the beam from this lens strikes, or null. */
    public static BlockPos beamHit(ServerLevel level, BlockPos rod) {
        return beam(level, rod, null);
    }

    private static void evaluate(ServerLevel level, BlockPos center) {
        Map<SealBlock.Puzzle, List<BlockPos>> seals = new HashMap<>();
        List<BlockPos> levers = new ArrayList<>(), fires = new ArrayList<>(), bowls = new ArrayList<>(), rods = new ArrayList<>();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = -REACH; x <= REACH; x++) {
            for (int y = -REACH; y <= REACH; y++) {
                for (int z = -REACH; z <= REACH; z++) {
                    cursor.setWithOffset(center, x, y, z);
                    if (!level.isLoaded(cursor)) continue;
                    BlockState state = level.getBlockState(cursor);
                    if (state.isAir()) continue;
                    Block block = state.getBlock();
                    if (block instanceof SealBlock) {
                        seals.computeIfAbsent(state.getValue(SealBlock.PUZZLE), p -> new ArrayList<>()).add(cursor.immutable());
                    } else if (block instanceof LeverBlock && state.getValue(LeverBlock.FACE) == AttachFace.FLOOR) {
                        levers.add(cursor.immutable());
                    } else if (block instanceof CampfireBlock) {
                        fires.add(cursor.immutable());
                    } else if (level.getBlockEntity(cursor) instanceof OfferingBowlBlockEntity bowl && !bowl.doorOpened()) {
                        // A bowl whose door already opened answers for no other door: once that door's
                        // seals are gone it would otherwise fall to the next door and hold it shut.
                        bowls.add(cursor.immutable());
                    } else if (isLens(state)) {
                        rods.add(cursor.immutable());
                    }
                }
            }
        }
        if (seals.isEmpty()) return;
        // Each door is one connected group of seals; each lever, fire or bowl belongs to the nearest door.
        for (List<BlockPos> door : doors(seals.getOrDefault(SealBlock.Puzzle.LEVERS, List.of()))) {
            List<BlockPos> mine = nearestTo(door, levers, seals.get(SealBlock.Puzzle.LEVERS));
            boolean libraryVault = level.getBlockState(door.getFirst()).getValue(SealBlock.HINT) == 1;
            boolean solved = libraryVault ? libraryLeversMatch(level, mine) : !mine.isEmpty()
                    && mine.stream().allMatch(p -> level.getBlockState(p).getValue(LeverBlock.POWERED) == keyed(level, p));
            if (solved) open(level, door, center);
        }
        for (List<BlockPos> door : doors(seals.getOrDefault(SealBlock.Puzzle.FIRES, List.of()))) {
            List<BlockPos> mine = nearestTo(door, fires, seals.get(SealBlock.Puzzle.FIRES));
            if (!mine.isEmpty() && mine.stream().allMatch(p -> level.getBlockState(p).getValue(CampfireBlock.LIT) == keyed(level, p))) {
                open(level, door, center);
            }
        }
        for (List<BlockPos> door : doors(seals.getOrDefault(SealBlock.Puzzle.OFFERING, List.of()))) {
            List<BlockPos> mine = nearestTo(door, bowls, seals.get(SealBlock.Puzzle.OFFERING));
            if (!mine.isEmpty() && mine.stream().allMatch(p -> answered(level, p))) {
                for (BlockPos p : mine) {
                    if (level.getBlockEntity(p) instanceof OfferingBowlBlockEntity bowl) {
                        bowl.setOffering(ItemStack.EMPTY);
                        bowl.markDoorOpened();
                    }
                }
                open(level, door, center);
            }
        }
        if (seals.containsKey(SealBlock.Puzzle.LIGHT)) {
            // The lens may stand farther off than the seal: look along the mirrors' own level too.
            for (int x = -BEAM_REACH; x <= BEAM_REACH; x++) {
                for (int z = -BEAM_REACH; z <= BEAM_REACH; z++) {
                    cursor.setWithOffset(center, x, 0, z);
                    if (Math.abs(x) <= REACH && Math.abs(z) <= REACH || !level.isLoaded(cursor)) continue;
                    BlockState state = level.getBlockState(cursor);
                    if (isLens(state)) {
                        rods.add(cursor.immutable());
                    }
                }
            }
            // Lenses with the light key under them must all strike the same door (the Sun Temple's
            // two dawn lenses). Older rod-based puzzles can have a single source.
            List<BlockPos> keyedLenses = rods.stream().filter(rod -> keyed(level, rod)).toList();
            if (keyedLenses.size() < 2 && rods.stream().anyMatch(rod -> level.getBlockState(rod).is(AgarthaBlocks.DAWN_LENS.get()))) return;
            Map<BlockPos, BlockPos> hits = new HashMap<>();
            for (BlockPos rod : rods) {
                BlockPos hit = beamHit(level, rod);
                if (hit != null) hits.put(rod, hit);
            }
            for (List<BlockPos> door : doors(seals.get(SealBlock.Puzzle.LIGHT))) {
                boolean open = keyedLenses.isEmpty()
                        ? hits.values().stream().anyMatch(door::contains)
                        : keyedLenses.stream().allMatch(rod -> hits.containsKey(rod) && door.contains(hits.get(rod)));
                if (open) open(level, door, center);
            }
        }
    }

    /** Connected groups of seal blocks (touching on any side): one group is one door. */
    static List<List<BlockPos>> doors(List<BlockPos> seals) {
        List<List<BlockPos>> out = new ArrayList<>();
        Set<BlockPos> left = new LinkedHashSet<>(seals);
        while (!left.isEmpty()) {
            BlockPos first = left.iterator().next();
            left.remove(first);
            List<BlockPos> door = new ArrayList<>(List.of(first));
            for (int i = 0; i < door.size(); i++) {
                for (Direction direction : Direction.values()) {
                    BlockPos next = door.get(i).relative(direction);
                    if (left.remove(next)) door.add(next);
                }
            }
            out.add(door);
        }
        return out;
    }

    /** The elements nearer to this door than to any other seal of the same kind, and within {@link #DOOR_REACH}. */
    private static List<BlockPos> nearestTo(List<BlockPos> door, List<BlockPos> elements, List<BlockPos> allSeals) {
        List<BlockPos> mine = new ArrayList<>();
        for (BlockPos element : elements) {
            BlockPos nearest = null;
            double best = Double.MAX_VALUE;
            for (BlockPos seal : allSeals) {
                double d = seal.distSqr(element);
                if (d < best) {
                    best = d;
                    nearest = seal;
                }
            }
            if (best <= DOOR_REACH * DOOR_REACH && door.contains(nearest)) mine.add(element);
        }
        return mine;
    }

    /** The five authored controls each face a distinct, nearby verse post at lever height. */
    private static boolean libraryLeversMatch(ServerLevel level, List<BlockPos> levers) {
        if (levers.size() != 5) return false;
        Set<BlockPos> posts = new HashSet<>();
        int wholeVerses = 0;
        for (BlockPos lever : levers) {
            BlockPos post = null;
            boolean whole = false;
            for (BlockPos around : BlockPos.withinManhattan(lever, 2, 0, 2)) {
                if (!level.isLoaded(around)) continue;
                BlockState state = level.getBlockState(around);
                if (state.is(Blocks.BOOKSHELF) || state.is(AgarthaBlocks.VAEL_STONE_CRACKED.get())) {
                    post = around.immutable();
                    whole = state.is(Blocks.BOOKSHELF);
                    break;
                }
            }
            if (post == null || !posts.add(post)) return false;
            if (whole) {
                BlockState candle = level.getBlockState(post.above());
                if (!(candle.getBlock() instanceof CandleBlock) || !candle.getValue(BlockStateProperties.LIT)) return false;
                wholeVerses++;
            }
            if (level.getBlockState(lever).getValue(LeverBlock.POWERED) != whole) return false;
        }
        return wholeVerses == 3;
    }

    private static boolean keyed(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos.below(2)).is(KEY);
    }

    /**
     * For a puzzle bowl (one with an answer block two below it): whether {@code stacks} hold its answer.
     * Empty for any other bowl.
     */
    public static java.util.Optional<Boolean> answers(ServerLevel level, BlockPos bowlPos, List<ItemStack> stacks) {
        Predicate<ItemStack> answer = ANSWERS.get(level.getBlockState(bowlPos.below(2)).getBlock());
        if (answer == null) return java.util.Optional.empty();
        return java.util.Optional.of(stacks.stream().anyMatch(answer));
    }

    private static boolean answered(ServerLevel level, BlockPos bowlPos) {
        Predicate<ItemStack> answer = ANSWERS.get(level.getBlockState(bowlPos.below(2)).getBlock());
        if (answer == null) return true; // an unkeyed bowl takes part in nothing
        return level.getBlockEntity(bowlPos) instanceof OfferingBowlBlockEntity bowl
                && bowl.stacks().stream().anyMatch(answer);
    }

    /** Keep rods working in temples generated before the dedicated optics were added. */
    private static boolean isMirror(BlockState state) {
        return state.is(AgarthaBlocks.SUN_TEMPLE_MIRROR.get()) || state.getBlock() instanceof LightningRodBlock;
    }

    private static boolean isLens(BlockState state) {
        return state.is(AgarthaBlocks.DAWN_LENS.get()) || state.getBlock() instanceof EndRodBlock
                && state.getValue(BlockStateProperties.FACING).getAxis().isHorizontal();
    }

    private static EnumProperty<Direction> facingProperty(BlockState state) {
        return state.getBlock() instanceof SunOpticBlock ? SunOpticBlock.FACING : BlockStateProperties.FACING;
    }

    /** Trace through loaded blocks only, optionally drawing the clear portions of the path. */
    /** Draws one piece of beam: a whole block when {@code half} is 0; at a mirror, the incoming half
     *  ({@code half} -1, behind the centre) or the outgoing half ({@code half} +1, past it). */
    @FunctionalInterface
    interface BeamDraw {
        void draw(BlockPos pos, Direction direction, int half);
    }

    private static BlockPos beam(ServerLevel level, BlockPos rod, BeamDraw draw) {
        BlockState source = level.getBlockState(rod);
        Direction direction = source.getValue(facingProperty(source));
        // Light may meet a mirror again (thrown back, or round a loop); stop once it repeats a path.
        Set<Long> mirrors = new HashSet<>();
        BlockPos pos = rod;
        for (int step = 0; step < BEAM_STEPS; step++) {
            pos = pos.relative(direction);
            if (!level.isLoaded(pos)) return null;
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof SealBlock) return state.getValue(SealBlock.PUZZLE) == SealBlock.Puzzle.LIGHT ? pos : null;
            if (state.is(AgarthaBlocks.SUN_TEMPLE_MIRROR.get())) {
                Direction turn = MirrorOptics.reflect(state.getValue(SunOpticBlock.FACING),
                        state.getValue(SunOpticBlock.DIAGONAL), direction);
                if (turn == null || !mirrors.add(pos.asLong() * 4 + direction.get2DDataValue())) return null;
                if (draw != null) {
                    draw.draw(pos, direction, -1);
                    draw.draw(pos, turn, 1);
                }
                direction = turn;
            } else if (isMirror(state)) {
                // Lightning rods in courts generated before the Sun Temple Mirror send light along their facing.
                Direction turn = state.getValue(facingProperty(state));
                if (!turn.getAxis().isHorizontal() || !mirrors.add(pos.asLong() * 4 + direction.get2DDataValue())) return null;
                if (draw != null) draw.draw(pos, direction, 0);
                direction = turn;
            } else if (!state.isAir() && !state.is(BlockTags.IMPERMEABLE) && !state.getCollisionShape(level, pos).isEmpty()) {
                return null;
            } else if (draw != null) {
                draw.draw(pos, direction, 0);
            }
        }
        return null;
    }

    /** Crumble seals: the door is open. */
    public static void open(ServerLevel level, List<BlockPos> seals, BlockPos source) {
        if (seals.isEmpty()) return;
        for (BlockPos seal : seals) {
            level.levelEvent(2001, seal, Block.getId(level.getBlockState(seal)));
            level.setBlock(seal, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            level.sendParticles(ParticleTypes.WAX_OFF, seal.getX() + 0.5, seal.getY() + 0.5, seal.getZ() + 0.5,
                    4, 0.3, 0.3, 0.3, 0.05);
        }
        level.playSound(null, seals.getFirst(), AgarthaSounds.cue("block.puzzle.light"), SoundSource.BLOCKS, 1.2F, 1F);
        level.playSound(null, source, AgarthaSounds.cue("block.puzzle.door"), SoundSource.BLOCKS, 1F, 1F);
        for (ServerPlayer player : level.players()) {
            if (player.blockPosition().closerThan(seals.getFirst(), 40)) {
                player.displayClientMessage(Component.translatable("message.agartha.seal.opened"), true);
            }
        }
    }

    /** Seals of one kind around a point: for code that opens doors itself (trials). */
    public static List<BlockPos> sealsNear(ServerLevel level, BlockPos center, int reach, SealBlock.Puzzle puzzle) {
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-reach, -reach, -reach), center.offset(reach, reach, reach))) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof SealBlock && state.getValue(SealBlock.PUZZLE) == puzzle) out.add(pos.immutable());
        }
        return out;
    }
}
