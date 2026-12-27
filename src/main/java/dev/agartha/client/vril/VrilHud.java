package dev.agartha.client.vril;

import dev.agartha.Agartha;
import dev.agartha.config.AgarthaConfig;
import dev.agartha.crossing.AgarthaAttachments;
import dev.agartha.item.VrilFocusItem;
import dev.agartha.registry.AgarthaMagic;
import dev.agartha.vril.Glyph;
import dev.agartha.vril.SpellGrammar;
import dev.agartha.vril.Spells;
import dev.agartha.vril.VrilBalance;
import dev.agartha.vril.VrilData;
import dev.agartha.vril.VrilPath;
import dev.agartha.vril.VrilRegistries;
import java.lang.ref.WeakReference;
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
import net.minecraft.world.item.ItemStack;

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
    /** A red cross over the Effect of an unavailable spell. */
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
        shownEffects.clear();
        int effectY = graphics.guiHeight() - 21;
        // Vanilla draws the off-hand slot (29 wide) beside the hotbar when the off hand holds
        // something: on the left for right-handed players, on the right otherwise. Step around it.
        boolean offhand = !player.getOffhandItem().isEmpty();
        boolean offhandLeft = player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT;
        int leftShift = offhand && offhandLeft ? OFFHAND_SLOT : 0;
        int rightShift = offhand && !offhandLeft ? OFFHAND_SLOT : 0;
        int quickX = graphics.guiWidth() / 2 + 91 + 4 + rightShift;
        // Use the same framed slot for the prepared spell, left click and every quick cast.
        // Fit five quick-cast slots into the space to the right of the hotbar at narrow GUI scales.
        int quickIcon = Math.min(SLOT, Math.max(12, (graphics.guiWidth() - quickX - 4) / 5));
        int quickGap = Math.min(1, Math.max(0, (graphics.guiWidth() - quickX - 4 - quickIcon * 5) / 4));
        int quickStride = quickIcon + quickGap;
        int preparedX = graphics.guiWidth() / 2 - 91 - SLOT - 6 - leftShift;
        // A two-handed weapon's special move takes the first slot left of the hotbar; spells step past it.
        if (drawWeaponAbility(graphics, player, preparedX, effectY, delta)) preparedX -= SLOT + 4;
        // Riding one's Vril Steed: its form's move, on the Agartha Action key.
        if (drawSteedAbility(graphics, player, data, preparedX, effectY)) preparedX -= SLOT + 4;
        leftSpellEdge = preparedX;
        if (registry.isEmpty()) return;
        VrilFocusItem.Kind heldFocus = VrilFocusItem.held(player);
        boolean holdingFocus = heldFocus != null;
        if (lastFocusPlayer.get() != player) {
            lastFocusPlayer = new WeakReference<>(player);
            lastHeldFocus = VrilFocusItem.Kind.STAFF;
        }
        if (holdingFocus) lastHeldFocus = heldFocus;
        long gameTime = minecraft.level.getGameTime();
        var preparedIds = data.prepared(VrilFocusItem.slotKind(player));
        boolean preparedCooling = preparedIds.size() >= 2
                && data.cooldownUntil(preparedIds.get(1)) > gameTime;
        List<Glyph> prepared = holdingFocus || preparedCooling ? resolveSpell(preparedIds, registry.get()) : List.of();
        if (prepared.size() >= 2) {
            boolean lowVril = !player.getAbilities().instabuild
                    && data.vril() + 1.0E-4F < SpellGrammar.cost(prepared,
                            dev.agartha.client.LeylineClearing.strength());
            int inputBottom = drawSpellStack(graphics, data, preparedIds, prepared, preparedX, effectY, SLOT, lowVril);
            if (holdingFocus) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, RIGHT_CLICK,
                        preparedX + (SLOT - RIGHT_CLICK_WIDTH) / 2,
                        inputBottom - RIGHT_CLICK_HEIGHT,
                        RIGHT_CLICK_WIDTH, RIGHT_CLICK_HEIGHT);
            }
        }

        drawSignature(graphics, minecraft, player, data, heldFocus, preparedX, effectY, gameTime);

        // A focus in either hand shows its own saved spells; with none, an equipped Gauntlet (either
        // hand or Curios) shows its three spells, which the first three quick-cast keys then cast.
        // Saved spell 1 is cast by left click, shown just left of the prepared spell; 2-6 by quick-cast keys.
        boolean lessonWithoutHeldFocus = !holdingFocus && VrilFocusItem.inHotbar(player)
                && dev.agartha.client.dream.DreamClient.lessonGlyphs() != null;
        boolean gauntlet = !holdingFocus && !lessonWithoutHeldFocus
                && dev.agartha.item.VrilGauntletItem.worn(player) != null;
        boolean showInputs = holdingFocus || lessonWithoutHeldFocus || gauntlet;
        VrilFocusItem.Kind slotFocus = lessonWithoutHeldFocus ? VrilFocusItem.Kind.STAFF : lastHeldFocus;
        int shown = gauntlet ? VrilBalance.GAUNTLET_LOADOUT : VrilData.SPELL_SLOTS;
        for (int i = 0; i < shown; i++) {
            List<Identifier> ids = gauntlet ? data.gauntletSpell(i) : data.slot(slotFocus, i);
            if (ids.size() < 2) continue;
            if (!showInputs && data.cooldownUntil(ids.get(1)) <= gameTime) continue;
            List<Glyph> quickCast = resolveSpell(ids, registry.get());
            if (quickCast.size() < 2) continue;
            boolean leftClick = !gauntlet && i == 0;
            int x = leftClick ? preparedX - quickIcon - 4 : quickX + (gauntlet ? i : i - 1) * quickStride;
            if (leftClick) leftSpellEdge = x;
            boolean lowVril = !player.getAbilities().instabuild
                    && data.vril() + 1.0E-4F < SpellGrammar.cost(quickCast,
                            dev.agartha.client.LeylineClearing.strength());
            int inputBottom = drawSpellStack(graphics, data, ids, quickCast, x, effectY, quickIcon, lowVril);
            if (!showInputs) continue;
            // The quick-cast key's own name, clipped to the icon; nothing while it is unbound.
            net.minecraft.client.KeyMapping key = leftClick ? null : VrilClient.QUICK_CAST[gauntlet ? i : i - 1];
            if (key != null && !key.isUnbound()) {
                String label = minecraft.font.plainSubstrByWidth(key.getTranslatedKeyMessage().getString(), quickIcon - 1);
                graphics.text(minecraft.font, label, x + (quickIcon - minecraft.font.width(label)) / 2, inputBottom - minecraft.font.lineHeight - 1,
                        0xFFE7E0CE, true);
            }
            if (leftClick) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, LEFT_CLICK,
                        x + (quickIcon - LEFT_CLICK_WIDTH) / 2, inputBottom - LEFT_CLICK_HEIGHT,
                        LEFT_CLICK_WIDTH, LEFT_CLICK_HEIGHT);
            }
        }
    }

    /** Agartha's own effects (spells, brews) with time left, as a row of icons beside the cooldowns:
     *  left of the mouse spell slots, outward from the hotbar, soonest to end nearest. Each shows its
     *  time left above it; the last 10 seconds turn red. Effects with no end are left out. */
    static void renderSpellEffects(GuiGraphicsExtractor graphics, DeltaTracker delta) {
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
        int right = leftSpellEdge - 4;
        int iconY = graphics.guiHeight() - 21 + (SLOT - EFFECT_ICON) / 2;
        float tickRate = minecraft.level.tickRateManager().tickrate();
        for (var effect : effects) {
            String time = net.minecraft.world.effect.MobEffectUtil.formatDuration(effect, 1.0F, tickRate).getString();
            int textWidth = minecraft.font.width(time);
            int width = Math.max(EFFECT_ICON, textWidth + 1);
            int left = right - width;
            if (left < 2) break;
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED,
                    net.minecraft.client.gui.Gui.getMobEffectSprite(effect.getEffect()),
                    left + (width - EFFECT_ICON) / 2, iconY, EFFECT_ICON, EFFECT_ICON);
            graphics.text(minecraft.font, time, left + (width - textWidth) / 2,
                    iconY - minecraft.font.lineHeight - 3, effect.endsWithin(200) ? 0xFFFF8080 : 0xFFE7E0CE, true);
            right = left - 4;
        }
    }

    private static final int EFFECT_ICON = 16;
    /** Left edge reserved by renderPreparedSpell before the effect row is drawn. */
    private static int leftSpellEdge;

    /** Keep showing the previous focus's cooldowns after it is put away. */
    private static WeakReference<LocalPlayer> lastFocusPlayer = new WeakReference<>(null);
    private static VrilFocusItem.Kind lastHeldFocus = VrilFocusItem.Kind.STAFF;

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

    /** Left click (with a focus in the main hand) casts saved spell 1. */
    /** The held focus's signature (FocusSignatures), as a small mark on the prepared spell's slot:
     *  "R" rooted, the Rod's charges, "W" a weave ready, "O" Overcast ready, "!" a Reflex open. */
    private static void drawSignature(GuiGraphicsExtractor graphics, Minecraft minecraft, net.minecraft.world.entity.player.Player player,
                                      dev.agartha.vril.VrilData data, VrilFocusItem.Kind held, int x, int y, long now) {
        var s = data.signature();
        VrilFocusItem.Kind kind = held != null ? held
                : dev.agartha.item.VrilGauntletItem.worn(player) != null ? VrilFocusItem.Kind.GAUNTLET : null;
        if (kind == null) return;
        String mark;
        int color;
        switch (kind) {
            case STAFF -> { mark = s.rooted() ? "R" : null; color = 0xFF8FE36B; }
            case ROD -> { int n = s.charges(now); mark = n > 0 ? Integer.toString(n) : null; color = 0xFF7FD8FF; }
            case MOONGLASS -> { mark = s.weaveReady(now) ? "W" : null; color = 0xFFC9B8FF; }
            case BONE -> { mark = s.overcastReady(now) ? "O" : null; color = 0xFFE07A7A; }
            case GAUNTLET -> { mark = s.reflexOpen(now) ? "!" : null; color = 0xFFFFD25A; }
            default -> { mark = null; color = 0; }
        }
        if (mark == null) return;
        graphics.text(minecraft.font, mark, x + SLOT - minecraft.font.width(mark), y + SLOT - minecraft.font.lineHeight + 1, color, true);
    }

    private static final Identifier LEFT_CLICK = sprite("hud/left_click");
    private static final int LEFT_CLICK_WIDTH = 7;
    private static final int LEFT_CLICK_HEIGHT = 10;
    private static final Identifier RIGHT_CLICK = sprite("hud/right_click");
    private static final int RIGHT_CLICK_WIDTH = 7;
    private static final int RIGHT_CLICK_HEIGHT = LEFT_CLICK_HEIGHT;

    private static final int STACK_GAP = 2;
    private static final float COOLDOWN_SCALE = 0.75F;

    /** Draws the glyph stack and timers, then returns the bottom edge available for the input marker. */
    private static int drawSpellStack(GuiGraphicsExtractor graphics, VrilData data, List<Identifier> ids,
            List<Glyph> spell, int x, int effectY, int iconSize, boolean lowVril) {
        Glyph effect = spell.get(1);
        int drawnSize = Math.min(QUICK_ICON, iconSize - 8);
        int drawnOffset = (iconSize - drawnSize) / 2;
        int effectX = x + drawnOffset;
        int drawnY = effectY + drawnOffset;
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, READY_FRAME, x, effectY, iconSize, iconSize);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, effect.icon(), effectX, drawnY, drawnSize, drawnSize);
        long remaining = data.cooldownUntil(ids.get(1)) - Minecraft.getInstance().level.getGameTime();
        int cooldown = SpellGrammar.cooldown(spell);
        var lessonGlyphs = dev.agartha.client.dream.DreamClient.lessonGlyphs();
        boolean pathLocked = lessonGlyphs != null
                ? ids.size() != 2 || !lessonGlyphs.contains(ids.get(0).getPath()) || !lessonGlyphs.contains(ids.get(1).getPath())
                : spell.stream().anyMatch(glyph -> !Spells.usable(data, glyph));
        boolean unavailable = pathLocked || data.burntOut() && !Minecraft.getInstance().player.getAbilities().instabuild;
        if (unavailable) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, BURNT_OUT, effectX, drawnY, drawnSize, drawnSize);
        } else if (remaining > 0 && cooldown > 0) {
            Identifier cooldownSprite = sprite("spell_state/cooldown_" + Math.clamp(
                    (int) (COOLDOWN_FRAMES * remaining / cooldown), 0, COOLDOWN_FRAMES - 1));
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, cooldownSprite, effectX, drawnY, drawnSize, drawnSize);
        } else if (lowVril) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, NO_VRIL, effectX, drawnY, drawnSize, drawnSize);
        }
        int modifierSize = Math.min(QUICK_ICON, iconSize);
        int top = effectY;
        for (int i = 2; i < spell.size(); i++) {
            int modifierY = drawnY - (i - 1) * (modifierSize + 2);
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, spell.get(i).icon(),
                x + (iconSize - modifierSize) / 2, modifierY, modifierSize, modifierSize);
            top = Math.min(top, modifierY);
        }
        var font = Minecraft.getInstance().font;
        if (!unavailable && remaining > 0 && cooldown > 0) {
            // The seconds left, on the Effect icon itself: whole seconds, a tenth under ten.
            float seconds = remaining / 20F;
            String text = seconds < 10F ? String.format(java.util.Locale.ROOT, "%.1f", seconds)
                    : Integer.toString((int) Math.ceil(seconds));
            smallText(graphics, font, text, effectX + drawnSize / 2F,
                    drawnY + (drawnSize - font.lineHeight * COOLDOWN_SCALE) / 2F + 1, 0xFFFFFFFF, COOLDOWN_SCALE);
        }
        // While the spell's own effect lasts on the player, its time left sits directly above the stack.
        var active = activeEffect(ids.get(1));
        if (active != null) {
            shownEffects.add(active.getEffect());
            int ticks = active.getDuration();
            int seconds = (ticks + 19) / 20;
            String text = seconds < 60 ? seconds + "s" : seconds / 60 + ":" + String.format(java.util.Locale.ROOT, "%02d", seconds % 60);
            int timerY = top - STACK_GAP - (int) Math.ceil((font.lineHeight + 1) * COOLDOWN_SCALE);
            float scale = Math.min(COOLDOWN_SCALE, (float) iconSize / (font.width(text) + 1));
            smallText(graphics, font, text, x + iconSize / 2F, timerY,
                    active.endsWithin(200) ? 0xFFFF8080 : 0xFF9FF0B4, scale);
            top = timerY;
        }
        return top - STACK_GAP;
    }

    private static final String[] STEED_ABILITIES = {"charge", "roar", "dive"};

    /** The ridden steed's move: its icon, the shared steed cooldown over it, and the key that does it. */
    private static boolean drawSteedAbility(GuiGraphicsExtractor graphics, LocalPlayer player, VrilData data, int x, int y) {
        if (!(player.getVehicle() instanceof dev.agartha.entity.VrilSteed steed)) return false;
        int form = Math.clamp(steed.form(), 0, STEED_ABILITIES.length - 1);
        int drawnSize = Math.min(QUICK_ICON, SLOT - 8);
        int iconX = x + (SLOT - drawnSize) / 2, iconY = y + (SLOT - drawnSize) / 2;
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, READY_FRAME, x, y, SLOT, SLOT);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite("steed_ability/" + STEED_ABILITIES[form]),
                iconX, iconY, drawnSize, drawnSize);
        long remaining = data.cooldownUntil(dev.agartha.entity.VrilSteed.ABILITY) - Minecraft.getInstance().level.getGameTime();
        int cooldown = dev.agartha.vril.VrilBalance.STEED_ABILITY_COOLDOWN[form];
        var font = Minecraft.getInstance().font;
        if (remaining > 0 && cooldown > 0) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite("spell_state/cooldown_" + Math.clamp(
                    (int) (COOLDOWN_FRAMES * remaining / cooldown), 0, COOLDOWN_FRAMES - 1)), iconX, iconY, drawnSize, drawnSize);
            float seconds = remaining / 20F;
            String text = seconds < 10F ? String.format(java.util.Locale.ROOT, "%.1f", seconds)
                    : Integer.toString((int) Math.ceil(seconds));
            smallText(graphics, font, text, iconX + drawnSize / 2F,
                    iconY + (drawnSize - font.lineHeight * COOLDOWN_SCALE) / 2F + 1, 0xFFFFFFFF, COOLDOWN_SCALE);
        } else if (!player.getAbilities().instabuild
                && data.vril() + 1.0E-4F < dev.agartha.vril.VrilBalance.STEED_ABILITY_COST[form]) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, NO_VRIL, iconX, iconY, drawnSize, drawnSize);
        }
        var key = VrilClient.ACTION;
        if (!key.isUnbound()) {
            String label = font.plainSubstrByWidth(key.getTranslatedKeyMessage().getString(), SLOT - 1);
            graphics.text(font, label, x + (SLOT - font.width(label)) / 2, y - STACK_GAP - font.lineHeight, 0xFFE7E0CE, true);
        }
        return true;
    }

    /** The held weapon's right-click move: its icon in a spell frame with the item cooldown over it. */
    private static boolean drawWeaponAbility(GuiGraphicsExtractor graphics, LocalPlayer player, int x, int y,
            DeltaTracker delta) {
        ItemStack held = player.getMainHandItem();
        var ability = dev.agartha.item.AbilityWeaponItem.ability(held);
        if (ability == null) return false;
        int drawnSize = Math.min(QUICK_ICON, SLOT - 8);
        int iconX = x + (SLOT - drawnSize) / 2, iconY = y + (SLOT - drawnSize) / 2;
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, READY_FRAME, x, y, SLOT, SLOT);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, ability.icon(), iconX, iconY, drawnSize, drawnSize);
        float left = player.getCooldowns().getCooldownPercent(held, delta.getGameTimeDeltaPartialTick(true));
        if (left > 0) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite("spell_state/cooldown_"
                    + Math.clamp((int) (COOLDOWN_FRAMES * left), 0, COOLDOWN_FRAMES - 1)), iconX, iconY, drawnSize, drawnSize);
            float seconds = left * ability.cooldown / 20F;
            String text = seconds < 10F ? String.format(java.util.Locale.ROOT, "%.1f", seconds)
                    : Integer.toString((int) Math.ceil(seconds));
            var font = Minecraft.getInstance().font;
            smallText(graphics, font, text, iconX + drawnSize / 2F,
                    iconY + (drawnSize - font.lineHeight * COOLDOWN_SCALE) / 2F + 1, 0xFFFFFFFF, COOLDOWN_SCALE);
        }
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, RIGHT_CLICK, x + (SLOT - RIGHT_CLICK_WIDTH) / 2,
                y - STACK_GAP - RIGHT_CLICK_HEIGHT, RIGHT_CLICK_WIDTH, RIGHT_CLICK_HEIGHT);
        return true;
    }

    private static void smallText(GuiGraphicsExtractor graphics, net.minecraft.client.gui.Font font, String text,
            float centreX, float y, int color, float scale) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(centreX - font.width(text) * scale / 2F, y);
        graphics.pose().scale(scale, scale);
        graphics.text(font, text, 0, 0, color, true);
        graphics.pose().popMatrix();
    }

    /** Effects whose time left is already drawn above a spell this frame; the effect row skips them. */
    private static final java.util.Set<net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>> shownEffects =
            new java.util.HashSet<>();

    /** The status effect an Effect glyph puts on its caster (Light's glow, Heal's Mending, otherwise the
     *  effect named like the glyph), if the player has it now with a running time. */
    private static net.minecraft.world.effect.@org.jspecify.annotations.Nullable MobEffectInstance activeEffect(Identifier glyph) {
        String path = switch (glyph.getPath()) {
            case "light" -> "lantern_glow";
            case "heal" -> "mending";
            default -> glyph.getPath();
        };
        var holder = net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT
                .get(Identifier.fromNamespaceAndPath(glyph.getNamespace(), path));
        if (holder.isEmpty()) return null;
        var effect = Minecraft.getInstance().player.getEffect(holder.get());
        return effect == null || effect.isInfiniteDuration() ? null : effect;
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
