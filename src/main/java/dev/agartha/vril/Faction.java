package dev.agartha.vril;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/**
 * The four factions a player holds standing with (Core Mechanics, "Faction standing and cost").
 * Each Path answers to one of them: standing with that faction makes the Path's Effects cheaper
 * or dearer and opens or closes its shrines. Standing runs from {@link #MIN} to {@link #MAX}.
 *
 * <p>The ordinal is the index into {@link VrilData}'s standing array and travels to the client,
 * so new factions are added at the end.
 */
public enum Faction implements StringRepresentable {
    KEEPERS("keepers", VrilPath.KEEPER),
    HOLLOWED("hollowed", VrilPath.HOLLOW),
    WAYFARERS("wayfarers", VrilPath.WAYFARER),
    SEEKERS("seekers", VrilPath.SEEKER);

    public static final Codec<Faction> CODEC = StringRepresentable.fromEnum(Faction::values);
    public static final int MIN = -100, MAX = 100;

    private final String name;
    private final VrilPath path;

    Faction(String name, VrilPath path) {
        this.name = name;
        this.path = path;
    }

    /** The Path that answers to this faction. */
    public VrilPath path() {
        return path;
    }

    /** The faction {@code path} answers to, or null for {@link VrilPath#NONE}. */
    public static @org.jspecify.annotations.Nullable Faction of(VrilPath path) {
        for (Faction f : values()) if (f.path == path) return f;
        return null;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    /** The five standings, from {@link VrilBalance#standingLevel}. */
    public enum Level implements StringRepresentable {
        HOSTILE("hostile"), DISTRUSTED("distrusted"), NEUTRAL("neutral"), TRUSTED("trusted"), REVERED("revered");

        public static final Codec<Level> CODEC = StringRepresentable.fromEnum(Level::values);

        private final String name;

        Level(String name) {
            this.name = name;
        }

        public String key() {
            return "screen.agartha.standing." + name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }
}
