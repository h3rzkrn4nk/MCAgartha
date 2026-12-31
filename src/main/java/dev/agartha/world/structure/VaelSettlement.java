package dev.agartha.world.structure;

import dev.agartha.Agartha;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import org.jetbrains.annotations.Nullable;

/** Coordinates in the six intact Vael templates. Only the marked stone courses can suffer raid damage. */
public enum VaelSettlement implements StringRepresentable {
    // Yard x/y/z, spawn radius, then x/z pairs for the inlays at yard height.
    OUTPOST(5, 1, 6, 8, 0,1),
    FARMSTEAD(10, 1, 11, 12, 5,9, 11,8),
    FIELDS(24, 1, 21, 20, 14,4, 34,4, 21,34, 27,34),
    MILL(11, 3, 14, 14, 5,8, 11,8, 5,21, 11,21),
    HAMLET(16, 1, 16, 16, 6,12, 22,12, 7,19, 23,19),
    VILLAGE(32, 1, 30, 26, 14,14, 26,14, 41,14, 54,14, 28,35, 36,35, 14,42, 26,42);

    public final ResourceLocation id;
    final BlockPos yard;
    public final int perimeter;
    final List<BlockPos> lights;

    VaelSettlement(int x, int y, int z, int perimeter, int... positions) {
        this.id = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "vael_" + getSerializedName() + "_intact");
        this.yard = new BlockPos(x, y, z);
        this.perimeter = perimeter;
        var points = new java.util.ArrayList<BlockPos>();
        for (int i = 0; i < positions.length; i += 2) points.add(new BlockPos(positions[i], y, positions[i + 1]));
        this.lights = List.copyOf(points);
    }

    @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }

    public static @Nullable VaelSettlement find(ResourceLocation id) {
        for (var site : values()) if (site.id.equals(id)) return site;
        return null;
    }

    public BlockPos center(PoolElementStructurePiece piece) {
        return piece.getPosition().offset(yard.rotate(piece.getRotation()));
    }
}
