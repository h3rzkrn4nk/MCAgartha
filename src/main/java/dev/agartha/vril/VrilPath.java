package dev.agartha.vril;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/**
 * The Vril Paths (design §6). The magic prototype ships Keeper and Hollow; Seeker and Wayfarer
 * follow in Phase 6. {@link #NONE} marks glyphs every awakened caster can learn (forms and
 * modifiers).
 */
public enum VrilPath implements StringRepresentable {
    NONE("none"),
    KEEPER("keeper"),
    HOLLOW("hollow");

    public static final Codec<VrilPath> CODEC = StringRepresentable.fromEnum(VrilPath::values);

    private final String name;

    VrilPath(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
