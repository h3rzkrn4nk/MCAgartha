package dev.agartha.boss;

import dev.agartha.Agartha;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.BossEvent;

/** The phase travels with the boss bar, including for players who join a fight in progress. */
public final class BossPhaseMusic {
    public static final String PREFIX = "music.combat.";
    private static final String BAR = "boss.agartha.phase.";
    public static final List<String> PHASES = List.of(
            SunwardenFight.BLADE, SunwardenFight.MIRRORS, SunwardenFight.OVERCHARGE,
            HollowKingFight.COURT, HollowKingFight.DRAIN, HollowKingFight.COLLAPSE,
            GaleFight.CROSSWINDS, GaleFight.SIGHTING, GaleFight.EYE,
            AvatarFight.CORONA, AvatarFight.ECLIPSE, AvatarFight.BLACK_NOON,
            "wreck", "undertow", "awakening", "fracture");

    private BossPhaseMusic() {}

    public static Component title(String phase, String fallback) {
        return Component.translatableWithFallback(BAR + phase, fallback);
    }

    public static boolean isLoop(ResourceLocation id) {
        return id.getNamespace().equals(Agartha.MOD_ID) && id.getPath().startsWith(PREFIX);
    }

    /** Prefer a named arena phase to a nearby roaming boss. Never compare displayed or translated text. */
    public static String select(Iterable<? extends BossEvent> bars) {
        String roaming = "";
        for (BossEvent bar : bars) {
            if (!bar.shouldPlayBossMusic() || !(bar.getName().getContents() instanceof TranslatableContents name)) continue;
            String key = name.getKey();
            if (key.startsWith(BAR)) {
                String phase = key.substring(BAR.length());
                if (PHASES.contains(phase)) return phase;
            }
            if (!roaming.isEmpty()) continue;
            // Match the exact half-health boundaries used by the pressure burst and slam cooldown.
            roaming = switch (key) {
                case "entity.agartha.drowned_warden" -> bar.getProgress() <= .5F ? "undertow" : "wreck";
                case "entity.agartha.crystal_colossus" -> bar.getProgress() < .5F ? "fracture" : "awakening";
                default -> "";
            };
        }
        return roaming;
    }
}
