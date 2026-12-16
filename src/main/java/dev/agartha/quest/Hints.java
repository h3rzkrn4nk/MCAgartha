package dev.agartha.quest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;

/** Which way, and how far, to the nearest place a step names. */
final class Hints {
    private static final String[] DIRECTIONS = {"south", "southwest", "west", "northwest", "north", "northeast", "east",
        "southeast"};
    private static final int RADIUS_CHUNKS = 64;

    private Hints() {
    }

    static Component direction(ServerPlayer player, String location, boolean female) {
        String pronoun = female ? ".she" : ".he";
        var level = player.serverLevel();
        var structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        BlockPos found = null;
        if (location.startsWith("#")) {
            found = level.findNearestMapStructure(TagKey.create(Registries.STRUCTURE, ResourceLocation.parse(location.substring(1))),
                    player.blockPosition(), RADIUS_CHUNKS, false);
        } else if (!location.startsWith("biome:")) {
            var holder = structures.getHolder(ResourceLocation.parse(location)).orElse(null);
            if (holder != null) {
                var result = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(holder),
                        player.blockPosition(), RADIUS_CHUNKS, false);
                if (result != null) found = result.getFirst();
            }
        } else {
            var result = level.findClosestBiome3d(h -> h.is(ResourceLocation.parse(location.substring(6))),
                    player.blockPosition(), 6400, 32, 64);
            if (result != null) found = result.getFirst();
        }
        if (found == null) return Component.translatable("message.agartha.dialogue.points.none" + pronoun);
        double dx = found.getX() + 0.5 - player.getX(), dz = found.getZ() + 0.5 - player.getZ();
        int distance = Math.max(10, (int) Math.round(Math.hypot(dx, dz) / 10.0) * 10);
        int sector = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(-dx, dz)) / 45.0), 8);
        return Component.translatable("message.agartha.dialogue.points" + pronoun,
                Component.translatable("direction.agartha." + DIRECTIONS[sector]), distance);
    }
}
