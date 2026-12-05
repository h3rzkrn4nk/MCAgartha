package dev.agartha.effect;

import dev.agartha.Agartha;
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

/** The Hot Springs' water heals gently: a player bathing in it has Regeneration I while in
 *  the water and briefly after. Biomes in {@code #agartha:healing_water}. */
public final class HealingWater {
    public static final TagKey<Biome> HEALING_WATER = TagKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "healing_water"));
    /** Regeneration applied per dose: a little lingers after leaving the water. */
    static final int DURATION = 100;
    /** A fresh dose once the running one has fallen below this many ticks. Regeneration I
     *  heals when its remaining time is a multiple of 50, so topping up from just under 50 to
     *  100 keeps the vanilla pace: half a heart every 2.5 seconds. */
    static final int TOP_UP_BELOW = 50;
    /** Checked every this many ticks (half a second). */
    static final int INTERVAL = 10;

    private HealingWater() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(HealingWater::onPlayerTick);
    }

    /** Whether to give a dose now: bathing in a healing biome, not a spectator, not stacked over
     *  a running dose or a stronger Regeneration. */
    static boolean shouldDose(boolean inWater, boolean healingBiome, boolean spectator, int remaining, int amplifier) {
        return inWater && healingBiome && !spectator && amplifier <= 0 && remaining < TOP_UP_BELOW;
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % INTERVAL != 0) return;
        boolean inWater = player.isInWater() || player.isEyeInFluid(FluidTags.WATER);
        if (!inWater) return;
        boolean healing = player.level().getBiome(player.blockPosition()).is(HEALING_WATER);
        MobEffectInstance running = player.getEffect(MobEffects.REGENERATION);
        int remaining = running == null ? 0 : running.getDuration();
        int amplifier = running == null ? 0 : running.getAmplifier();
        if (shouldDose(true, healing, player.isSpectator(), remaining, amplifier)) {
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, DURATION, 0, true, true));
        }
    }
}
