package dev.agartha.world;

import dev.agartha.Agartha;
import dev.agartha.registry.AgarthaParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Sparks drift up from leylines around each player in Agartha. The server spawns them
 * because only it knows the seed the network is hashed from; each player is sent only
 * their own, a few per second, and node wells send a rising column.
 */
public final class LeylineParticles {
    private static final ResourceKey<Level> AGARTHA_LEVEL =
            ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "agartha"));
    private static final int RANGE = 28;

    private LeylineParticles() {}

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 4 != 0) return;
        if (!(player.level() instanceof ServerLevel level) || !level.dimension().equals(AGARTHA_LEVEL)) return;
        Leylines lines = Leylines.forSeed(level.getSeed());
        RandomSource random = player.getRandom();
        for (int i = 0; i < 8; i++) {
            double x = player.getX() + (random.nextDouble() * 2 - 1) * RANGE;
            double z = player.getZ() + (random.nextDouble() * 2 - 1) * RANGE;
            double s = lines.strength(x, z);
            if (s <= 0 || random.nextDouble() > s * 0.9) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z));
            if (Math.abs(y - player.getY()) > 24) continue;
            level.sendParticles(player, AgarthaParticles.LEYLINE_SPARK.get(), false, false,
                    x, y + 0.2 + random.nextDouble() * 1.5, z, 0, 0.0, 0.03 + 0.04 * s, 0.0, 1.0);
        }
        Leylines.Node node = lines.nodeNear(player.getX(), player.getZ(), 48);
        if (node != null) {
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING,
                    BlockPos.containing(node.x(), player.getY(), node.z()));
            level.sendParticles(player, AgarthaParticles.LEYLINE_SPARK.get(), false, false,
                    node.x() + 0.5, top.getY() + random.nextDouble() * 2, node.z() + 0.5,
                    3, 0.6, 0.4, 0.6, 0.05);
        }
    }
}
