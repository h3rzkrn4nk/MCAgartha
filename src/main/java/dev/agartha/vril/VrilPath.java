package dev.agartha.vril;

import com.mojang.serialization.Codec;
import java.util.List;
import net.minecraft.util.StringRepresentable;

/**
 * The Vril Paths (design §6). The prototype ships Keeper, Hollow and Wayfarer; Seeker follows in
 * Phase 6. {@link #NONE} marks glyphs every awakened caster can learn (forms and modifiers).
 *
 * <p>The ordinal travels in {@link dev.agartha.network.WayshrineActionPayload}, so new Paths are
 * added at the end.
 */
public enum VrilPath implements StringRepresentable {
    NONE("none"),
    KEEPER("keeper"),
    HOLLOW("hollow"),
    WAYFARER("wayfarer");

    public static final Codec<VrilPath> CODEC = StringRepresentable.fromEnum(VrilPath::values);

    /** The Paths a player can awaken at a kindled Wayshrine, in the order the dialog lists them. */
    public static final List<VrilPath> AWAKENABLE = List.of(KEEPER, HOLLOW, WAYFARER);

    private final String name;

    VrilPath(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
