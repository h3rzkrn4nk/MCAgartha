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
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * Vril HUD (design §6): the Vril meter and, once corrupted, the corruption meter, stacked above
 * the right-hand survival bars; the prepared spell's glyphs beside the hotbar with a cooldown
 * sweep; and the faint corruption overlay while Touched.
 */
final class VrilHud {
    private static final ResourceLocation VRIL_BACKGROUND = sprite("hud/vril_meter_background");
    private static final ResourceLocation VRIL_PROGRESS = sprite("hud/vril_meter_progress");
    private static final ResourceLocation CORRUPTION_BACKGROUND = sprite("hud/corruption_meter_background");
    private static final ResourceLocation CORRUPTION_PROGRESS = sprite("hud/corruption_meter_progress");
    private static final ResourceLocation READY_FRAME = sprite("spell_state/ready_frame");
    private static final ResourceLocation NO_VRIL = sprite("spell_state/no_vril");
    /** A red cross over each Effect while the Vril is burnt out. */
    private static final ResourceLocation BURNT_OUT = sprite("spell_state/burnt_out");
    /** The screen-edge veil by stage: Touched, Marked, Hollowing and Hollowed. ({@code corruption_overlay_1}
     *  is too faint to read at any alpha.) */
    private static final ResourceLocation[] OVERLAYS = {
            ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "textures/misc/corruption_overlay_2.png"),
            ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "textures/misc/corruption_overlay_3.png"),
            ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "textures/misc/corruption_overlay_4.png")};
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

    private static ResourceLocation sprite(String path) {
        return ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, path);
    }

    private static VrilData data(LocalPlayer player) {
        return player.getData(AgarthaAttachments.VRIL);
    }

    private static boolean hidden(Minecraft minecraft) {
        return minecraft.options.hideGui || minecraft.player == null || minecraft.player.isSpectator();
    }

    static void renderMeters(GuiGraphics graphics, DeltaTracker delta) {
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
    private static void meterLabel(GuiGraphics graphics, Minecraft minecraft, String label, int x, int y, int color) {
        float width = minecraft.font.width(label) * METER_TEXT_SCALE;
        graphics.pose().pushPose();
        graphics.pose().translate(x + (METER_WIDTH - width) / 2F, y + (METER_HEIGHT - 7 * METER_TEXT_SCALE) / 2F, 0.0);
        graphics.pose().scale(METER_TEXT_SCALE, METER_TEXT_SCALE, 1.0F);
        graphics.drawString(minecraft.font, label, 0, 0, color, true);
        graphics.pose().popPose();
    }

    private static void meter(GuiGraphics graphics, ResourceLocation background, ResourceLocation progress,
            int x, int y, float fraction) {
        graphics.blitSprite(background, x, y, METER_WIDTH, METER_HEIGHT);
        int filled = Math.round(METER_WIDTH * Math.clamp(fraction, 0F, 1F));
        if (filled > 0) {
            graphics.blitSprite(progress, METER_WIDTH, METER_HEIGHT, 0, 0,
                    x, y, filled, METER_HEIGHT);
        }
    }

    static void renderPreparedSpell(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (hidden(minecraft) || minecraft.level == null) return;
        LocalPlayer player = minecraft.player;
        VrilData data = data(player);
        Optional<Registry<Glyph>> registry = minecraft.level.registryAccess().registry(VrilRegistries.GLYPH);
        shownEffects.clear();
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
        int preparedX = graphics.guiWidth() / 2 - 91 - SLOT - 6 - leftShift;
        if (prepared.size() >= 2) {
            boolean lowVril = !player.getAbilities().instabuild
                    && data.vril() + 1.0E-4F < SpellGrammar.cost(prepared,
                            dev.agartha.client.LeylineClearing.strength());
            int preparedStackTop = spellStackTop(effectY, SLOT, prepared.size(), true);
            boolean preparedTimed = drawSpellStack(graphics, data, data.prepared(), preparedX, effectY, SLOT, prepared, true, lowVril);
            int preparedLabelY = preparedStackTop - (preparedTimed ? COOLDOWN_LINE : 0);
            // Right click (with a focus in the main hand) casts the prepared spell.
            graphics.blitSprite(RIGHT_CLICK,
                    preparedX + (SLOT - RIGHT_CLICK_WIDTH) / 2, preparedLabelY + KEY_LINE - RIGHT_CLICK_HEIGHT - 1,
                    RIGHT_CLICK_WIDTH, RIGHT_CLICK_HEIGHT);
        }

        int quickEffectY = effectY + 6;
        // A focus in either hand shows its own saved spells; with none, an equipped Gauntlet (either
        // hand or Curios) shows its three spells, which the first three quick-cast keys then cast.
        // Saved spell 1 is cast by left click, shown just left of the prepared spell; 2-6 by the
        // quick-cast keys, right of the hotbar.
        boolean gauntlet = dev.agartha.item.VrilFocusItem.held(player) == null
                && dev.agartha.item.VrilGauntletItem.worn(player) != null;
        int shown = gauntlet ? VrilBalance.GAUNTLET_LOADOUT : VrilData.SPELL_SLOTS;
        for (int i = 0; i < shown; i++) {
            // The held focus's own saved spells (a Spiritwood Staff's when none is held), or the Gauntlet's.
            List<ResourceLocation> ids = gauntlet ? data.gauntletSpell(i) : data.slot(dev.agartha.item.VrilFocusItem.slotKind(player), i);
            List<Glyph> quickCast = resolveSpell(ids, registry.get());
            if (quickCast.size() < 2) continue;
            boolean leftClick = !gauntlet && i == 0;
            // The left-click slot sits just left of the prepared spell, at its height; the rest stay
            // right of the hotbar, shifted left one so Quick Cast 2 takes Quick Cast 1's old spot.
            int x = leftClick ? preparedX - quickIcon : quickX + (i - 1) * quickIcon;
            int y = leftClick ? effectY : quickEffectY;
            int stackTop = spellStackTop(y, quickIcon, quickCast.size(), false);
            boolean timed = drawSpellStack(graphics, data, ids, x, y, quickIcon, quickCast, false, false);
            // The key label sits on top of the stack; an active effect's time takes that place and lifts it a line.
            int labelY = stackTop - (timed ? COOLDOWN_LINE : 0);
            // The quick-cast key's own name, clipped to the icon; nothing while it is unbound.
            net.minecraft.client.KeyMapping key = leftClick ? null : VrilClient.QUICK_CAST[gauntlet ? i : i - 1];
            if (key != null && !key.isUnbound()) {
                String label = minecraft.font.plainSubstrByWidth(key.getTranslatedKeyMessage().getString(), quickIcon + 4);
                graphics.drawString(minecraft.font, label, x + (quickIcon - minecraft.font.width(label)) / 2, labelY,
                        0xFFE7E0CE, true);
            }
            if (leftClick) {
                graphics.blitSprite(LEFT_CLICK,
                        x + (quickIcon - LEFT_CLICK_WIDTH) / 2, labelY + KEY_LINE - LEFT_CLICK_HEIGHT - 1,
                        LEFT_CLICK_WIDTH, LEFT_CLICK_HEIGHT);
            }
        }
    }

    /** Agartha's own effects (spells, brews) with time left, as a row of icons beside the cooldowns:
     *  left of the prepared spell, outward from the hotbar, soonest to end nearest. Each shows its
     *  time left above it; the last 10 seconds turn red. Effects with no end are left out. */
    static void renderSpellEffects(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (hidden(minecraft) || minecraft.level == null) return;
        LocalPlayer player = minecraft.player;
        List<net.minecraft.world.effect.MobEffectInstance> effects = new ArrayList<>();
        for (var effect : player.getActiveEffects()) {
            if (dev.agartha.client.EffectTimers.spellEffect(effect) && !effect.isInfiniteDuration() && effect.showIcon()
                    && !shownEffects.contains(effect.getEffect())) effects.add(effect);
        }
        if (effects.isEmpty()) return;
        effects.sort(java.util.Comparator.comparingInt(net.minecraft.world.effect.MobEffectInstance::getDuration));
        boolean offhand = !player.getOffhandItem().isEmpty();
        boolean offhandLeft = player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT;
        int right = graphics.guiWidth() / 2 - 91 - SLOT - 6 - (offhand && offhandLeft ? OFFHAND_SLOT : 0) - 4;
        int iconY = graphics.guiHeight() - 21 + (SLOT - EFFECT_ICON) / 2;
        float tickRate = minecraft.level.tickRateManager().tickrate();
        for (int i = 0; i < effects.size(); i++) {
            var effect = effects.get(i);
            int x = right - (i + 1) * EFFECT_STEP;
            if (x < 2) break;
            graphics.blit(x, iconY, 0, EFFECT_ICON, EFFECT_ICON, minecraft.getMobEffectTextures().get(effect.getEffect()));
            String time = net.minecraft.world.effect.MobEffectUtil.formatDuration(effect, 1.0F, tickRate).getString();
            graphics.drawString(minecraft.font, time, x + (EFFECT_ICON - minecraft.font.width(time)) / 2, iconY - 10,
                    effect.endsWithin(200) ? 0xFFFF8080 : 0xFFE7E0CE, true);
        }
    }

    private static final int EFFECT_ICON = 16, EFFECT_STEP = 24;

    private static List<Glyph> resolveSpell(List<ResourceLocation> ids, Registry<Glyph> registry) {
        if (ids.size() < 2) return List.of();
        List<Glyph> spell = new ArrayList<>(ids.size());
        for (ResourceLocation id : ids) {
            Glyph glyph = registry.get(id);
            if (glyph == null) return List.of();
            spell.add(glyph);
        }
        return spell;
    }

    /** Left click (with a focus in the main hand) casts saved spell 1. */
    private static final ResourceLocation LEFT_CLICK = sprite("hud/left_click");
    private static final int LEFT_CLICK_WIDTH = 7;
    private static final int LEFT_CLICK_HEIGHT = 10;
    /** Right click (with a focus in the main hand) casts the prepared spell. */
    private static final ResourceLocation RIGHT_CLICK = sprite("hud/right_click");
    private static final int RIGHT_CLICK_WIDTH = 7;
    private static final int RIGHT_CLICK_HEIGHT = LEFT_CLICK_HEIGHT;
    /** Height of a quick-cast key label. */
    private static final int KEY_LINE = 9;

    /** Height of the active-effect time drawn directly above a spell. */
    private static final int COOLDOWN_LINE = 8;
    private static final float COOLDOWN_SCALE = 0.75F;

    /** Draws one spell (its Effect, with its Modifiers stacked above): while it cools down the seconds
     *  left sit on the Effect icon; while its effect lasts on the player, that time sits directly above
     *  the stack. Returns whether that line above was drawn. */
    private static int spellStackTop(int effectY, int iconSize, int glyphCount, boolean framed) {
        int drawnSize = Math.min(QUICK_ICON, iconSize - (framed ? 8 : 0));
        int drawnOffset = (iconSize - drawnSize) / 2;
        int top = framed ? effectY : effectY + drawnOffset;
        int modifierSize = Math.min(QUICK_ICON, iconSize);
        for (int i = 2; i < glyphCount; i++) {
            top = Math.min(top, effectY + drawnOffset - (i - 1) * (modifierSize + 2));
        }
        return top + 1;
    }

    private static boolean drawSpellStack(GuiGraphics graphics, VrilData data, List<ResourceLocation> ids,
            int x, int effectY, int iconSize, List<Glyph> spell, boolean framed, boolean lowVril) {
        Glyph effect = spell.get(1);
        int drawnSize = Math.min(QUICK_ICON, iconSize - (framed ? 8 : 0));
        int drawnOffset = (iconSize - drawnSize) / 2;
        int effectX = x + drawnOffset;
        int drawnY = effectY + drawnOffset;
        if (framed) graphics.blitSprite(READY_FRAME, x, effectY, iconSize, iconSize);
        graphics.blitSprite(effect.icon(), effectX, drawnY, drawnSize, drawnSize);
        long remaining = data.cooldownUntil(ids.get(1)) - Minecraft.getInstance().level.getGameTime();
        int cooldown = SpellGrammar.cooldown(spell);
        if (data.burntOut()) {
            // The burn-out: nothing can be cast, so every Effect is crossed out.
            graphics.blitSprite(BURNT_OUT, effectX, drawnY, drawnSize, drawnSize);
        } else if (remaining > 0 && cooldown > 0) {
            ResourceLocation cooldownSprite = sprite("spell_state/cooldown_" + Math.clamp(
                    (int) (COOLDOWN_FRAMES * remaining / cooldown), 0, COOLDOWN_FRAMES - 1));
            graphics.blitSprite(cooldownSprite, effectX, drawnY, drawnSize, drawnSize);
        } else if (lowVril) {
            graphics.blitSprite(NO_VRIL, effectX, drawnY, drawnSize, drawnSize);
        }
        int modifierSize = Math.min(QUICK_ICON, iconSize);
        int top = framed ? effectY : drawnY;
        for (int i = 2; i < spell.size(); i++) {
            int modifierY = drawnY - (i - 1) * (modifierSize + 2);
            graphics.blitSprite(spell.get(i).icon(),
                x + (iconSize - modifierSize) / 2, modifierY, modifierSize, modifierSize);
            top = Math.min(top, modifierY);
        }
        var font = Minecraft.getInstance().font;
        if (!data.burntOut() && remaining > 0 && cooldown > 0) {
            // The seconds left, on the Effect icon itself: whole seconds, a tenth under ten.
            float seconds = remaining / 20F;
            String text = seconds < 10F ? String.format(java.util.Locale.ROOT, "%.1f", seconds)
                    : Integer.toString((int) Math.ceil(seconds));
            smallText(graphics, font, text, effectX + drawnSize / 2F,
                    drawnY + (drawnSize - font.lineHeight * COOLDOWN_SCALE) / 2F + 1, 0xFFFFFFFF);
        }
        // While the spell's own effect lasts on the player, its time left sits directly above the stack.
        var active = activeEffect(ids.get(1));
        if (active != null) {
            shownEffects.add(active.getEffect());
            int ticks = active.getDuration();
            int seconds = (ticks + 19) / 20;
            String text = seconds < 60 ? seconds + "s" : seconds / 60 + ":" + String.format(java.util.Locale.ROOT, "%02d", seconds % 60);
            smallText(graphics, font, text, x + iconSize / 2F, top - COOLDOWN_LINE + 1,
                    active.endsWithin(200) ? 0xFFFF8080 : 0xFF9FF0B4);
            return true;
        }
        return false;
    }

    private static void smallText(GuiGraphics graphics, net.minecraft.client.gui.Font font, String text,
            float centreX, float y, int color) {
        graphics.pose().pushPose();
        graphics.pose().translate(centreX - font.width(text) * COOLDOWN_SCALE / 2F, y, 0.0);
        graphics.pose().scale(COOLDOWN_SCALE, COOLDOWN_SCALE, 1.0F);
        graphics.drawString(font, text, 0, 0, color, true);
        graphics.pose().popPose();
    }

    /** Effects whose time left is already drawn above a spell this frame; the effect row skips them. */
    private static final java.util.Set<net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>> shownEffects =
            new java.util.HashSet<>();

    /** The status effect an Effect glyph puts on its caster (Light's glow, Heal's Mending, otherwise the
     *  effect named like the glyph), if the player has it now with a running time. */
    private static @javax.annotation.Nullable net.minecraft.world.effect.MobEffectInstance activeEffect(ResourceLocation glyph) {
        String path = switch (glyph.getPath()) {
            case "light" -> "lantern_glow";
            case "heal" -> "mending";
            default -> glyph.getPath();
        };
        var holder = net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.fromNamespaceAndPath(glyph.getNamespace(), path));
        if (holder.isEmpty()) return null;
        var effect = Minecraft.getInstance().player.getEffect(holder.get());
        return effect == null || effect.isInfiniteDuration() ? null : effect;
    }

    private static final ResourceLocation SHADOWSTEP_OVERLAY =
            ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "textures/misc/shadowstep_overlay.png");

    /** Shadowstep: the screen's edges sink into shadow while it lasts, fading out over its last half second. */
    static void renderShadowstepOverlay(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui) return;
        var step = minecraft.player.getEffect(AgarthaMagic.SHADOWSTEP);
        if (step == null) return;
        float fade = Math.clamp((step.getDuration() - delta.getGameTimeDeltaPartialTick(false)) / 10F, 0F, 1F);
        float flicker = 0.06F * (float) Math.sin((minecraft.player.tickCount + delta.getGameTimeDeltaPartialTick(false)) * 0.9F);
        int alpha = Math.round(255 * Math.clamp(0.85F * fade + flicker, 0F, 1F));
        if (alpha <= 0) return;
        drawOverlay(graphics, SHADOWSTEP_OVERLAY, alpha);
    }

    static void renderCorruptionOverlay(GuiGraphics graphics, DeltaTracker delta) {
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
        ResourceLocation overlay = OVERLAYS[Math.clamp(stage - 1, 0, OVERLAYS.length - 1)];
        float from = stage <= 1 ? VrilBalance.TOUCHED : stage == 2 ? VrilBalance.MARKED : VrilBalance.HOLLOWING;
        float strength = stage >= 4 ? 1F : Math.clamp((corruption - from) / 0.25F, 0F, 1F);
        // A slow breath, about 5 seconds a cycle, swinging the veil's strength by a third either way.
        float pulse = 0.2F * (float) Math.sin((minecraft.player.tickCount + delta.getGameTimeDeltaPartialTick(false)) * 0.063F);
        int alpha = Math.round(255 * Math.clamp(0.5F + 0.3F * strength + pulse, 0.15F, 1F));
        drawOverlay(graphics, overlay, alpha);
    }
    private static void drawOverlay(GuiGraphics graphics, ResourceLocation overlay, int alpha) {
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
        graphics.setColor(1F, 1F, 1F, alpha / 255F);
        try {
            graphics.blit(overlay, 0, 0, 0, 0, graphics.guiWidth(), graphics.guiHeight(), 256, 256, 256, 256);
        } finally {
            graphics.setColor(1F, 1F, 1F, 1F);
            com.mojang.blaze3d.systems.RenderSystem.disableBlend();
        }
    }
}
