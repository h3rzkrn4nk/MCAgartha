package dev.agartha.client.compat;

import dev.agartha.Agartha;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.neoforged.fml.ModList;

/**
 * Whether a chunk section has terrain on screen. Sodium replaces vanilla's section renderer,
 * so LevelRenderer.isSectionCompiledAndVisible never sees its sections; Sodium answers with
 * SodiumWorldRenderer.isSectionReady (section coordinates). Reflection keeps Sodium optional.
 */
public final class SodiumSections {
    private static final String RENDERER = "net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer";
    private static boolean resolved;
    private static MethodHandle instance;
    private static MethodHandle ready;

    private SodiumSections() {
    }

    /** Sodium's answer for the section at section coordinates, or null without Sodium. */
    public static Boolean sectionReady(int sectionX, int sectionY, int sectionZ) {
        if (!resolved) resolve();
        if (ready == null) return null;
        try {
            Object renderer = instance.invoke();
            if (renderer == null) return false;
            return (boolean) ready.invoke(renderer, sectionX, sectionY, sectionZ);
        } catch (Throwable e) {
            Agartha.LOGGER.warn("Sodium section query failed; seam portals fall back to the painted seam", e);
            ready = null;
            return false;
        }
    }

    private static void resolve() {
        resolved = true;
        if (!ModList.get().isLoaded("sodium")) return;
        try {
            Class<?> type = Class.forName(RENDERER);
            var lookup = MethodHandles.publicLookup();
            instance = lookup.findStatic(type, "instanceNullable", MethodType.methodType(type));
            ready = lookup.findVirtual(type, "isSectionReady",
                    MethodType.methodType(boolean.class, int.class, int.class, int.class));
        } catch (ReflectiveOperationException | RuntimeException e) {
            Agartha.LOGGER.warn("Sodium is loaded but its section query was not found; seam portals use the painted seam", e);
            instance = null;
            ready = null;
        }
    }
}
