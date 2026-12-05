package dev.agartha.vril;

import dev.agartha.Agartha;
import dev.agartha.registry.AgarthaMagic;
import dev.agartha.world.Leylines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.Level;

/**
 * The Vril field a position stands in, 0..1: Agartha's leylines ({@link Leylines}) and the
 * pocket around any kindled Wayshrine, whichever is stronger. Drives the Power glyph's cost and
 * ritual requirements; regeneration only asks {@link #nearKindledShrine} (see {@code VrilEvents}).
 */
public final class VrilField {
    public static final ResourceKey<Level> AGARTHA = ResourceKey.create(
            Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "agartha"));

    private VrilField() {
    }

    public static float strength(ServerLevel level, BlockPos pos) {
        float field = 0F;
        if (level.dimension().equals(AGARTHA)) {
            field = (float) Leylines.forSeed(level.getSeed()).strength(pos.getX() + 0.5, pos.getZ() + 0.5);
        }
        if (field < VrilBalance.SHRINE_POCKET_STRENGTH && nearKindledShrine(level, pos)) {
            field = VrilBalance.SHRINE_POCKET_STRENGTH;
        }
        return field;
    }

    /** Whether a kindled Wayshrine lies within its pocket radius of {@code pos}. */
    public static boolean nearKindledShrine(ServerLevel level, BlockPos pos) {
        return nearKindledShrine(level, pos, VrilBalance.SHRINE_POCKET_RADIUS);
    }

    /** Whether a kindled Wayshrine lies within {@code radius} blocks of {@code pos}. */
    public static boolean nearKindledShrine(ServerLevel level, BlockPos pos, int radius) {
        return level.getPoiManager().findClosest(
                holder -> holder.is(AgarthaMagic.KINDLED_WAYSHRINE_POI.getKey()),
                pos, radius, PoiManager.Occupancy.ANY).isPresent();
    }
}
