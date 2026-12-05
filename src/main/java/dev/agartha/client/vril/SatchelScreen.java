package dev.agartha.client.vril;

import dev.agartha.vril.SatchelMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/** The Wayfarer's Satchel: the vanilla chest background, one to three rows tall. */
public final class SatchelScreen extends AbstractContainerScreen<SatchelMenu> {
    private static final ResourceLocation BACKGROUND = ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");
    private final int rows;

    public SatchelScreen(SatchelMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.rows = menu.rows();
        this.imageWidth = 176;
        this.imageHeight = 114 + this.rows * 18;
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
        protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int xo = (this.width - this.imageWidth) / 2;
        int yo = (this.height - this.imageHeight) / 2;
        graphics.blit(BACKGROUND, xo, yo, this.imageWidth, rows * 18 + 17,
            0.0F, 0.0F, this.imageWidth, rows * 18 + 17, 256, 256);
        graphics.blit(BACKGROUND, xo, yo + rows * 18 + 17, this.imageWidth, 96,
            0.0F, 126.0F, this.imageWidth, 96, 256, 256);
    }
}
