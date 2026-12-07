package dev.agartha.client.vril;

import dev.agartha.Agartha;
import dev.agartha.config.AgarthaConfig;
import dev.agartha.crossing.AgarthaAttachments;
import dev.agartha.registry.AgarthaMagic;
import dev.agartha.vril.Glyph;
import dev.agartha.vril.SpellGrammar;
import dev.agartha.vril.VrilBalance;
import dev.agartha.vril.VrilData;
import dev.agartha.vril.VrilPath;
import dev.agartha.vril.VrilRegistries;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;

/**
 * Vril HUD (design §6): the Vril meter and, once corrupted, the corruption meter, stacked above
 * the right-hand survival bars; the prepared spell's glyphs beside the hotbar with a cooldown
 * sweep; and the faint corruption overlay while Touched.
 */
final class VrilHud {
    private static final Identifier VRIL_BACKGROUND = sprite("hud/vril_meter_background");
    private static final Identifier VRIL_PROGRESS = sprite("hud/vril_meter_progress");
    private static final Identifier CORRUPTION_BACKGROUND = sprite("hud/corruption_meter_background");
    private static final Identifier CORRUPTION_PROGRESS = sprite("hud/corruption_meter_progress");
    private static final Identifier READY_FRAME = sprite("spell_state/ready_frame");
    private static final Identifier NO_VRIL = sprite("spell_state/no_vril");
    /** Stage one's screen-edge veil. ({@code corruption_overlay_1} is too faint to read at any alpha;
     *  3 and 4 are kept for the later stages.) */
    private static final Identifier OVERLAY =
            Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "textures/misc/corruption_overlay_2.png");
    private static final int METER_WIDTH = 81;
    private static final int METER_HEIGHT = 9;
    private static final int COOLDOWN_FRAMES = 8;
    /** The bound spell's framed Effect icon. */
    private static final int SLOT = 20;
    private static final int QUICK_ICON = 12;
    private static final int QUICK_GAP = 12;

    private VrilHud() {
    }

    private static Identifier sprite(String path) {
        return Identifier.fromNamespaceAndPath(Agartha.MOD_ID, path);
    }

    private static VrilData data(LocalPlayer player) {
        return player.getData(AgarthaAttachments.VRIL);
    }

    private static boolean hidden(Minecraft minecraft) {
        return minecraft.gui.hud.isHidden() || minecraft.player == null || minecraft.player.isSpectator();
    }

    static void renderMeters(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (hidden(minecraft) || minecraft.gameMode == null || !minecraft.gameMode.canHurtPlayer()) return;
        VrilData data = data(minecraft.player);
        boolean awakened = data.awakened(VrilPath.NONE);
        if (!awakened && data.corruption() <= 0F) return;
        int x = graphics.guiWidth() / 2 + 91 - METER_WIDTH;
        if (awakened) {
            int y = graphics.guiHeight() - minecraft.gui.hud.rightHeight;
            minecraft.gui.hud.rightHeight += 10;
            meter(graphics, VRIL_BACKGROUND, VRIL_PROGRESS, x, y, data.vril() / data.maxVril());
        }
        if (data.corruption() > 0F) {
            int y = graphics.guiHeight() - minecraft.gui.hud.rightHeight;
            minecraft.gui.hud.rightHeight += 10;
            // The meter spans the full 0..1 scale; the prototype stops short of its midpoint.
            meter(graphics, CORRUPTION_BACKGROUND, CORRUPTION_PROGRESS, x, y, data.corruption());
        }
    }

    private static void meter(GuiGraphicsExtractor graphics, Identifier background, Identifier progress,
            int x, int y, float fraction) {
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, background, x, y, METER_WIDTH, METER_HEIGHT);
        int filled = Math.round(METER_WIDTH * Math.clamp(fraction, 0F, 1F));
        if (filled > 0) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, progress, METER_WIDTH, METER_HEIGHT, 0, 0,
                    x, y, filled, METER_HEIGHT);
        }
    }

    static void renderPreparedSpell(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (hidden(minecraft) || minecraft.level == null) return;
        LocalPlayer player = minecraft.player;
        VrilData data = data(player);
        Optional<Registry<Glyph>> registry = minecraft.level.registryAccess().lookup(VrilRegistries.GLYPH);
        if (registry.isEmpty()) return;
        int effectY = graphics.guiHeight() - 21;
        List<Glyph> prepared = resolveSpell(data.prepared(), registry.get());
        if (prepared.size() >= 2) {
            int x = graphics.guiWidth() / 2 - 91 - SLOT - 6;
            drawSpellStack(graphics, data, data.prepared(), prepared, x, effectY, SLOT, true,
                    !player.getAbilities().instabuild
                            && data.vril() + 1.0E-4F < SpellGrammar.cost(prepared,
                                    dev.agartha.client.LeylineClearing.strength()));
        }
        int quickX = graphics.guiWidth() / 2 + 91 + 4;
        for (int i = 0; i < VrilData.SPELL_SLOTS; i++) {
            List<Glyph> quickCast = resolveSpell(data.slot(i), registry.get());
            if (quickCast.size() < 2) continue;
            drawSpellStack(graphics, data, data.slot(i), quickCast, quickX + i * QUICK_GAP, effectY + 6,
                    QUICK_ICON, false, false);
            graphics.text(minecraft.font, String.valueOf(i + 1), quickX + i * QUICK_GAP + 8,
                    effectY - 5, 0xFFE7E0CE, false);
        }
    }

    private static List<Glyph> resolveSpell(List<Identifier> ids, Registry<Glyph> registry) {
        if (ids.size() < 2) return List.of();
        List<Glyph> spell = new ArrayList<>(ids.size());
        for (Identifier id : ids) {
            Glyph glyph = registry.getValue(id);
            if (glyph == null) return List.of();
            spell.add(glyph);
        }
        return spell;
    }

    private static void drawSpellStack(GuiGraphicsExtractor graphics, VrilData data, List<Identifier> ids,
            List<Glyph> spell, int x, int effectY, int iconSize, boolean framed, boolean lowVril) {
        Glyph effect = spell.get(1);
        int drawnSize = framed ? Math.min(QUICK_ICON, iconSize - 8) : Math.min(QUICK_ICON, iconSize);
        int drawnOffset = (iconSize - drawnSize) / 2;
        int effectX = x + drawnOffset;
        int drawnY = effectY + drawnOffset;
        if (framed) graphics.blitSprite(RenderPipelines.GUI_TEXTURED, READY_FRAME, x, effectY, iconSize, iconSize);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, effect.icon(), effectX, drawnY, drawnSize, drawnSize);
        long remaining = data.cooldownUntil(ids.get(1)) - Minecraft.getInstance().level.getGameTime();
        int cooldown = Math.max(VrilBalance.MIN_CAST_COOLDOWN, effect.cooldown());
        if (remaining > 0 && cooldown > 0) {
            Identifier cooldownSprite = sprite("spell_state/cooldown_" + Math.clamp(
                    (int) (COOLDOWN_FRAMES * remaining / cooldown), 0, COOLDOWN_FRAMES - 1));
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, cooldownSprite, effectX, drawnY, drawnSize, drawnSize);
        } else if (lowVril) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, NO_VRIL, effectX, drawnY, drawnSize, drawnSize);
        }
        for (int i = 2; i < spell.size(); i++) {
            int modifierY = drawnY - (i - 1) * (QUICK_ICON + 2);
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, spell.get(i).icon(),
                    x + (iconSize - QUICK_ICON) / 2, modifierY, QUICK_ICON, QUICK_ICON);
        }
    }

    static void renderCorruptionOverlay(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.gui.hud.isHidden() || !AgarthaConfig.corruptionEffects()
                || !minecraft.player.hasEffect(AgarthaMagic.CORRUPTION_TOUCHED)) {
            return;
        }
        float corruption = data(minecraft.player).corruption();
        // Dim at the stage-one threshold, heavier toward stage two, with a slow breathing pulse.
        float strength = Math.clamp((corruption - VrilBalance.TOUCHED) / (0.5F - VrilBalance.TOUCHED), 0F, 1F);
        // A slow breath, about 5 seconds a cycle, swinging the veil's strength by a third either way.
        float pulse = 0.2F * (float) Math.sin((minecraft.player.tickCount + delta.getGameTimeDeltaPartialTick(false)) * 0.063F);
        int alpha = Math.round(255 * Math.clamp(0.5F + 0.3F * strength + pulse, 0.15F, 1F));
        int w = graphics.guiWidth(), h = graphics.guiHeight();
        graphics.blit(RenderPipelines.GUI_TEXTURED, OVERLAY, 0, 0, 0, 0, w, h, 256, 256, 256, 256,
                (alpha << 24) | 0xFFFFFF);
    }
}
