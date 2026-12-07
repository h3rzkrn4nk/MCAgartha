package dev.agartha.compat;

/**
 * Stands in for 26.1's {@code Block.UPDATE_SKIP_ON_PLACE}: a block placed with {@link #FLAG}
 * does not run its {@code onPlace} (no fluid tick for water, no survival check for fire). The
 * dream arenas place blocks in any order this way. 1.21.1 has no such flag, so the bit is
 * Agartha's own: ScriptedPlacementMixin notes it in {@code Level.setBlock} and
 * SkipOnPlaceChunkMixin skips the chunk's onPlace call while it is set. Server thread only.
 */
public final class SkipOnPlace {
    /** Unused by 1.21.1's update flags (which end at UPDATE_MOVE_BY_PISTON = 64). */
    public static final int FLAG = 1 << 12;
    private static int depth;

    private SkipOnPlace() {}

    public static void enter(int flags) { if ((flags & FLAG) != 0) depth++; }

    public static void exit(int flags) { if ((flags & FLAG) != 0 && depth > 0) depth--; }

    public static boolean active() { return depth > 0; }
}
