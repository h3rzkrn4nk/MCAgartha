package dev.agartha.vril;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Runs spell parts later on the server: Echo, Delay, Dawn and Void Collapse, Recall, Rift. Not saved. */
public final class SpellScheduler {
    private record Task(ServerLevel level, long at, Runnable action) {}

    private static final List<Task> TASKS = new ArrayList<>();

    private SpellScheduler() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(SpellScheduler::onTick);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> TASKS.clear());
    }

    public static void after(ServerLevel level, int ticks, Runnable action) {
        TASKS.add(new Task(level, level.getGameTime() + Math.max(1, ticks), action));
    }

    private static void onTick(ServerTickEvent.Post event) {
        if (TASKS.isEmpty()) return;
        List<Task> due = new ArrayList<>();
        TASKS.removeIf(t -> {
            if (t.level().getGameTime() < t.at()) return false;
            due.add(t);
            return true;
        });
        for (Task t : due) {
            try {
                t.action().run();
            } catch (RuntimeException e) {
                dev.agartha.Agartha.LOGGER.warn("A scheduled spell failed", e);
            }
        }
    }
}
