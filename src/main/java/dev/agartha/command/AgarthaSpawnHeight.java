package dev.agartha.command;

public final class AgarthaSpawnHeight {
    private AgarthaSpawnHeight() {
    }

    public static int safeSpawnY(int surfaceY, int maxY) {
        return Math.min(Math.max(surfaceY + 32, 128), maxY - 1);
    }
}
