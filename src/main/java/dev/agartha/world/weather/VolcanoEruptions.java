package dev.agartha.world.weather;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.agartha.Agartha;
import dev.agartha.network.VolcanoFogPayload;
import dev.agartha.registry.AgarthaParticles;
import dev.agartha.registry.AgarthaWilds;
import dev.agartha.world.VolcanoCalderaFeature;
import dev.agartha.world.VolcanoConeDensity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/**
 * Agartha's volcanoes wake now and then. A cone first rumbles for a minute, then spits one to five times: each blast
 * throws lava, burning rocks and {@link VolcanicBombBlock bombs} onto its flanks. While it rumbles, ash gathers
 * around its tip ({@code VolcanoFog} on the client); the eruption blows it away. Each cone keeps its own hours,
 * worked out from its place and the game time; nothing happens where nobody is near.
 */
public final class VolcanoEruptions {
    /** Each cone has one chance to erupt every {@code PERIOD} ticks. */
    static final int PERIOD = 36_000, RUMBLE = 1200;
    static final double CHANCE = 0.5;
    /** How far past its foot a volcano is heard and awake, in blocks. */
    private static final int NEAR = 140;
    private static final int INTERVAL = 10;
    /** Ticks from one blast to the next, and the most there are in an eruption. */
    static final int BLAST = 120, MOST_BLASTS = 5;
    /** Rocks thrown in each of a blast's first steps, and how many of these steps throw a bomb as well. */
    private static final int[] ROCKS = {20, 10, 6, 4};
    private static final int BOMBS = 3;
    /** How far away an eruption is seen, in blocks. */
    private static final double SEEN = 256;
    /** What it throws besides bombs. */
    private static final Block[] RUBBLE = {Blocks.MAGMA_BLOCK, Blocks.MAGMA_BLOCK, Blocks.BASALT, Blocks.BLACKSTONE};
    /** Ticks the ash takes to gather around the tip, and to blow away once the volcano erupts. */
    static final int FOG_GATHERS = 800, FOG_CLEARS = 200;
    /** How far from the tip the ash hangs, as a share of the cone's radius. */
    private static final double FOG_REACH = 0.4;
    private static final double GRAVITY = 0.04, DRAG = 0.98;

    /** Cones woken by the command, by centre, and when. */
    private static final Map<Long, Long> WOKEN = new HashMap<>();

    /** Rocks in the air. */
    private static final List<FallingBlockEntity> FLYING = new ArrayList<>();

    enum Stage { QUIET, RUMBLING, ERUPTING }

