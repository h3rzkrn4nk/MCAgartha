package dev.agartha.vril;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/**
 * The four faction shrines (docs/magic/Shrines.md). Each is woken by its own ritual, teaches its own
 * faction's glyphs, awakens and deepens its own Path, and has its own rest action. The Wayshrine is
 * the Keepers'; it also awakens any Path for a player who has none, so the first hour works for all.
 *
 * <p>The ordinal travels in {@link dev.agartha.network.WayshrineStatusPayload}; new kinds go at the end.
 */
public enum ShrineType implements StringRepresentable {
    WAYSHRINE("wayshrine", Faction.KEEPERS, VrilBalance.SHRINE_POCKET_RADIUS),
    HOLLOW_ALTAR("hollow_altar", Faction.HOLLOWED, VrilBalance.SHRINE_POCKET_RADIUS),
    WAYSTONE("waystone", Faction.WAYFARERS, VrilBalance.WAYSTONE_REGEN_RADIUS),
    STAR_LENS("star_lens", Faction.SEEKERS, VrilBalance.SHRINE_POCKET_RADIUS);

    public static final Codec<ShrineType> CODEC = StringRepresentable.fromEnum(ShrineType::values);

    private final String name;
    private final Faction faction;
    private final int regenRadius;

    ShrineType(String name, Faction faction, int regenRadius) {
        this.name = name;
        this.faction = faction;
        this.regenRadius = regenRadius;
    }

    public Faction faction() {
        return faction;
    }

    /** The Path this shrine awakens, deepens and teaches. */
    public VrilPath path() {
        return faction.path();
    }

    /** How far its +0.9 Vril/s reaches while lit. */
    public int regenRadius() {
        return regenRadius;
    }

    /** Whether a lit shrine of this kind makes a Vril field (Power and rituals answer to it). */
    public boolean makesField() {
        return this == WAYSHRINE || this == STAR_LENS;
    }

    /** The shrine whose Path is {@code path}; the Wayshrine for {@link VrilPath#NONE}. */
    public static ShrineType of(VrilPath path) {
        for (ShrineType t : values()) if (t.path() == path) return t;
        return WAYSHRINE;
    }

    public static ShrineType byOrdinal(int ordinal) {
        return ordinal >= 0 && ordinal < values().length ? values()[ordinal] : WAYSHRINE;
    }

    /** The translation key stem for its name, rest action and checklist: {@code shrine.agartha.<name>}. */
    public String key() {
        return "shrine.agartha." + name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
