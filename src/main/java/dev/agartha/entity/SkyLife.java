package dev.agartha.entity;

import dev.agartha.quest.AdventureProgress;
import dev.agartha.registry.AgarthaEntities;
import dev.agartha.vril.VrilField;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** What appears in Agartha's sky and on its stone: now and then a whale, rarely, at night, a shadow fish. */
public final class SkyLife {
    private static final int PERIOD = 200;
    private static final double WHALE_SPACING = 480;
    /** Fish shadows a player must have stepped into before any whale comes to them. */
    public static final int SHADOWS_BEFORE_WHALES = 4;

    private SkyLife() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(SkyLife::onTick);
    }

    private static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % PERIOD != 0
                || !level.dimension().equals(VrilField.AGARTHA)) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator() || !level.canSeeSky(player.blockPosition())) continue;
            // About once every 50 minutes under open sky.
            if (level.getRandom().nextInt(300) == 0) whale(level, player);
            if (AdventureProgress.isNight(level.getOverworldClockTime()) && level.getRandom().nextInt(50) == 0) {
                shadows(level, player);
            }
        }
        for (var whale : level.getEntities(AgarthaEntities.SKY_WHALE.get(), SkyWhale::wild)) {
            if (level.players().stream().noneMatch(p -> p.distanceToSqr(whale) < WHALE_SPACING * WHALE_SPACING)) {
                whale.discard();
            }
        }
    }

    /** A whale some way off, unless one is already about or the player has met too few shadows. Returns it, or null. */
    public static SkyWhale whale(ServerLevel level, ServerPlayer player) {
        if (player.getData(dev.agartha.crossing.AgarthaAttachments.SHADOWS_MET) < SHADOWS_BEFORE_WHALES) return null;
        if (!level.getEntities(AgarthaEntities.SKY_WHALE.get(),
                w -> w.distanceToSqr(player) < WHALE_SPACING * WHALE_SPACING).isEmpty()) {
            return null;
        }
        double angle = level.getRandom().nextDouble() * Math.PI * 2;
        int x = player.getBlockX() + (int) (Math.cos(angle) * 128), z = player.getBlockZ() + (int) (Math.sin(angle) * 128);
        if (!level.isLoaded(new BlockPos(x, player.getBlockY(), z))) return null;
        SkyWhale whale = AgarthaEntities.SKY_WHALE.get().create(level, EntitySpawnReason.EVENT);
        double y = Math.min(level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) + SkyWhale.CRUISE_ALTITUDE,
                level.getMaxY() - 20);
        whale.snapTo(x + 0.5, y, z + 0.5, level.getRandom().nextFloat() * 360F, 0F);
        whale.setWild();
        level.addFreshEntity(whale);
        return whale;
    }

    private static void shadows(ServerLevel level, ServerPlayer player) {
        AABB around = player.getBoundingBox().inflate(96, 48, 96);
        if (!level.getEntitiesOfClass(ShadowFish.class, around).isEmpty()) return;
        double angle = level.getRandom().nextDouble() * Math.PI * 2;
        double x = player.getX() + Math.cos(angle) * 20, z = player.getZ() + Math.sin(angle) * 20;
        if (!level.isLoaded(BlockPos.containing(x, player.getY(), z))) return;
        ShadowFish fish = AgarthaEntities.SHADOW_FISH.get().create(level, EntitySpawnReason.EVENT);
        fish.snapTo(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z)), z,
                level.getRandom().nextFloat() * 360F, 0F);
        level.addFreshEntity(fish);
    }
}
