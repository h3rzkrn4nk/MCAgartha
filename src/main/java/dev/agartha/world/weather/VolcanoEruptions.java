package dev.agartha.world.weather;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.agartha.Agartha;
import dev.agartha.registry.AgarthaParticles;
import dev.agartha.registry.AgarthaWilds;
import dev.agartha.world.VolcanoCalderaFeature;
import dev.agartha.world.VolcanoConeDensity;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Agartha's volcanoes wake now and then. A cone first rumbles for a minute, then for half a minute
 * throws lava and {@link VolcanicBombBlock bombs} onto its flanks. Each cone keeps its own hours,
 * worked out from its place and the game time; nothing happens where nobody is near.
 */
public final class VolcanoEruptions {
    /** Each cone has one chance to erupt every {@code PERIOD} ticks. */
    static final int PERIOD = 36_000, RUMBLE = 1200, ERUPT = 600;
    static final double CHANCE = 0.5;
    /** How far past its foot a volcano is heard and awake, in blocks. */
    private static final int NEAR = 140;
    private static final int INTERVAL = 10, BOMB_EVERY = 50;
    private static final double GRAVITY = 0.04, DRAG = 0.98;

    /** Cones woken by the command, by centre, and when. */
    private static final Map<Long, Long> WOKEN = new HashMap<>();

    enum Stage { QUIET, RUMBLING, ERUPTING }

    private VolcanoEruptions() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(VolcanoEruptions::onLevelTick);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> WOKEN.clear());
    }

    private static long key(VolcanoConeDensity.Cone cone) {
        return BlockPos.asLong((int) Math.floor(cone.x()), 0, (int) Math.floor(cone.z()));
    }

    static Stage stage(long key, long gameTime) {
        long hash = key * 0x9E3779B97F4A7C15L;
        long time = gameTime + ((hash >>> 40) & 0xFFFF), turn = Math.floorDiv(time, PERIOD);
        long roll = (hash ^ turn * 0xD1B54A32D192ED03L) * 0x94D049BB133111EBL;
        if (((roll >>> 44) & 0xFFFF) / 65536.0 >= CHANCE) return Stage.QUIET;
        return stage(Math.floorMod(time, (long) PERIOD));
    }

    private static Stage stage(long into) {
        return into < 0 ? Stage.QUIET : into < RUMBLE ? Stage.RUMBLING : into < RUMBLE + ERUPT ? Stage.ERUPTING : Stage.QUIET;
    }

    private static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.dimension().equals(Agartha.AGARTHA_LEVEL)) return;
        long now = level.getGameTime();
        if (now % INTERVAL != 0 || level.players().isEmpty()) return;
        VolcanoConeDensity cones = VolcanoCalderaFeature.cones(level);
        if (cones == null) return;
        Set<Long> done = new HashSet<>();
        for (ServerPlayer player : level.players()) {
            for (VolcanoConeDensity.Cone cone : cones.conesAround(player.getX(), player.getZ(), 1)) {
                if (Math.hypot(cone.x() - player.getX(), cone.z() - player.getZ()) > cone.radius() + NEAR || !done.add(key(cone))) continue;
                Long woken = WOKEN.get(key(cone));
                Stage stage = woken != null && now - woken < RUMBLE + ERUPT ? stage(now - woken) : stage(key(cone), now);
                if (stage != Stage.QUIET) act(level, cone, stage, now);
            }
        }
    }

    private static void act(ServerLevel level, VolcanoConeDensity.Cone cone, Stage stage, long now) {
        BlockPos column = BlockPos.containing(cone.x(), 0, cone.z());
        if (!level.isPositionEntityTicking(column)) return;
        BlockPos crater = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column);
        RandomSource random = level.getRandom();
        double x = crater.getX() + 0.5, y = crater.getY(), z = crater.getZ() + 0.5, wide = cone.craterRadius() * 0.5;
        float reach = (float) (cone.radius() + NEAR) / 16F;
        boolean erupting = stage == Stage.ERUPTING;
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(x, y, z) > 256 * 256) continue;
            level.sendParticles(player, AgarthaParticles.ASH_PLUME.get(), true, true, x, y + 1, z, erupting ? 12 : 3, wide, 0.5, wide, 0);
            if (erupting) level.sendParticles(player, AgarthaParticles.LAVA_SPRAY.get(), true, true, x, y + 1, z, 24, wide * 0.5, 0.5, wide * 0.5, 0);
        }
        if (now % 80 == 0) {
            level.playSound(null, crater, (erupting ? AgarthaWilds.VOLCANO_ERUPTS : AgarthaWilds.VOLCANO_RUMBLES).get(),
                    SoundSource.WEATHER, reach, 0.9F + random.nextFloat() * 0.2F);
        }
        if (erupting && now % BOMB_EVERY == 0) launch(level, cone, crater, random);
    }

    /** Throws one bomb out of the crater, to come down somewhere on the flank or just past the foot. */
    private static void launch(ServerLevel level, VolcanoConeDensity.Cone cone, BlockPos crater, RandomSource random) {
        BlockPos from = crater.above(2);
        if (!level.getBlockState(from).isAir()) return;
        double angle = random.nextDouble() * Math.PI * 2, share = 0.35 + 0.7 * random.nextDouble();
        double far = cone.craterRadius() + share * (cone.radius() - cone.craterRadius()), up = 0.9 + 0.5 * random.nextDouble();
        double tx = cone.x() + Math.cos(angle) * far, tz = cone.z() + Math.sin(angle) * far;
        BlockPos column = BlockPos.containing(tx, 0, tz);
        if (!level.isPositionEntityTicking(column)) return;
        double drop = from.getY() - level.getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ());
        double speed = far / glide(up, drop);
        FallingBlockEntity bomb = FallingBlockEntity.fall(level, from, AgarthaWilds.VOLCANIC_BOMB.get().defaultBlockState());
        bomb.setDeltaMovement(Math.cos(angle) * speed, up, Math.sin(angle) * speed);
        bomb.dropItem = false;
        bomb.setHurtsEntities(1.5F, 16);
        bomb.setRemainingFireTicks(400);
        bomb.hurtMarked = true;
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
