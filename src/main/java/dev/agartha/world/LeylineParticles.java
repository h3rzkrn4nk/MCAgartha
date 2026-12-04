package dev.agartha.world;

import dev.agartha.Agartha;
import dev.agartha.network.LeylineStatePayload;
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
 * their own: a sparse scatter along lines and a thick drift at nodes, and node wells send a rising column.
 */
public final class LeylineParticles {
    private static final ResourceKey<Level> AGARTHA_LEVEL =
            ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "agartha"));
    private static final int RANGE = 28;

    private LeylineParticles() {}

    /** Last leyline strength sent to each player (see {@link LeylineStatePayload}). */
    private static final java.util.Map<ServerPlayer, Float> SENT = new java.util.WeakHashMap<>();

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 2 != 0) return;
        boolean inAgartha = player.level() instanceof ServerLevel l && l.dimension().equals(AGARTHA_LEVEL);
        if (player.tickCount % 10 == 0) sendState(player, inAgartha);
        if (!inAgartha) return;
        ServerLevel level = (ServerLevel) player.level();
        Leylines lines = Leylines.forSeed(level.getSeed());
        RandomSource random = player.getRandom();
        // Along the lines: a sparse scatter, a few sparks every few seconds.
        if (player.tickCount % 8 == 0) {
            for (int i = 0; i < 6; i++) {
                double x = player.getX() + (random.nextDouble() * 2 - 1) * RANGE;
                double z = player.getZ() + (random.nextDouble() * 2 - 1) * RANGE;
                double s = lines.strength(x, z);
                if (s <= 0 || random.nextDouble() > s * 0.6 || lines.nodeNear(x, z, Leylines.NODE_RADIUS) != null) continue;
                spark(level, player, random, x, z, s);
            }
        }
        // Nodes stay thick with sparks: their pool and a rising column over the well.
        Leylines.Node node = lines.nodeNear(player.getX(), player.getZ(), 48);
        if (node != null) {
            for (int i = 0; i < 12; i++) {
                double a = random.nextDouble() * Math.PI * 2, r = Math.sqrt(random.nextDouble()) * Leylines.NODE_RADIUS;
                double x = node.x() + Math.cos(a) * r, z = node.z() + Math.sin(a) * r;
                double s = lines.strength(x, z);
                if (random.nextDouble() > 0.4 + s) continue;
                spark(level, player, random, x, z, s);
            }
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING,
                    BlockPos.containing(node.x(), player.getY(), node.z()));
            level.sendParticles(player, AgarthaParticles.LEYLINE_SPARK.get(), false, false,
                    node.x() + 0.5, top.getY() + random.nextDouble() * 2, node.z() + 0.5,
                    6, 0.6, 0.4, 0.6, 0.05);
        }
    }

    /** Tells the player's client how strong the leyline under them is, when it changes. */
    private static void sendState(ServerPlayer player, boolean inAgartha) {
        float s = inAgartha ? (float) Leylines.forSeed(((ServerLevel) player.level()).getSeed())
                .strength(player.getX(), player.getZ()) : 0.0F;
        Float last = SENT.get(player);
        if (last != null && Math.abs(last - s) < 0.02F && (s > 0.0F || last == 0.0F)) return;
        if (last == null && s == 0.0F && !inAgartha) return;
        SENT.put(player, s);
        if (net.neoforged.neoforge.network.registration.NetworkRegistry.hasChannel(player.connection, LeylineStatePayload.TYPE.id()))
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new LeylineStatePayload(s));
    }

    private static void spark(ServerLevel level, ServerPlayer player, RandomSource random, double x, double z, double s) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z));
        if (Math.abs(y - player.getY()) > 24) return;
        level.sendParticles(player, AgarthaParticles.LEYLINE_SPARK.get(), false, false,
                x, y + 0.2 + random.nextDouble() * 1.5, z, 0, 0.0, 0.03 + 0.04 * s, 0.0, 1.0);
    }
}
