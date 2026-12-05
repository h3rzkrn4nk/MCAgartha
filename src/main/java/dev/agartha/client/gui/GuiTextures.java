package dev.agartha.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Whole-texture drawing with explicit scaling and transparency for the 1.21.1 GUI API. */
public final class GuiTextures {
    private GuiTextures() {}

    public static void blit(GuiGraphics graphics, ResourceLocation texture, int x, int y,
            int width, int height, int textureWidth, int textureHeight) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try {
            graphics.blit(texture, x, y, width, height, 0.0F, 0.0F,
                    textureWidth, textureHeight, textureWidth, textureHeight);
        } finally {
            RenderSystem.disableBlend();
        }
    }
}
