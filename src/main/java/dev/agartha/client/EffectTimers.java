package dev.agartha.client;

import com.google.common.collect.Ordering;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.neoforged.neoforge.client.extensions.common.IClientMobEffectExtensions;

/** A small time-left label on each status-effect icon in the top-right of the HUD (vanilla shows
 *  the time only in the inventory). Follows vanilla's layout: beneficial effects in the top row,
 *  harmful ones in the row below, 25 pixels apart from the right edge. Effects with no end show no
 *  label.
 */
public final class EffectTimers {
    private static final float SCALE = 0.5F;

    public static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null || minecraft.level == null || minecraft.options.hideGui) return;
        var effects = player.getActiveEffects();
        if (effects.isEmpty() || minecraft.screen instanceof net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen<?> inventory
                && inventory.canSeeEffects()) return;
        float tickRate = minecraft.level.tickRateManager().tickrate();
        int beneficial = 0, harmful = 0;
        for (MobEffectInstance effect : Ordering.natural().reverse().sortedCopy(effects)) {
            if (!IClientMobEffectExtensions.of(effect).isVisibleInGui(effect) || !effect.showIcon()) continue;
            int x = graphics.guiWidth(), y = 1 + (minecraft.isDemo() ? 15 : 0);
            if (effect.getEffect().value().isBeneficial()) {
                x -= 25 * ++beneficial;
            } else {
                x -= 25 * ++harmful;
                y += 26;
            }
            // Agartha's own effects show their time at the bottom, beside the cooldowns (VrilHud).
            if (effect.isInfiniteDuration() || spellEffect(effect)) continue;
            Component time = MobEffectUtil.formatDuration(effect, 1.0F, tickRate);
            float width = minecraft.font.width(time) * SCALE;
            graphics.pose().pushPose();
            graphics.pose().translate(x + (24 - width) / 2F, y + 19.5F, 0.0);
            graphics.pose().scale(SCALE, SCALE, 1.0F);
            graphics.drawString(minecraft.font, time, 0, 0, effect.endsWithin(200) ? 0xFFFF8080 : 0xFFFFFFFF, true);
            graphics.pose().popPose();
        }
    }

    /** An Agartha effect (a spell's or a brew's): its timer sits at the bottom of the screen, beside
     *  the spell cooldowns, not on its top-right icon. */
    public static boolean spellEffect(MobEffectInstance effect) {
        return effect.getEffect().unwrapKey()
                .map(k -> k.location().getNamespace().equals(dev.agartha.Agartha.MOD_ID)).orElse(false);
    }

    private EffectTimers() {
    }
}
