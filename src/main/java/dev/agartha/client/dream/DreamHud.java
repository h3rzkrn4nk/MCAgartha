package dev.agartha.client.dream;

import dev.agartha.network.DreamStatePayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Modest screen-edge effects keep the route and the player's aim readable. */
final class DreamHud {
    private DreamHud() {}

    static float exposure() {
        float value = DreamClient.snapshot() == null ? 0 : DreamClient.snapshot().exposure();
        return Float.isFinite(value) ? Math.clamp(value, 0F, 1F) : 0F;
    }

    static void overlay(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        if (!DreamClient.active() || !DreamClient.inAstral() || !DreamClient.visualEffectsEnabled()) return;
        int w = graphics.guiWidth(), h = graphics.guiHeight();
        String stage = DreamClient.token(DreamClient.snapshot().stage());
        float effects = Minecraft.getInstance().options.screenEffectScale().get().floatValue();
        float phase = (DreamClient.stateTicks() + delta.getGameTimeDeltaPartialTick(false)) * 0.075F;
        if (stage.equals("air") && running()) airWind(graphics, delta, effects);
        if (stage.equals("fire") && running()) fire(graphics, delta, effects);
        if (stage.equals("water") || stage.equals("mirror")) {
            float pulse = (float) (0.5 + 0.5 * Math.sin(phase));
            int alpha = Math.round(effects * (stage.equals("water") ? 20 + 15 * pulse + exposure() * 70 : 38));
            int color = stage.equals("water") ? 0x123955 : 0x251A37;
            int edge = Math.max(12, Math.min(w, h) / 8);
            // Fade toward the center so the route remains readable.
            for (int band = 0; band < 6; band++) {
                int start = edge * band / 6, end = edge * (band + 1) / 6;
                int tint = ((alpha * (6 - band) / 6) << 24) | (color & 0xFFFFFF);
                graphics.fill(start, start, w - start, end, tint);
                graphics.fill(start, h - end, w - start, h - start, tint);
                graphics.fill(start, end, end, h - end, tint);
                graphics.fill(w - end, end, w - start, h - end, tint);
            }
        }
        if (DreamClient.token(DreamClient.snapshot().state()).equals("intro")) {
            graphics.fill(0, 0, w, Math.min(34, h / 8), 0xC8000000);
            graphics.fill(0, h - Math.min(34, h / 8), w, h, 0xC8000000);
        }
    }

    private static boolean running() {
        return DreamClient.snapshot() != null && DreamClient.token(DreamClient.snapshot().state()).equals("running");
    }

    static float runFraction() { return running() ? Math.clamp(DreamClient.stateTicks() / 1800F, 0F, 1F) : 0F; }

    private static void airWind(GuiGraphicsExtractor graphics, DeltaTracker delta, float effects) {
        float time = DreamClient.stateTicks() + delta.getGameTimeDeltaPartialTick(false);
        float gust = time % 160;
        if (gust < 30 || gust >= 110) return;
        double worldX = Math.sin(time / 100.0);
        float intensity = runFraction() * (float) Math.abs(worldX) * (float) Math.sin((gust - 30) * Math.PI / 80);
        if (intensity < 0.01F || effects <= 0) return;
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        float direction = (float) (-Math.signum(worldX) * camera.leftVector().x());
        if (Math.abs(direction) < 0.15F) return;
        int w = graphics.guiWidth(), h = graphics.guiHeight();
        int count = 3 + Math.round(22 * intensity);
        int tint = (Math.round((35 + intensity * 65) * effects) << 24) | 0xD5EBF5;
        for (int i = 0; i < count; i++) {
            float travel = (time * (1.5F + 6 * intensity) * direction + i * 83.7F) % (w + 100);
            if (travel < 0) travel += w + 100;
            int x = (int) travel - 50;
            int y = Math.floorMod(i * 43 + (int) (Math.sin(time * 0.025 + i) * 9), Math.max(1, h - 40)) + 20;
            int length = 12 + Math.round(intensity * 44) + i % 9;
            graphics.fill(x, y, x + length, y + 1, tint);
            graphics.fill(x + 4, y + 2, x + length - 3, y + 3, (tint & 0xFFFFFF) | ((tint >>> 25) << 24));
        }
    }

