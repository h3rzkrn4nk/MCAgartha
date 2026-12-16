package dev.agartha.world.puzzle;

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
import net.minecraft.sounds.SoundEvents;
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
 * The Sun Temple's dome trial. A player who steps into the Sunwarden chamber wakes it: three waves
 * of the temple's dead rise from the ring and the entrance seals behind the player. When the last
 * falls, the entrance reopens and the stair to the sun balcony rises. The stair records victory.
 * The trial resets if no one stays in the chamber for a minute.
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
    private static final int TICK_EVERY = 10, IDLE_LIMIT = 120 /* checks: one minute */, PAUSE = 4;
    private static final List<List<Supplier<EntityType<? extends Mob>>>> WAVES = List.of(
            List.of(() -> EntityType.HUSK, () -> EntityType.HUSK, () -> EntityType.HUSK, () -> EntityType.HUSK),
            List.of(() -> EntityType.HUSK, () -> EntityType.HUSK, () -> EntityType.SKELETON, () -> EntityType.SKELETON,
                    () -> EntityType.SPIDER),
            List.of(() -> AgarthaEntities.HOLLOWED.get(), () -> AgarthaEntities.HOLLOWED.get(),
                    () -> AgarthaEntities.HOLLOWED.get(), () -> EntityType.SKELETON, () -> EntityType.SKELETON,
                    () -> EntityType.HUSK));
    private static final Map<Site, Trial> ACTIVE = new HashMap<>();

    private record Site(ServerLevel level, ChunkPos start) {}

    private SunTempleTrial() {}

    private static ResourceKey<Structure> key(String name) {
        return ResourceKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath(Agartha.MOD_ID, name));
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(SunTempleTrial::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> {
            if (ACTIVE.isEmpty() || event.getServer().getTickCount() % TICK_EVERY != 0) return;
            ACTIVE.values().removeIf(trial -> trial.level.getServer() == event.getServer() && !trial.tick());
        });
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, event -> {
            ACTIVE.values().removeIf(trial -> {
                if (trial.level.getServer() != event.getServer()) return false;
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
            BlockPos centre = world(piece, CENTRE);
            if (!insideChamber(centre, player.blockPosition(), RADIUS - 1.5) || won(level, piece)) continue;
            if (closeEntrance(level, entrance)) {
                ACTIVE.put(site, new Trial(level, piece, centre));
                level.playSound(null, centre, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 2F, 1.2F);
            }
            return;
        }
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
        private final List<UUID> mobs = new ArrayList<>();
        private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.empty(),
                BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_6);
        private int wave, idle, pause = PAUSE, total = 1;

        Trial(ServerLevel level, PoolElementStructurePiece piece, BlockPos centre) {
            this.level = level;
            this.piece = piece;
            this.centre = centre;
        }

        /** False when the trial is over (won or abandoned). */
        boolean tick() {
            List<ServerPlayer> near = level.players().stream()
                    .filter(p -> !p.isSpectator() && p.isAlive() && insideChamber(centre, p.blockPosition(), RADIUS - 0.5)).toList();
            for (ServerPlayer player : List.copyOf(bar.getPlayers())) {
                if (!near.contains(player)) bar.removePlayer(player);
            }
            near.forEach(bar::addPlayer);
            if (near.isEmpty()) {
                if (++idle >= IDLE_LIMIT) {
                    end();
                    return false;
                }
                return true;
            }
            idle = 0;
            return advance();
        }

        private boolean advance() {
            mobs.removeIf(id -> {
                Entity entity = level.getEntity(id);
                return entity == null || !entity.isAlive();
            });
            bar.setName(Component.translatable("message.agartha.sun_trial.wave", Math.min(wave, WAVES.size()), WAVES.size()));
            bar.setProgress(wave == 0 ? 1F : mobs.size() / (float) total);
            if (!mobs.isEmpty()) return true;
            if (pause-- > 0) return true;
            if (wave == WAVES.size()) {
                win();
                return false;
            }
            spawn(WAVES.get(wave++));
            pause = PAUSE;
            return true;
        }

        private void spawn(List<Supplier<EntityType<? extends Mob>>> types) {
            total = types.size();
            for (int i = 0; i < types.size(); i++) {
                double angle = Math.PI * 2 * i / types.size() + wave;
                BlockPos at = centre.offset((int) Math.round(Math.cos(angle) * 6), 0, (int) Math.round(Math.sin(angle) * 6));
                for (int lift = 0; lift < 4 && !level.getBlockState(at).getCollisionShape(level, at).isEmpty(); lift++) at = at.above();
                Mob mob = types.get(i).get().create(level, EntitySpawnReason.EVENT);
                if (mob == null) continue;
                mob.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, (float) Math.toDegrees(angle) + 90F, 0F);
                mob.finalizeSpawn(level, level.getCurrentDifficultyAt(at), EntitySpawnReason.EVENT, null);
                mob.setPersistenceRequired();
                mob.addTag(TAG);
                level.addFreshEntity(mob);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.SOUL, at.getX() + 0.5, at.getY() + 0.5,
                        at.getZ() + 0.5, 12, 0.3, 0.6, 0.3, 0.02);
                mobs.add(mob.getUUID());
            }
            level.playSound(null, centre, SoundEvents.ZOMBIE_VILLAGER_CONVERTED, SoundSource.HOSTILE, 1.5F, 0.7F);
            bar.getPlayers().forEach(p -> p.sendOverlayMessage(
                    Component.translatable("message.agartha.sun_trial.rise", wave, WAVES.size())));
        }

        private void win() {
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
            level.playSound(null, centre, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1F, 1F);
            bar.getPlayers().forEach(p -> p.sendSystemMessage(Component.translatable("message.agartha.sun_trial.won")));
            bar.removeAllPlayers();
        }

        private void end() {
            for (UUID id : mobs) {
                Entity entity = level.getEntity(id);
                if (entity != null) entity.discard();
            }
            openEntrance(level, entrance(piece));
            bar.removeAllPlayers();
        }
    }

    public record Simulation(List<Integer> waves, boolean waitedForClearEntrance, boolean entranceClosedDuringWaves,
            boolean entranceReopenedOnReset, boolean entranceReopenedOnVictory) {}

    /** For validation: exercise an occupied entrance, an abandoned trial, then a completed run. */
    public static Simulation simulate(ServerLevel level, PoolElementStructurePiece piece) {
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

        Trial abandoned = new Trial(level, piece, centre);
        boolean closed = closeEntrance(level, entrance) && entranceSeals(level, entrance).size() == 12;
        for (int i = 0; i < IDLE_LIMIT && abandoned.tick(); i++) {
            closed &= entranceSeals(level, entrance).size() == 12;
        }
        boolean reopenedOnReset = entranceSeals(level, entrance).isEmpty() && !won(level, piece);

        Trial trial = new Trial(level, piece, centre);
        closed &= closeEntrance(level, entrance) && entranceSeals(level, entrance).size() == 12;
        List<Integer> waves = new ArrayList<>();
        for (int i = 0; i < 200 && trial.advance(); i++) {
            closed &= entranceSeals(level, entrance).size() == 12;
            if (!trial.mobs.isEmpty() && trial.wave > waves.size()) {
                waves.add(trial.mobs.size());
                for (UUID id : trial.mobs) {
                    Entity entity = level.getEntity(id);
                    if (entity != null) entity.discard();
                }
            }
        }
        return new Simulation(waves, waited, closed, reopenedOnReset, entranceSeals(level, entrance).isEmpty());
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
        trial.win();
        boolean free = level.noCollision(stand, stand.getBoundingBox()) && stand.getY() >= spot.getY() + 2;
        stand.discard();
        return free;
    }

    /** For validation: whether the temple's trial has been won (the balcony stair stands). */
    public static boolean won(Level level, PoolElementStructurePiece piece) {
        return level.getBlockState(world(piece, FIRST_STEP)).getBlock() instanceof StairBlock;
    }
}
