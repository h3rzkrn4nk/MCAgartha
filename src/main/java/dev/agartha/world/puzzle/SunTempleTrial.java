package dev.agartha.world.puzzle;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.Agartha;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.registry.AgarthaEntities;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The Sun Temple's dome trial: the Sunwarden ({@link dev.agartha.boss.SunwardenFight}). A player who
 * steps into the chamber wakes it and the entrance seals behind them. When it falls, the entrance
 * reopens and the stair to the sun balcony rises. The stair records victory. The fight gives up if no
 * one stays in the chamber for 30 seconds. In Peaceful the Sunwarden does not fight: it yields, and
 * the stair rises.
 *
 * <p>Positions are in the temple template's coordinates (see generate_sun_temple.py: centre line
 * x 39, walking level y 6, chamber centre z 20, radius 10, balcony stair z 17 to 11).
 */
public final class SunTempleTrial {
    private static final List<ResourceKey<Structure>> TEMPLES = List.of(key("sun_temple_canopy"), key("sun_temple_ember"));
    private static final int CX = 39, F = 6, AZ = 20, RADIUS = 10;
    private static final BlockPos CENTRE = new BlockPos(CX, F, AZ);
    /** The first step of the balcony stair: present once the trial is won. */
    private static final BlockPos FIRST_STEP = new BlockPos(CX, F, 17);
    private static final BlockPos BALCONY_DOOR = new BlockPos(CX, F + 8, 10);
    private static final BlockPos ENTRANCE_MIN = new BlockPos(CX - 1, F, 31);
    private static final BlockPos ENTRANCE_MAX = new BlockPos(CX + 1, F + 3, 31);
    private static final int ENTRANCE_HINT = 2;
    private static final String TAG = "agartha_sun_trial";
    private static final Map<Site, Trial> ACTIVE = new HashMap<>();

    private record Site(ServerLevel level, ChunkPos start) {}

    private SunTempleTrial() {}

