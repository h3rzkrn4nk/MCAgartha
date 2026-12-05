package dev.agartha.effect;

import dev.agartha.Agartha;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The Sadistic Swamp's water is toxic: a player wading or swimming in it is poisoned for
 *  as long as they stay in, and a few seconds after. Biomes in {@code #agartha:toxic_water}. */
public final class ToxicWater {
    public static final TagKey<Biome> TOXIC_WATER = TagKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "toxic_water"));
    /** Poison applied per dose: long enough to linger after leaving the water. */
    static final int DURATION = 100;
    /** A fresh dose once the running one has fallen below this many ticks. */
    static final int TOP_UP_BELOW = 60;
    /** Checked every this many ticks (a quarter second). */
    static final int INTERVAL = 5;

    private ToxicWater() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(ToxicWater::onPlayerTick);
    }

    /** Whether to give a dose now: in toxic water, a spectator never; topped up, never stacked. */
    static boolean shouldDose(boolean inWater, boolean toxicBiome, boolean spectator, boolean creative,
            int remainingPoison) {
        return inWater && toxicBiome && !spectator && !creative && remainingPoison < TOP_UP_BELOW;
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % INTERVAL != 0) return;
        boolean inWater = player.isInWater() || player.isEyeInFluid(FluidTags.WATER);
        if (!inWater) return;
        BlockPos at = player.blockPosition();
        boolean toxic = player.level().getBiome(at).is(TOXIC_WATER);
        MobEffectInstance running = player.getEffect(MobEffects.POISON);
        int remaining = running == null ? 0 : running.getDuration();
        if (shouldDose(true, toxic, player.isSpectator(), player.isCreative(), remaining)) {
            player.addEffect(new MobEffectInstance(MobEffects.POISON, DURATION, 0));
        }
    }
}
