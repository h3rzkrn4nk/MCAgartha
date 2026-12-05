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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;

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
    /** Stage one's screen-edge veil. ({@code corruption_overlay_1} is too faint to read at any alpha;
     *  3 and 4 are kept for the later stages.) */
    private static final ResourceLocation OVERLAY =
            ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "textures/misc/corruption_overlay_2.png");
    private static final int METER_WIDTH = 81;
    private static final int METER_HEIGHT = 9;
    private static final int COOLDOWN_FRAMES = 8;
    /** One framed glyph beside the hotbar: the 20-pixel ready frame around a 16-pixel icon. */
    private static final int SLOT = 20;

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
        }
        if (data.corruption() > 0F) {
            int y = graphics.guiHeight() - minecraft.gui.rightHeight;
            minecraft.gui.rightHeight += 10;
            // The meter spans the full 0..1 scale; the prototype stops short of its midpoint.
            meter(graphics, CORRUPTION_BACKGROUND, CORRUPTION_PROGRESS, x, y, data.corruption());
        }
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
        if (data.prepared().isEmpty()) return;
        Optional<Registry<Glyph>> registry = minecraft.level.registryAccess().registry(VrilRegistries.GLYPH);
        if (registry.isEmpty()) return;
        List<Glyph> spell = new ArrayList<>();
        for (ResourceLocation id : data.prepared()) {
            Glyph g = registry.get().get(id);
            if (g == null) return;
            spell.add(g);
        }
        int width = spell.size() * SLOT;
        // Opposite the offhand slot, which sits on the side away from the main arm.
        boolean right = player.getMainArm() == HumanoidArm.RIGHT;
        int x = right ? graphics.guiWidth() / 2 + 91 + 6 : graphics.guiWidth() / 2 - 91 - 6 - width;
        int y = graphics.guiHeight() - 21;
        long remaining = data.prepared().size() < 2 ? 0L
                : data.cooldownUntil(data.prepared().get(1)) - minecraft.level.getGameTime();
        int cooldown = SpellGrammar.cooldown(spell);
        ResourceLocation cooldownSprite = remaining > 0 && cooldown > 0
                ? sprite("spell_state/cooldown_" + Math.clamp((int) (COOLDOWN_FRAMES * remaining / cooldown), 0,
                        COOLDOWN_FRAMES - 1))
                : null;
        boolean lowVril = cooldownSprite == null && !player.getAbilities().instabuild
                && data.vril() + 1.0E-4F < SpellGrammar.cost(spell, dev.agartha.client.LeylineClearing.strength());
        for (int i = 0; i < spell.size(); i++) {
            int sx = x + i * SLOT;
            graphics.blitSprite(READY_FRAME, sx, y, SLOT, SLOT);
            graphics.blitSprite(spell.get(i).icon(), sx + 2, y + 2, 16, 16);
            if (cooldownSprite != null) {
                graphics.blitSprite(cooldownSprite, sx + 2, y + 2, 16, 16);
            }
        }
        if (lowVril) graphics.blitSprite(NO_VRIL, x + 2, y + 2, 16, 16);
    }

    static void renderCorruptionOverlay(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui || !AgarthaConfig.corruptionEffects()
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
        graphics.setColor(1.0F, 1.0F, 1.0F, alpha / 255.0F);
        graphics.blit(OVERLAY, 0, 0, w, h, 0.0F, 0.0F, 256, 256, 256, 256);
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
    }
}