    private static ResourceKey<Structure> key(String name) {
        return ResourceKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath(Agartha.MOD_ID, name));
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(SunTempleTrial::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> {
            if (ACTIVE.isEmpty()) return;
            ACTIVE.values().removeIf(trial -> trial.level.getServer() == event.getServer() && !trial.tick());
        });
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, event -> {
            ACTIVE.values().removeIf(trial -> {
                if (trial.level.getServer() != event.getServer()) return false;
                trial.fight.end(false);
                trial.end();
                return true;
            });
        });
    }

    static BlockPos world(PoolElementStructurePiece piece, BlockPos local) {
        return piece.getPosition().offset(StructureTemplate.transform(local, Mirror.NONE, piece.getRotation(), BlockPos.ZERO));
    }

    static List<StructureStart> templeStarts(ServerLevel level, ChunkPos chunk) {
        var registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        return level.structureManager().startsForStructure(chunk,
                structure -> registry.getResourceKey(structure).map(TEMPLES::contains).orElse(false));
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator() || player.tickCount % 20 != 0) return;
        ServerLevel level = player.level();
        for (StructureStart start : templeStarts(level, player.chunkPosition())) {
            if (!(start.getPieces().getFirst() instanceof PoolElementStructurePiece piece)) continue;
            Site site = new Site(level, start.getChunkPos());
            if (ACTIVE.containsKey(site)) continue;
            // A seal saved during a lost server session must not block the next visit.
            BoundingBox entrance = entrance(piece);
            openEntrance(level, entrance);
            dev.agartha.boss.SunwardenFight.restore(level, local -> world(piece, local));
            BlockPos centre = world(piece, CENTRE);
            if (!insideChamber(centre, player.blockPosition(), RADIUS - 1.5) || won(level, piece)) continue;
            begin(level, site, piece);
            return;
        }
    }

    /** Seals the dome and wakes the Sunwarden; in Peaceful it yields at once. False if the doorway is occupied. */
    private static boolean begin(ServerLevel level, Site site, PoolElementStructurePiece piece) {
        BlockPos centre = world(piece, CENTRE);
        if (level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) {
            Trial trial = new Trial(level, piece, centre);
            trial.win(level.players().stream().filter(p -> insideChamber(centre, p.blockPosition(), RADIUS)).toList(), true);
            return true;
        }
        if (!closeEntrance(level, entrance(piece))) return false;
        Trial trial = new Trial(level, piece, centre);
        if (!trial.fight.start()) {
            openEntrance(level, entrance(piece));
            return false;
        }
        ACTIVE.put(site, trial);
        level.playSound(null, centre, AgarthaSounds.cue("block.puzzle.horn"), SoundSource.HOSTILE, 2F, 1F);
        return true;
    }

    private static boolean insideChamber(BlockPos centre, BlockPos pos, double radius) {
        double dx = pos.getX() - centre.getX();
        double dz = pos.getZ() - centre.getZ();
        return dx * dx + dz * dz <= radius * radius && pos.getY() >= centre.getY() && pos.getY() <= centre.getY() + 12;
    }

    private static BoundingBox entrance(PoolElementStructurePiece piece) {
        return BoundingBox.fromCorners(world(piece, ENTRANCE_MIN), world(piece, ENTRANCE_MAX));
    }

    private static boolean closeEntrance(ServerLevel level, BoundingBox entrance) {
        for (BlockPos pos : BlockPos.betweenClosed(entrance.minX(), entrance.minY(), entrance.minZ(),
                entrance.maxX(), entrance.maxY(), entrance.maxZ())) {
            if (!level.isLoaded(pos)) return false;
        }
        if (!level.getEntitiesOfClass(LivingEntity.class, AABB.of(entrance),
                entity -> entity.isAlive() && !entity.isSpectator() && !entity.noPhysics).isEmpty()) return false;

        BlockState seal = AgarthaBlocks.VAEL_SEAL.get().defaultBlockState()
                .setValue(SealBlock.PUZZLE, SealBlock.Puzzle.TRIAL).setValue(SealBlock.HINT, ENTRANCE_HINT);
        for (BlockPos pos : BlockPos.betweenClosed(entrance.minX(), entrance.minY(), entrance.minZ(),
                entrance.maxX(), entrance.maxY(), entrance.maxZ())) {
            if (level.isEmptyBlock(pos)) level.setBlock(pos, seal, Block.UPDATE_ALL);
        }
        return true;
    }

    private static List<BlockPos> entranceSeals(ServerLevel level, BoundingBox entrance) {
        List<BlockPos> seals = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(entrance.minX(), entrance.minY(), entrance.minZ(),
                entrance.maxX(), entrance.maxY(), entrance.maxZ())) {
            if (!level.isLoaded(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.is(AgarthaBlocks.VAEL_SEAL.get()) && state.getValue(SealBlock.PUZZLE) == SealBlock.Puzzle.TRIAL
                    && state.getValue(SealBlock.HINT) == ENTRANCE_HINT) seals.add(pos.immutable());
        }
        return seals;
    }

    private static void openEntrance(ServerLevel level, BoundingBox entrance) {
        for (BlockPos seal : entranceSeals(level, entrance)) {
            level.levelEvent(2001, seal, Block.getId(level.getBlockState(seal)));
            level.setBlock(seal, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    private static final class Trial {
        private final ServerLevel level;
        private final PoolElementStructurePiece piece;
        private final BlockPos centre;
        final dev.agartha.boss.SunwardenFight fight;

        Trial(ServerLevel level, PoolElementStructurePiece piece, BlockPos centre) {
            this.level = level;
            this.piece = piece;
            this.centre = centre;
            this.fight = new dev.agartha.boss.SunwardenFight(level, local -> world(piece, local));
        }

        /** False when the trial is over (won or abandoned). */
        boolean tick() {
            String result = fight.tick();
            if (result.isEmpty()) return true;
            List<ServerPlayer> present = fight.victors();
            fight.end(result.equals("success"));
            if (result.equals("success")) win(present, false);
            else end();
            return false;
        }

        private void win(List<ServerPlayer> present, boolean yielded) {
            Direction north = piece.getRotation().rotate(Direction.NORTH);
            for (int k = 0; k < 7; k++) {
                for (int x = CX - 2; x <= CX + 2; x++) {
                    for (int y = F; y < F + k; y++) {
                        level.setBlock(world(piece, new BlockPos(x, y, 17 - k)), Blocks.SMOOTH_SANDSTONE.defaultBlockState(), Block.UPDATE_ALL);
                    }
                    BlockState stair = Blocks.SANDSTONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, north)
                            .setValue(StairBlock.HALF, Half.BOTTOM);
                    BlockPos step = world(piece, new BlockPos(x, F + k, 17 - k));
                    level.setBlock(step, stair, Block.UPDATE_ALL);
                    level.levelEvent(2001, step, Block.getId(stair));
                }
            }
            freeTrapped(level, piece);
            BlockPos door = world(piece, BALCONY_DOOR);
            PuzzleDoors.open(level, PuzzleDoors.sealsNear(level, door, 3, SealBlock.Puzzle.TRIAL), centre);
            openEntrance(level, entrance(piece));
            level.playSound(null, centre, AgarthaSounds.cue("entity.boss.victory"), SoundSource.PLAYERS, 1F, 1F);
            for (ServerPlayer p : present) {
                if (!yielded) dev.agartha.quest.QuestEvents.fire(p, "hier_kommt_die_sonne");
                dev.agartha.quest.QuestEvents.fire(p, "sunwarden_victory");
                dev.agartha.boss.BossRewards.grant(p, dev.agartha.boss.BossRewards.Boss.SUNWARDEN);
            }
        }

        private void end() {
            openEntrance(level, entrance(piece));
        }
    }

    // ---- Operator controls (/agartha boss sunwarden) ----

    private static java.util.Optional<StructureStart> templeAt(ServerPlayer player) {
        return templeStarts(player.level(), player.chunkPosition()).stream()
                .filter(start -> start.getPieces().getFirst() instanceof PoolElementStructurePiece).findFirst();
    }

    /** Wakes the Sunwarden at the temple the player stands in, even if it was already beaten. */
    public static String debugStart(ServerPlayer player) {
        var start = templeAt(player);
        if (start.isEmpty()) return "Stand in a Sun Temple first.";
        PoolElementStructurePiece piece = (PoolElementStructurePiece) start.get().getPieces().getFirst();
        Site site = new Site(player.level(), start.get().getChunkPos());
        Trial old = ACTIVE.remove(site);
        if (old != null) { old.fight.end(false); old.end(); }
        BlockPos centre = world(piece, CENTRE);
        if (!insideChamber(centre, player.blockPosition(), RADIUS - 1.5))
            player.teleportTo(player.level(), centre.getX() + .5, centre.getY(), centre.getZ() + 6.5, java.util.Set.of(), player.getYRot(), 0, true);
        if (player.level().getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) return "The Sunwarden only fights outside Peaceful.";
        return begin(player.level(), site, piece) ? "The Sunwarden wakes." : "Could not seal the dome: clear the doorway.";
    }

    public static String debugPhase(ServerPlayer player, String phase) {
        for (Trial trial : ACTIVE.values())
            if (trial.level == player.level() && insideChamber(trial.centre, player.blockPosition(), RADIUS)) {
                trial.fight.jump(phase, dev.agartha.boss.SunwardenFight.phaseHealth(phase));
                return "The Sunwarden jumps to " + phase + ".";
            }
        return "No Sunwarden fight here.";
    }

    public static String status(ServerPlayer player) {
        for (Trial trial : ACTIVE.values())
            if (trial.level == player.level() && insideChamber(trial.centre, player.blockPosition(), RADIUS + 2) && trial.fight.boss() != null)
                return "Sunwarden: " + trial.fight.phase() + ", " + Math.round(trial.fight.boss().getHealth()) + "/"
                        + Math.round(trial.fight.boss().getMaxHealth()) + ", " + trial.fight.participants().size() + " in the dome.";
        var start = templeAt(player);
        if (start.isEmpty()) return "No Sun Temple here.";
        return won(player.level(), (PoolElementStructurePiece) start.get().getPieces().getFirst())
                ? "The Sunwarden has been beaten here." : "The Sunwarden waits under the oculus.";
    }

    public static String debugStop(ServerPlayer player) {
        for (var entry : List.copyOf(ACTIVE.entrySet()))
            if (entry.getKey().level() == player.level() && insideChamber(entry.getValue().centre, player.blockPosition(), RADIUS + 2)) {
                ACTIVE.remove(entry.getKey());
                entry.getValue().fight.end(false);
                entry.getValue().end();
                return "Sunwarden fight stopped.";
            }
        return "No Sunwarden fight here.";
    }

    public record Simulation(boolean waitedForClearEntrance, boolean entranceClosedDuringFight, boolean bossSpawned, boolean freeToFight,
            boolean propsRemovedOnReset, boolean entranceReopenedOnReset, boolean entranceReopenedOnVictory, List<String> phases) {}

    /** For validation: an occupied entrance, an abandoned fight, then a won one (with every phase entered). */
    public static Simulation simulate(ServerLevel level, PoolElementStructurePiece piece) {
        var server = level.getServer();
        var difficulty = level.getDifficulty();
        if (difficulty == net.minecraft.world.Difficulty.PEACEFUL) server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
        try {
            BlockPos centre = world(piece, CENTRE);
            BoundingBox entrance = entrance(piece);
            BlockPos threshold = world(piece, new BlockPos(CX, F, 31));
            var stand = EntityType.ARMOR_STAND.create(level, EntitySpawnReason.COMMAND);
            boolean waited = false;
            if (stand != null) {
                stand.snapTo(threshold.getX() + 0.5, threshold.getY(), threshold.getZ() + 0.5, 0, 0);
                level.addFreshEntity(stand);
                waited = !closeEntrance(level, entrance) && entranceSeals(level, entrance).isEmpty();
                stand.discard();
            }
            Site site = new Site(level, ChunkPos.containing(centre));
            // An abandoned fight: the bar runs out with no one inside.
            boolean began = begin(level, site, piece);
            Trial abandoned = ACTIVE.remove(site);
            boolean closed = began && !entranceSeals(level, entrance).isEmpty();
            boolean free = abandoned != null && dev.agartha.world.structure.MegastructureFatigue.freeToFight(level, centre);
            boolean spawned = abandoned != null && abandoned.fight.boss() != null && abandoned.fight.boss().isAlive();
            // Abandoned in the Mirror Court, with its mirrors and pillars up.
            boolean raised = false;
            if (abandoned != null) {
                abandoned.fight.jump(dev.agartha.boss.SunwardenFight.MIRRORS, dev.agartha.boss.SunwardenFight.phaseHealth(dev.agartha.boss.SunwardenFight.MIRRORS));
                raised = !dev.agartha.boss.SunwardenFight.cleared(level, local -> world(piece, local));
                for (int i = 0; i < 2000 && abandoned.tick(); i++) {}
            }
            boolean reopenedOnReset = entranceSeals(level, entrance).isEmpty();
            boolean propsGone = raised && dev.agartha.boss.SunwardenFight.cleared(level, local -> world(piece, local));
            // A won fight: walk every phase, then the boss falls.
            List<String> phases = new java.util.ArrayList<>();
            boolean reopenedOnVictory = false;
            if (begin(level, site, piece)) {
                Trial trial = ACTIVE.remove(site);
                if (trial != null) {
                    for (String phase : dev.agartha.boss.SunwardenFight.PHASES) {
                        trial.fight.jump(phase, dev.agartha.boss.SunwardenFight.phaseHealth(phase));
                        phases.add(trial.fight.phase());
                    }
                    trial.fight.boss().setHealth(0);
                    trial.fight.boss().die(level.damageSources().generic());
                    trial.tick();
                    reopenedOnVictory = entranceSeals(level, entrance).isEmpty();
                }
            }
            return new Simulation(waited, closed, spawned, free, propsGone, reopenedOnReset, reopenedOnVictory, phases);
        } finally {
            if (difficulty == net.minecraft.world.Difficulty.PEACEFUL) server.setDifficulty(difficulty, true);
        }
    }

    /** Anyone the rising stair closed in on (a player standing where a step appeared, a mob, a
     *  dropped item) is lifted until they stand free on top of it. */
    static int freeTrapped(ServerLevel level, PoolElementStructurePiece piece) {
        BlockPos a = world(piece, new BlockPos(CX - 2, F, 17)), b = world(piece, new BlockPos(CX + 2, F + 7, 10));
        net.minecraft.world.phys.AABB area = new net.minecraft.world.phys.AABB(
                Math.min(a.getX(), b.getX()), a.getY(), Math.min(a.getZ(), b.getZ()),
                Math.max(a.getX(), b.getX()) + 1, b.getY() + 1, Math.max(a.getZ(), b.getZ()) + 1).inflate(0.5);
        int moved = 0;
        for (Entity entity : level.getEntities((Entity) null, area, e -> !e.isSpectator() && !e.noPhysics)) {
            double y = entity.getY();
            int lifts = 0;
            while (!level.noCollision(entity, entity.getBoundingBox().move(0, y - entity.getY(), 0)) && lifts < 20) {
                y += 0.5;
                lifts++;
            }
            if (lifts == 0) continue;
            entity.teleportTo(entity.getX(), y, entity.getZ());
            entity.resetFallDistance();
            moved++;
        }
        return moved;
    }

    /** For validation: place the stair as the trial's end does with an entity standing on its
     *  third step's spot, and report whether it was freed. */
    public static boolean stairFreesStandingEntity(ServerLevel level, PoolElementStructurePiece piece) {
        BlockPos spot = world(piece, new BlockPos(CX, F, 15));
        var stand = EntityType.ARMOR_STAND.create(level, EntitySpawnReason.COMMAND);
        if (stand == null) return false;
        stand.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 0F, 0F);
        level.addFreshEntity(stand);
        Trial trial = new Trial(level, piece, world(piece, CENTRE));
        trial.win(List.of(), false);
        boolean free = level.noCollision(stand, stand.getBoundingBox()) && stand.getY() >= spot.getY() + 2;
        stand.discard();
        return free;
    }

    /** For validation: whether the temple's trial has been won (the balcony stair stands). */
    public static boolean won(Level level, PoolElementStructurePiece piece) {
        return level.getBlockState(world(piece, FIRST_STEP)).getBlock() instanceof StairBlock;
    }
}
