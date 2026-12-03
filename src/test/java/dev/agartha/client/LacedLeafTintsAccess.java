package dev.agartha.client;

/** Test access to LacedLeafTints' package-private tables. */
public final class LacedLeafTintsAccess {
    private LacedLeafTintsAccess() {
    }

    public static boolean foliage(String base) {
        return LacedLeafTints.FOLIAGE.contains(base);
    }

    public static Integer constant(String base) {
        return LacedLeafTints.CONSTANT.get(base);
    }
}