    private VolcanoEruptions() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(VolcanoEruptions::onLevelTick);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> {
            WOKEN.clear();
            FLYING.clear();
        });
    }

    private static long key(VolcanoConeDensity.Cone cone) {
        return BlockPos.asLong((int) Math.floor(cone.x()), 0, (int) Math.floor(cone.z()));
    }

    /** Ticks since {@code key}'s turn to rumble began, or -1 while it sleeps this period through. */
    static long into(long key, long gameTime) {
        long hash = key * 0x9E3779B97F4A7C15L;
        long time = gameTime + ((hash >>> 40) & 0xFFFF), turn = Math.floorDiv(time, PERIOD);
        long roll = (hash ^ turn * 0xD1B54A32D192ED03L) * 0x94D049BB133111EBL;
        if (((roll >>> 44) & 0xFFFF) / 65536.0 >= CHANCE) return -1;
        return Math.floorMod(time, (long) PERIOD);
    }

    static Stage stage(long key, long gameTime) {
        long into = into(key, gameTime);
        return stage(into, blasts(key, gameTime - into));
    }

    /** How thick the ash around the tip is, 0 to 1: it gathers as the volcano rumbles and is gone soon after it erupts. */
    static float fog(long into) {
        if (into < 0) return 0;
        return into < RUMBLE ? Math.min(1F, into / (float) FOG_GATHERS) : Math.max(0F, 1 - (into - RUMBLE) / (float) FOG_CLEARS);
    }

    static Stage stage(long into, int blasts) {
        return into < 0 ? Stage.QUIET : into < RUMBLE ? Stage.RUMBLING : into < RUMBLE + (long) blasts * BLAST ? Stage.ERUPTING : Stage.QUIET;
    }

    private static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.dimension().equals(Agartha.AGARTHA_LEVEL)) return;
        if (!FLYING.isEmpty()) land(level);
        long now = level.getGameTime();
        if (now % INTERVAL != 0 || level.players().isEmpty()) return;
        VolcanoConeDensity cones = VolcanoCalderaFeature.cones(level);
        if (cones == null) return;
        Set<Long> done = new HashSet<>();
        for (ServerPlayer player : level.players()) {
            for (VolcanoConeDensity.Cone cone : cones.conesAround(player.getX(), player.getZ(), 1)) {
                if (Math.hypot(cone.x() - player.getX(), cone.z() - player.getZ()) > cone.radius() + NEAR || !done.add(key(cone))) continue;
                Long woken = WOKEN.get(key(cone));
                long into = woken != null && now - woken < RUMBLE + MOST_BLASTS * BLAST ? now - woken : into(key(cone), now);
                int blasts = blasts(key(cone), now - into);
                Stage stage = stage(into, blasts);
                if (stage != Stage.QUIET) act(level, cone, stage, into, blasts, now);
            }
        }
    }

    /** How often a volcano that began to rumble at {@code began} will spit rocks and fire: 1 to {@link #MOST_BLASTS} times. */
    static int blasts(long key, long began) {
        long roll = (key ^ began * 0x9E3779B97F4A7C15L) * 0xBF58476D1CE4E5B9L;
        return 1 + (int) Math.floorMod((roll ^ roll >>> 31) >>> 20, (long) MOST_BLASTS);
    }

    /** How hard it erupts, 0 to 1: full force with each blast, then next to nothing until the following one. */
    static float fury(long into, int blasts) {
        long since = into - RUMBLE, left = (long) blasts * BLAST - since;
        if (into < RUMBLE || left <= 0) return 0;
        float blast = Math.clamp(1 - (since % BLAST - 45) / 40F, 0F, 1F);
        return 0.8F * blast + 0.2F * Math.min(1F, left / 30F);
    }

    private static void act(ServerLevel level, VolcanoConeDensity.Cone cone, Stage stage, long into, int blasts, long now) {
        BlockPos column = BlockPos.containing(cone.x(), 0, cone.z());
        if (!level.isPositionEntityTicking(column)) return;
        BlockPos crater = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column);
        RandomSource random = level.getRandom();
        // Minecraft's own sounds, pitched down, while Agartha's rumble and eruption are switched off (docs/planning/SOUNDS.md).
        // This volume carries past the volcano's foot.
        float reach = (float) (cone.radius() + NEAR) / 16F;
        boolean erupting = stage == Stage.ERUPTING;
        VolcanoFogPayload state = new VolcanoFogPayload(crater, (float) (cone.radius() * FOG_REACH), fog(into), fury(into, blasts), (float) cone.craterRadius());
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(Vec3.atCenterOf(crater)) > SEEN * SEEN) continue;
            if (NetworkRegistry.hasChannel(player.connection, VolcanoFogPayload.TYPE.id())) PacketDistributor.sendToPlayer(player, state);
        }
        if (!erupting) {
            if (now % 80 == 0) {
                level.playSound(null, crater, random.nextInt(3) == 0 ? SoundEvents.GENERIC_EXPLODE.value() : SoundEvents.LIGHTNING_BOLT_THUNDER,
                        SoundSource.WEATHER, reach * 0.8F, 0.5F + random.nextFloat() * 0.15F);
            }
            return;
        }
        // One step every INTERVAL ticks, whatever tick its hour began on.
        int step = (int) (into - RUMBLE) % BLAST / INTERVAL;
        if (step % 4 == 0) level.playSound(null, crater, SoundEvents.LAVA_EXTINGUISH, SoundSource.WEATHER, reach * 0.6F, 0.5F + random.nextFloat() * 0.15F);
        if (step >= ROCKS.length) return;
        if (step < 2) {
            level.playSound(null, crater, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.WEATHER, reach, 0.5F + step * 0.12F);
            lightning(level, cone, crater, random);
        }
        level.playSound(null, crater, SoundEvents.FIRECHARGE_USE, SoundSource.WEATHER, reach, 0.5F + random.nextFloat() * 0.2F);
        for (int i = 0; i < ROCKS[step]; i++) launch(level, cone, crater, false, random);
        if (step < BOMBS) launch(level, cone, crater, true, random);
    }

    /** Lightning in the column of ash. It sets nothing alight. */
    private static void lightning(ServerLevel level, VolcanoConeDensity.Cone cone, BlockPos crater, RandomSource random) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level, EntitySpawnReason.EVENT);
        if (bolt == null) return;
        double wide = cone.craterRadius();
        bolt.setVisualOnly(true);
        bolt.snapTo(crater.getX() + 0.5 + (random.nextDouble() - 0.5) * wide, crater.getY() + 3, crater.getZ() + 0.5 + (random.nextDouble() - 0.5) * wide, 0, 0);
        level.addFreshEntity(bolt);
    }

    /**
     * Throws one rock out of the crater and over its rim, to come down somewhere on the flank or just past the foot:
     * a {@code bomb} that stays, or one of the many that shatter.
     */
    private static void launch(ServerLevel level, VolcanoConeDensity.Cone cone, BlockPos crater, boolean bomb, RandomSource random) {
        double wide = cone.craterRadius() * 0.5;
        BlockPos from = crater.offset((int) ((random.nextDouble() - 0.5) * wide), 2, (int) ((random.nextDouble() - 0.5) * wide));
        if (!level.getBlockState(from).isAir()) return;
        double angle = random.nextDouble() * Math.PI * 2, share = (bomb ? 0.35 : 0.2) + (bomb ? 0.7 : 0.95) * random.nextDouble();
        double far = cone.craterRadius() + share * (cone.radius() - cone.craterRadius());
        BlockPos column = BlockPos.containing(cone.x() + Math.cos(angle) * far, 0, cone.z() + Math.sin(angle) * far);
        if (!level.isPositionEntityTicking(column)) return;
        // The rim stands higher than the lava inside it.
        double rim = 0, away = cone.craterRadius() * 1.6;
        for (double d = cone.craterRadius() * 0.6; d <= away; d++) {
            rim = Math.max(rim, level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(cone.x() + Math.cos(angle) * d), (int) Math.floor(cone.z() + Math.sin(angle) * d)) - from.getY());
        }
        double drop = from.getY() - level.getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ());
        double up = clearing(1.2 + 1.1 * random.nextDouble(), far, drop, away, rim + 2), speed = far / glide(up, drop);
        FallingBlockEntity rock = FallingBlockEntity.fall(level, from, bomb ? AgarthaWilds.VOLCANIC_BOMB.get().defaultBlockState()
                : RUBBLE[random.nextInt(RUBBLE.length)].defaultBlockState());
        rock.setDeltaMovement(Math.cos(angle) * speed, up, Math.sin(angle) * speed);
        rock.dropItem = false;
        if (!bomb) rock.disableDrop();
        rock.setHurtsEntities(bomb ? 1.5F : 0.6F, bomb ? 16 : 6);
        rock.setRemainingFireTicks(600);
        // Falling blocks never pass this on by themselves; the client draws the trail and the rock itself by it.
        rock.setSharedFlagOnFire(true);
        rock.hurtMarked = true;
        FLYING.add(rock);
    }

    /** {@code up}, or as much more as it takes to be {@code rim} blocks high by the time it is {@code away} blocks out. */
    static double clearing(double up, double far, double drop, double away, double rim) {
        for (int tries = 0; tries < 20; tries++, up += 0.1) {
            double pace = far / glide(up, drop), rise = up, y = 0, along = 0;
            while (along < away && y > -drop) {
                rise -= GRAVITY;
                y += rise;
                along += pace;
                rise *= DRAG;
                pace *= DRAG;
                if (pace < 1.0E-3) break;
            }
            if (y >= rim) return up;
        }
        return up;
    }

    /** Rocks that have come down: a burst of sparks, and a bomb stays where it fell. */
    private static void land(ServerLevel level) {
        FLYING.removeIf(rock -> {
            if (rock.level() != level) return false;
            if (!rock.isRemoved()) return false;
            if (rock.getRemovalReason() != Entity.RemovalReason.DISCARDED) return true;
            BlockState state = rock.getBlockState();
            boolean bomb = state.is(AgarthaWilds.VOLCANIC_BOMB.get());
            if (bomb) settle(level, rock.blockPosition(), state);
            for (ServerPlayer player : level.players()) {
                if (player.distanceToSqr(rock) > SEEN * SEEN) continue;
                level.sendParticles(player, AgarthaParticles.LAVA_SPRAY.get(), true, true, rock.getX(), rock.getY() + 0.5, rock.getZ(), 7, 0.4, 0.2, 0.4, 0);
                level.sendParticles(player, AgarthaParticles.BOMB_TRAIL.get(), true, true, rock.getX(), rock.getY() + 0.5, rock.getZ(), 5, 0.7, 0.4, 0.7, 0);
                level.sendParticles(player, new BlockParticleOption(ParticleTypes.BLOCK, state), true, true, rock.getX(), rock.getY() + 0.5, rock.getZ(), 24, 0.5, 0.4, 0.5, 0.2);
            }
            level.playSound(null, rock.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.WEATHER, 1.2F, 0.9F + level.getRandom().nextFloat() * 0.4F);
            return true;
        });
    }

    /** On a steep flank a falling block often breaks at the edge it hits: the bomb rolls down to the next step instead. */
    private static void settle(ServerLevel level, BlockPos hit, BlockState bomb) {
        for (BlockPos near : BlockPos.betweenClosed(hit.offset(-1, -1, -1), hit.offset(1, 1, 1))) if (level.getBlockState(near).is(bomb.getBlock())) return;
        BlockPos.MutableBlockPos at = hit.above().mutable();
        for (int down = 0; down < 16; down++, at.move(0, -1, 0)) {
            BlockState here = level.getBlockState(at);
            if (!here.getFluidState().isEmpty()) return;
            if (here.canBeReplaced() && level.getBlockState(at.below()).blocksMotion()) {
                level.setBlockAndUpdate(at, bomb);
                return;
            }
        }
    }

    /** How far something thrown up at {@code up} travels sideways per block/tick of starting speed, until it has fallen {@code drop}. */
    static double glide(double up, double drop) {
        double y = 0, along = 0, pace = 1;
        for (int tick = 0; tick < 400; tick++) {
            up -= GRAVITY;
            y += up;
            along += pace;
            up *= DRAG;
            pace *= DRAG;
            if (up < 0 && y <= -drop) break;
        }
        return along;
    }

    /** {@code /agartha eruption}: wakes the nearest volcano. */
    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("eruption").executes(context -> {
            ServerLevel level = context.getSource().getLevel();
            var here = context.getSource().getPosition();
            VolcanoConeDensity cones = level.dimension().equals(Agartha.AGARTHA_LEVEL) ? VolcanoCalderaFeature.cones(level) : null;
            var nearest = cones == null ? null : cones.conesAround(here.x, here.z, 2).stream()
                    .min(java.util.Comparator.comparingDouble(c -> Math.hypot(c.x() - here.x, c.z() - here.z))).orElse(null);
            if (nearest == null) {
                context.getSource().sendFailure(Component.translatable("command.agartha.eruption.none"));
                return 0;
            }
            WOKEN.put(key(nearest), level.getGameTime());
            context.getSource().sendSuccess(() -> Component.translatable("command.agartha.eruption.woken",
                    (int) nearest.x(), (int) nearest.z()), true);
            return 1;
        });
    }
}
