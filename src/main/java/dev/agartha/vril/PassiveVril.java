package dev.agartha.vril;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Passive Vril. Every Hollow (primary or not) also draws it from each kill ({@link #onKill}).
 * From the primary Path, on every difficulty: the Hollowed draw it from darkness, the
 * Keeper from bright light, the Wayfarer from travel on foot, and the Seeker from ground they have
 * never stood on (a little for each new chunk, more for a new biome or structure).
 */
public final class PassiveVril {
    /** Where each Wayfarer stood at the last interval. */
    private static final Map<UUID, Vec3> LAST_POS = new HashMap<>();

    private PassiveVril() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> LAST_POS.remove(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, e -> LAST_POS.remove(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerRespawnEvent.class, e -> LAST_POS.remove(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener(PassiveVril::onKill);
    }

    /** Hunger (Hollow, while the Path is active): every creature you kill, monster, animal or
     *  neutral, gives back Vril by its size. Kills by spell, arrow or pet count when the game
     *  credits you with them; players and armour stands don't. */
    private static void onKill(net.neoforged.neoforge.event.entity.living.LivingDeathEvent event) {
        if (!(event.getEntity() instanceof net.minecraft.world.entity.Mob dead) || dead.level().isClientSide()) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer killer)) return;
        VrilData data = Spells.data(killer);
        if (!data.active(VrilPath.HOLLOW)) return;
        // Vampyrism works even when Hunger cannot restore any more Vril.
        if (data.activeTier(VrilPath.HOLLOW) >= 2) {
            data.addCorruption(-VrilBalance.VAMPYRISM_KILL_CLEANSE);
        }
        float gain = VrilBalance.hollowKillVril(dead.getMaxHealth());
        data.setVril(data.vril() + gain);
        if (dead.level() instanceof ServerLevel level) {
            level.sendParticles(Spells.particleFor("drain"), dead.getX(), dead.getY() + dead.getBbHeight() / 2, dead.getZ(),
                    12, 0.3, 0.3, 0.3, 0.02);
        }
        killer.displayClientMessage(Component.translatable("message.agartha.passive.hunger", VrilBalance.formatVril(gain)), true);
        Spells.sync(killer);
    }

    /** One interval of {@code seconds}; returns whether the player's Vril changed. */
    static boolean tick(ServerPlayer player, ServerLevel level, VrilData data, float seconds) {
        VrilPath primary = data.primary();
        if (primary != VrilPath.WAYFARER) LAST_POS.remove(player.getUUID());
        float gain = switch (primary) {
            case HOLLOW, KEEPER -> !VrilField.regenerates(level) ? 0F : VrilBalance.lightVril(primary, level.getMaxLocalRawBrightness(player.blockPosition())) * seconds;
            case WAYFARER -> !VrilField.regenerates(level) ? 0F : travelled(player, seconds);
            case SEEKER -> explored(player, level, data);
            default -> 0F;
        };
        if (gain <= 0F || data.vril() >= data.maxVril()) return false;
        data.setVril(data.vril() + gain);
        return true;
    }

    /** Horizontal ground covered on foot since the last interval (riding and flying by elytra don't count). */
    private static float travelled(ServerPlayer player, float seconds) {
        Vec3 now = player.position();
        Vec3 before = LAST_POS.put(player.getUUID(), now);
        if (before == null || player.isPassenger() || player.isFallFlying() || player.getAbilities().flying) return 0F;
        double dx = now.x - before.x, dz = now.z - before.z;
        return VrilBalance.travelVril(Math.sqrt(dx * dx + dz * dz), seconds);
    }

    private static float explored(ServerPlayer player, ServerLevel level, VrilData data) {
        BlockPos pos = player.blockPosition();
        String dimension = level.dimension().location().toString();
        float gain = 0F;
        if (data.exploreChunk(ChunkPos.asLong(pos) * 31L + dimension.hashCode())) {
            gain += VrilBalance.SEEKER_CHUNK_VRIL;
        }
        ResourceLocation biome = level.getBiome(pos).unwrapKey().map(k -> k.location()).orElse(null);
        if (biome != null && data.exploreBiome(biome.toString())) {
            // A new biome widens the Seeker for good instead of refilling them.
            data.addDiscoveryVril(VrilBalance.SEEKER_BIOME_MAX_VRIL);
            Spells.sync(player);
            player.displayClientMessage(Component.translatable("message.agartha.passive.biome",
                    Component.translatable(biome.toLanguageKey("biome")),
                    VrilBalance.formatVril(VrilBalance.SEEKER_BIOME_MAX_VRIL)), true);
        }
        for (Structure structure : level.structureManager().getAllStructuresAt(pos).keySet()) {
            StructureStart start = level.structureManager().getStructureWithPieceAt(pos, structure);
            if (start == null || !start.isValid()) continue;
            if (data.exploreStructure(start.getChunkPos().toLong() * 31L + dimension.hashCode())) {
                gain += VrilBalance.SEEKER_STRUCTURE_VRIL;
                player.displayClientMessage(Component.translatable("message.agartha.passive.structure",
                        VrilBalance.SEEKER_STRUCTURE_VRIL), true);
            }
        }
        return gain;
    }
}