    private static void fire(GuiGraphicsExtractor graphics, DeltaTracker delta, float effects) {
        if (effects <= 0) return;
        int w = graphics.guiWidth(), h = graphics.guiHeight();
        float time = DreamClient.stateTicks() + delta.getGameTimeDeltaPartialTick(false);
        float thickness = running() ? 1F - 0.85F * runFraction() : 0.15F;
        int veil = Math.round((15 + 95 * thickness) * effects);
        graphics.fill(0, 0, w, h, (veil << 24) | 0x24110A);
        // AtlasManager uses logical atlas IDs, not the texture path in TextureAtlas.LOCATION_BLOCKS.
        var atlas=Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
        int count = 10, tongueWidth = Math.max(16, w / 7);
        for (int i = 0; i < count; i++) {
            float flicker = (float) (0.5 + 0.5 * Math.sin(time * 0.11 + i * 1.7));
            int height = Math.round(h * (0.10F + thickness * (0.42F + flicker * 0.18F)));
            int x = i * w / (count - 1) - tongueWidth / 2;
            int color = (Math.round((65 + thickness * 170) * effects) << 24) | 0xFFFFFF;
            var sprite=atlas.getSprite(i%2==0?DreamFireTextures.BLOCK_FLAME_0:DreamFireTextures.BLOCK_FLAME_1);
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, h - height, tongueWidth, height, color);
        }
        // Broad moving smoke veils obscure the early pass, then thin over the same 1800 ticks as slowdown.
        for (int i = 0; i < 7; i++) {
            int y = (int) ((i * h / 5F - time * (0.12F + i * 0.015F)) % (h + 80));
            if (y < -40) y += h + 80;
            int alpha = Math.round((8 + thickness * 44) * effects);
            graphics.fillGradient(0, y - 40, w, y + 24, (alpha << 24) | 0x282421, 0x00282421);
        }
    }

    static void status(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (DreamClient.blackedOut() || !DreamClient.hudVisible() || mc.player == null || mc.options.hideGui) return;
        DreamStatePayload state = DreamClient.snapshot();
        if (state.debug()) {
            var debugLines = mc.font.split(Component.literal("DREAM DEBUG • progression and costs not saved"),
                    Math.max(1, graphics.guiWidth() - 16));
            int debugY = graphics.guiHeight() - 24 - debugLines.size() * 11;
            for (FormattedCharSequence line : debugLines) {
                graphics.text(mc.font, line, 8, debugY, 0xFFFFBB66, true);
                debugY += 11;
            }
        }
        if (DreamClient.token(state.state()).equals("result")) {
            result(graphics, mc, state);
            return;
        }
        String stage = DreamClient.token(state.stage());
        // The Guardian's boss bar sits at the same height; it already names the fight.
        if (stage.equals("guardian")) return;
        String label = switch (stage) {
            case "air" -> "Trial of Air";
            case "mirror" -> "Trial of Mirror";
            case "fire" -> "Trial of Fire";
            default -> dev.agartha.boss.DreamLessons.isLesson(stage) ? lessonTitle(stage) : "Trial of Water";
        };
        Component title = Component.literal(label);
        graphics.text(mc.font, title, (graphics.guiWidth() - mc.font.width(title)) / 2, 12, 0xFFE0D3AB, true);
    }

    /** A lesson dream's name, for the HUD and the offer screen. */
    static String lessonTitle(String stage) {
        return switch (stage) {
            case "lesson_hollow", "lesson_hollow_step" -> "Lesson of the Hollowed";
            case "lesson_keeper" -> "Lesson of the Keepers";
            case "lesson_wayfarer" -> "Lesson of the Wayfarers";
            case "lesson_seeker" -> "Lesson of the Seekers";
            default -> "A lesson";
        };
    }

    private static void result(GuiGraphicsExtractor graphics, Minecraft mc, DreamStatePayload state) {
        int width = Math.min(320, graphics.guiWidth() - 32);
        int left = (graphics.guiWidth() - width) / 2;
        var lines = mc.font.split(Component.literal(state.text()), width);
        int count = Math.min(lines.size(), Math.max(1, (graphics.guiHeight() - 100) / 11));
        int height = 50 + count * 11;
        int top = Math.max(12, (graphics.guiHeight() - height) / 2);
        graphics.fill(left - 10, top, left + width + 10, top + height, 0xED101522);
        boolean lesson = dev.agartha.boss.DreamLessons.isLesson(DreamClient.token(state.stage()));
        // A lesson is no part of the Guardian's story: neither its victory nor its trials are named.
        graphics.text(mc.font, Component.literal(!lesson && state.victory() ? "Guardian defeated" : "The dream recedes"),
                left, top + 10, 0xFFE0D3AB, false);
        for (int i = 0; i < count; i++) graphics.text(mc.font, lines.get(i), left, top + 26 + i * 11, 0xFFEBEEF5, false);
        if (!lesson)
            graphics.text(mc.font, Component.literal("Trials passed: " + Integer.bitCount(state.completed() & 15) + "/4"),
                    left, top + height - 14, 0xFFA8BBCB, false);
    }
}
