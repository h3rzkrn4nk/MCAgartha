package dev.agartha.compat;

import org.joml.Vector3f;

/** 26.1 builds dust particles from a packed RGB int; 1.21.1 wants a colour vector. */
public final class Dust {
    private Dust() {}

    public static Vector3f rgb(int rgb) {
        return new Vector3f((rgb >> 16 & 0xFF) / 255F, (rgb >> 8 & 0xFF) / 255F, (rgb & 0xFF) / 255F);
    }
}
