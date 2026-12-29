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

    /** Whether Vril comes back by itself in {@code level}: always in Agartha's own dimensions, elsewhere as the server config says. */
    public static boolean regenerates(Level level) {
        return level.dimension().location().getNamespace().equals(Agartha.MOD_ID)
                || dev.agartha.config.AgarthaConfig.vrilRegenerationElsewhere();
    }

    /** Whether a kindled Wayshrine lies within its pocket radius of {@code pos}. */
    public static boolean nearKindledShrine(ServerLevel level, BlockPos pos) {
        return nearKindledShrine(level, pos, VrilBalance.SHRINE_POCKET_RADIUS);
    }

    /** Whether a kindled Wayshrine (or aligned Star Lens) lies within {@code radius} blocks of {@code pos}. */
    public static boolean nearKindledShrine(ServerLevel level, BlockPos pos, int radius) {
        return near(level, pos, radius, AgarthaMagic.KINDLED_WAYSHRINE_POI.getKey());
    }

    /** Whether any lit shrine of any faction lies within {@code radius} (saving spells, inscribing). */
    public static boolean nearLitShrine(ServerLevel level, BlockPos pos, int radius) {
        return nearKindledShrine(level, pos, radius)
                || near(level, pos, radius, AgarthaMagic.MARKED_WAYSTONE_POI.getKey())
                || near(level, pos, radius, AgarthaMagic.FED_ALTAR_POI.getKey());
    }

    /** Whether a lit shrine refills {@code player} here: a kindled Wayshrine or aligned Lens for
     *  anyone within 24, a marked Waystone for anyone within 16, a fed Altar only for the Hollow. */
    public static boolean shrineRegenerates(ServerLevel level, BlockPos pos, boolean hollow) {
        return nearKindledShrine(level, pos)
                || near(level, pos, VrilBalance.WAYSTONE_REGEN_RADIUS, AgarthaMagic.MARKED_WAYSTONE_POI.getKey())
                || hollow && near(level, pos, VrilBalance.SHRINE_POCKET_RADIUS, AgarthaMagic.FED_ALTAR_POI.getKey());
    }

    /** The corruption field here, 0..1: a fed Hollow Altar holds one around it (Shrines.md). */
    public static float corruptionField(ServerLevel level, BlockPos pos) {
        return near(level, pos, VrilBalance.SHRINE_POCKET_RADIUS, AgarthaMagic.FED_ALTAR_POI.getKey())
                ? VrilBalance.ALTAR_CORRUPTION_FIELD : 0F;
    }

    private static boolean near(ServerLevel level, BlockPos pos, int radius,
            ResourceKey<net.minecraft.world.entity.ai.village.poi.PoiType> key) {
        return level.getPoiManager().findClosest(holder -> holder.is(key), pos, radius,
                PoiManager.Occupancy.ANY).isPresent();
    }
}
