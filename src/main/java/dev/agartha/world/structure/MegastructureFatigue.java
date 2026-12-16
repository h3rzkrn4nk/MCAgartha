package dev.agartha.world.structure;

import dev.agartha.Agartha;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

public final class MegastructureFatigue {
    private static final TagKey<Structure> MEGASTRUCTURES =
            TagKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "megastructures"));
    private static final int CHECK_EVERY = 20;
    private static final int AMPLIFIER = 2;

    private MegastructureFatigue() {}

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % CHECK_EVERY != 0) return;
        var current = player.getEffect(MobEffects.MINING_FATIGUE);
        // Retire the infinite ambient effect saved by the old Sunken Sanctuary rule.
        if (current != null && current.isInfiniteDuration() && current.isAmbient() && current.getAmplifier() == AMPLIFIER) {
            player.removeEffect(MobEffects.MINING_FATIGUE);
            current = null;
        }
        if (player.isCreative() || player.isSpectator()
                || current != null && current.getAmplifier() >= AMPLIFIER && current.getDuration() > CHECK_EVERY) return;

        var level = player.level();
        var pos = player.blockPosition();
        var registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        var starts = level.structureManager().startsForStructure(player.chunkPosition(),
                structure -> registry.wrapAsHolder(structure).is(MEGASTRUCTURES));
        for (var start : starts) {
            if (start.getPieces().stream().anyMatch(piece -> piece.getBoundingBox().isInside(pos))) {
                player.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, CHECK_EVERY + 5,
                        AMPLIFIER, true, false, true));
                return;
            }
        }
    }
}
