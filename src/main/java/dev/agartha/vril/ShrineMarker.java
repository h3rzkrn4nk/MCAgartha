package dev.agartha.vril;

import dev.agartha.registry.AgarthaMagic;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The Wayshrine Elder Ilsa points a new player to stays marked until they kindle a shrine: up
 * close the shrine glows with an outline through the ground (as Sense outlines things), and from
 * farther off a column of light rises over it. Ilsa's {@code point_to} actions set the mark. The
 * mark is synced, and the client also draws a glow and a column over it through the terrain from
 * any distance ({@code dev.agartha.client.vril.ShrineMarkRenderer}).
 */
public final class ShrineMarker {
    /** Within this many blocks the shrine itself glows; beyond, up to {@link #BEAM_RANGE}, a beam shows. */
    static final int OUTLINE_RANGE = 128, BEAM_RANGE = 512;
    private static final int INTERVAL = 40, SEARCH_INTERVAL = 100;
    /** How far from the pointed spot the shrine block is looked for (a site's shrine is off its start). */
    private static final int SEARCH_RADIUS = 24, SEARCH_DEPTH = 16;

    private ShrineMarker() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(ShrineMarker::onPlayerTick);
    }

    /** Marks the shrine Ilsa pointed {@code player} to at {@code pos}, while they have kindled none. */
    public static void mark(ServerPlayer player, BlockPos pos) {
        VrilData data = Spells.data(player);
        if (data.kindledShrineCount() > 0 || !player.serverLevel().dimension().equals(VrilField.AGARTHA)) return;
        if (data.shrineMark() != pos.asLong()) data.setShrineMark(pos.asLong(), false);
        Spells.sync(player);
        player.sendSystemMessage(net.minecraft.network.chat.Component.translatable("message.agartha.shrine_mark.set"));
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % INTERVAL != 0) return;
        VrilData data = Spells.data(p);
        if (data.shrineMark() == VrilData.NO_SHRINE_MARK) return;
        if (data.kindledShrineCount() > 0) {
            data.setShrineMark(VrilData.NO_SHRINE_MARK, false);
            Spells.sync(p);
            return;
        }
        ServerLevel level = p.serverLevel();
        if (!level.dimension().equals(VrilField.AGARTHA)) return;
        BlockPos pos = BlockPos.of(data.shrineMark());
        double dx = pos.getX() + 0.5 - p.getX(), dz = pos.getZ() + 0.5 - p.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance > BEAM_RANGE) return;
        boolean loaded = level.isLoaded(pos);
        if (data.shrineMarkFound() && loaded && !level.getBlockState(pos).is(AgarthaMagic.WAYSHRINE.get())) {
            data.setShrineMark(pos.asLong(), false); // moved or broken: look again
            Spells.sync(p);
        }
        if (!data.shrineMarkFound() && loaded && distance <= OUTLINE_RANGE && p.tickCount % SEARCH_INTERVAL < INTERVAL) {
            BlockPos shrine = find(level, pos);
            if (shrine != null) {
                data.setShrineMark(shrine.asLong(), true);
                pos = shrine;
                Spells.sync(p);
            }
        }
        if (data.shrineMarkFound() && loaded && distance <= OUTLINE_RANGE) {
            Highlights.show(level, List.of(pos), INTERVAL + 5);
        }
        if (distance > 24) {
            double y = data.shrineMarkFound() ? pos.getY() + 1
                    : loaded ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) : p.getY();
            for (int i = 0; i < 12; i++) {
                level.sendParticles(p, ParticleTypes.END_ROD, true, pos.getX() + 0.5, y + i * 0.8, pos.getZ() + 0.5,
                        1, 0, 0, 0, 0);
            }
        }
    }

    /** The Wayshrine block nearest {@code around} near the surface, or null. */
    static BlockPos find(ServerLevel level, BlockPos around) {
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = -SEARCH_RADIUS; x <= SEARCH_RADIUS; x++) {
            for (int z = -SEARCH_RADIUS; z <= SEARCH_RADIUS; z++) {
                int wx = around.getX() + x, wz = around.getZ() + z;
                if (!level.isLoaded(m.set(wx, 0, wz))) continue;
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, wx, wz);
                for (int y = top + 1; y >= top - SEARCH_DEPTH; y--) {
                    if (!level.getBlockState(m.set(wx, y, wz)).is(AgarthaMagic.WAYSHRINE.get())) continue;
                    double d = x * x + z * z;
                    if (d < bestD) {
                        bestD = d;
                        best = m.immutable();
                    }
                }
            }
        }
        return best;
    }
}
