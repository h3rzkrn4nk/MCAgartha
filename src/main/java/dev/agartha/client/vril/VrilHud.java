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
import net.minecraft.network.chat.Component;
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
    /** A red cross over each Effect while the Vril is burnt out. */
    private static final Identifier BURNT_OUT = sprite("spell_state/burnt_out");
    /** The screen-edge veil by stage: Touched, Marked, Hollowing and Hollowed. ({@code corruption_overlay_1}
     *  is too faint to read at any alpha.) */
    private static final Identifier[] OVERLAYS = {
            Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "textures/misc/corruption_overlay_2.png"),
            Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "textures/misc/corruption_overlay_3.png"),
            Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "textures/misc/corruption_overlay_4.png")};
    /** The small numbers drawn inside the meters, as a fraction of normal text size. */
    private static final float METER_TEXT_SCALE = 0.75F;
    private static final int METER_WIDTH = 81;
    private static final int METER_HEIGHT = 9;
    private static final int COOLDOWN_FRAMES = 8;
    /** The bound spell's framed Effect icon. */
    private static final int SLOT = 20;
    private static final int QUICK_ICON = 12;
    /** Width of vanilla's off-hand slot beside the hotbar. */
    private static final int OFFHAND_SLOT = 29;

    private VrilHud() {
    }

    private static Identifier sprite(String path) {
        return Identifier.fromNamespaceAndPath(Agartha.MOD_ID, path);
    }

    private static VrilData data(LocalPlayer player) {
        return player.getData(AgarthaAttachments.VRIL);
    }

    private static boolean hidden(Minecraft minecraft) {
        return minecraft.options.hideGui || minecraft.player == null || minecraft.player.isSpectator();
    }

    static void renderMeters(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (hidden(minecraft) || minecraft.gameMode == null || !minecraft.gameMode.canHurtPlayer()) return;
        VrilData data = data(minecraft.player);
        boolean awakened = data.awakened(VrilPath.NONE);
        if (!awakened && data.corruption() <= 0F) return;
        int x = graphics.guiWidth() / 2 + 91 - METER_WIDTH;
        if (awakened) {
            int y = graphics.guiHeight() - minecraft.gui.rightHeight;
            minecraft.gui.rightHeight += 10;
            meter(graphics, VRIL_BACKGROUND, VRIL_PROGRESS, x, y, data.vril() / data.maxVril());
            String label;
            if (data.burntOut() && minecraft.level != null) {
                long left = Math.max(0L, data.burnoutUntil() - minecraft.level.getGameTime());
                label = Component.translatable("hud.agartha.burnout", (left + 1199) / 1200).getString();
            } else {
                label = Math.round(Math.floor(data.vril())) + "/" + Math.round(Math.floor(data.maxVril()));
            }
            meterLabel(graphics, minecraft, label, x, y, data.burntOut() ? 0xFFC090E0 : 0xFFE8F4FF);
        }
        if (data.corruption() > 0F) {
            int y = graphics.guiHeight() - minecraft.gui.rightHeight;
            minecraft.gui.rightHeight += 10;
            meter(graphics, CORRUPTION_BACKGROUND, CORRUPTION_PROGRESS, x, y, data.corruption());
            meterLabel(graphics, minecraft, Math.round(data.corruption() * 100F) + "%", x, y, 0xFFE8D0F0);
        }
    }

    /** A small number centred in a meter, shadowed so it reads over both the empty and full parts. */
    private static void meterLabel(GuiGraphicsExtractor graphics, Minecraft minecraft, String label, int x, int y, int color) {
        float width = minecraft.font.width(label) * METER_TEXT_SCALE;
        graphics.pose().pushMatrix();
        graphics.pose().translate(x + (METER_WIDTH - width) / 2F, y + (METER_HEIGHT - 7 * METER_TEXT_SCALE) / 2F);
        graphics.pose().scale(METER_TEXT_SCALE, METER_TEXT_SCALE);
        graphics.text(minecraft.font, label, 0, 0, color, true);
        graphics.pose().popMatrix();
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
        // Vanilla draws the off-hand slot (29 wide) beside the hotbar when the off hand holds
        // something: on the left for right-handed players, on the right otherwise. Step around it.
        boolean offhand = !player.getOffhandItem().isEmpty();
        boolean offhandLeft = player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT;
        int leftShift = offhand && offhandLeft ? OFFHAND_SLOT : 0;
        int rightShift = offhand && !offhandLeft ? OFFHAND_SLOT : 0;
        int quickX = graphics.guiWidth() / 2 + 91 + 4 + rightShift;
        int quickIcon = Math.min(QUICK_ICON,
            Math.max(4, (graphics.guiWidth() - quickX - 4) / VrilData.SPELL_SLOTS));
        List<Glyph> prepared = resolveSpell(data.prepared(), registry.get());
        if (prepared.size() >= 2) {
            int x = graphics.guiWidth() / 2 - 91 - SLOT - 6 - leftShift;
            boolean lowVril = !player.getAbilities().instabuild
                    && data.vril() + 1.0E-4F < SpellGrammar.cost(prepared,
                            dev.agartha.client.LeylineClearing.strength());
            drawSpellStack(graphics, data, data.prepared(), prepared, x, effectY, SLOT, true, lowVril);
        }

        int quickEffectY = effectY + 6;
        for (int i = 0; i < VrilData.SPELL_SLOTS; i++) {
            // The held focus's own saved spells (a Spiritwood Staff's when none is held).
            List<Identifier> ids = data.slot(dev.agartha.item.VrilFocusItem.slotKind(player), i);
            List<Glyph> quickCast = resolveSpell(ids, registry.get());
            if (quickCast.size() < 2) continue;
            int x = quickX + i * quickIcon;
            drawSpellStack(graphics, data, ids, quickCast, x, quickEffectY, quickIcon, false, false);
            int labelY = quickEffectY - (quickCast.size() - 1) * (quickIcon + 2) + 1;
            // The quick-cast key's own name, clipped to the icon; nothing while it is unbound.
            net.minecraft.client.KeyMapping key = VrilClient.QUICK_CAST[i];
            if (key.isUnbound()) continue;
            String label = minecraft.font.plainSubstrByWidth(key.getTranslatedKeyMessage().getString(), quickIcon + 4);
            graphics.text(minecraft.font, label, x + (quickIcon - minecraft.font.width(label)) / 2, labelY,
                    0xFFE7E0CE, true);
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
        int drawnSize = Math.min(QUICK_ICON, iconSize - (framed ? 8 : 0));
        int drawnOffset = (iconSize - drawnSize) / 2;
        int effectX = x + drawnOffset;
        int drawnY = effectY + drawnOffset;
        if (framed) graphics.blitSprite(RenderPipelines.GUI_TEXTURED, READY_FRAME, x, effectY, iconSize, iconSize);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, effect.icon(), effectX, drawnY, drawnSize, drawnSize);
        long remaining = data.cooldownUntil(ids.get(1)) - Minecraft.getInstance().level.getGameTime();
        int cooldown = SpellGrammar.cooldown(spell);
        if (data.burntOut()) {
            // The burn-out: nothing can be cast, so every Effect is crossed out.
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, BURNT_OUT, effectX, drawnY, drawnSize, drawnSize);
        } else if (remaining > 0 && cooldown > 0) {
            Identifier cooldownSprite = sprite("spell_state/cooldown_" + Math.clamp(
                    (int) (COOLDOWN_FRAMES * remaining / cooldown), 0, COOLDOWN_FRAMES - 1));
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, cooldownSprite, effectX, drawnY, drawnSize, drawnSize);
        } else if (lowVril) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, NO_VRIL, effectX, drawnY, drawnSize, drawnSize);
        }
        for (int i = 2; i < spell.size(); i++) {
            int modifierSize = Math.min(QUICK_ICON, iconSize);
            int modifierY = drawnY - (i - 1) * (modifierSize + 2);
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, spell.get(i).icon(),
                x + (iconSize - modifierSize) / 2, modifierY, modifierSize, modifierSize);
        }
    }

    private static final Identifier SHADOWSTEP_OVERLAY =
            Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "textures/misc/shadowstep_overlay.png");

    /** Shadowstep: the screen's edges sink into shadow while it lasts, fading out over its last half second. */
    static void renderShadowstepOverlay(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui) return;
        var step = minecraft.player.getEffect(AgarthaMagic.SHADOWSTEP);
        if (step == null) return;
        float fade = Math.clamp((step.getDuration() - delta.getGameTimeDeltaPartialTick(false)) / 10F, 0F, 1F);
        float flicker = 0.06F * (float) Math.sin((minecraft.player.tickCount + delta.getGameTimeDeltaPartialTick(false)) * 0.9F);
        int alpha = Math.round(255 * Math.clamp(0.85F * fade + flicker, 0F, 1F));
        if (alpha <= 0) return;
        int w = graphics.guiWidth(), h = graphics.guiHeight();
        graphics.blit(RenderPipelines.GUI_TEXTURED, SHADOWSTEP_OVERLAY, 0, 0, 0, 0, w, h, 256, 256, 256, 256,
                (alpha << 24) | 0xFFFFFF);
    }

    static void renderCorruptionOverlay(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui || !AgarthaConfig.corruptionEffects()
                || !minecraft.player.hasEffect(AgarthaMagic.CORRUPTION_TOUCHED)) {
            return;
        }
        VrilData data = data(minecraft.player);
        float corruption = data.corruption();
        // Each stage has its own, darker veil (the burn-out the darkest); within a stage it deepens
        // toward the next, with a slow breathing pulse.
        int stage = data.burntOut() ? 4 : data.stage();
        Identifier overlay = OVERLAYS[Math.clamp(stage - 1, 0, OVERLAYS.length - 1)];
        float from = stage <= 1 ? VrilBalance.TOUCHED : stage == 2 ? VrilBalance.MARKED : VrilBalance.HOLLOWING;
        float strength = stage >= 4 ? 1F : Math.clamp((corruption - from) / 0.25F, 0F, 1F);
        // A slow breath, about 5 seconds a cycle, swinging the veil's strength by a third either way.
        float pulse = 0.2F * (float) Math.sin((minecraft.player.tickCount + delta.getGameTimeDeltaPartialTick(false)) * 0.063F);
        int alpha = Math.round(255 * Math.clamp(0.5F + 0.3F * strength + pulse, 0.15F, 1F));
        int w = graphics.guiWidth(), h = graphics.guiHeight();
        graphics.blit(RenderPipelines.GUI_TEXTURED, overlay, 0, 0, 0, 0, w, h, 256, 256, 256, 256,
                (alpha << 24) | 0xFFFFFF);
    }
}
