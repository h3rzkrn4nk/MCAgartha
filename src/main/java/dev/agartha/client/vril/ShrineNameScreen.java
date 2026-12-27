package dev.agartha.client.vril;

import dev.agartha.network.ShrineNamePayload;
import dev.agartha.vril.ShrineTravel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** The box a lit shrine is named in; it runs {@code /agartha shrine_name}, which checks everything. */
public final class ShrineNameScreen extends Screen {
    private static final int BOX_WIDTH = 220, INK = 0xFFFFFFFF;

    private final ShrineNamePayload shrine;
    private EditBox box;

    private ShrineNameScreen(ShrineNamePayload shrine) {
        super(Component.translatable("screen.agartha.travel.name"));
        this.shrine = shrine;
    }

    public static void open(ShrineNamePayload payload) {
        Minecraft.getInstance().setScreen(new ShrineNameScreen(payload));
    }

    @Override
    protected void init() {
        String typed = box == null ? shrine.name() : box.getValue();
        int middle = height / 2;
        box = new EditBox(font, width / 2 - BOX_WIDTH / 2, middle - 4, BOX_WIDTH, 20, Component.translatable("screen.agartha.travel.name.label"));
        box.setMaxLength(ShrineTravel.NAME_LENGTH);
        box.setValue(typed);
        addRenderableWidget(box);
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> done()).bounds(width / 2 - 154, middle + 32, 150, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> onClose()).bounds(width / 2 + 4, middle + 32, 150, 20).build());
        setInitialFocus(box);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int y = height / 2 - 72;
        graphics.drawCenteredString(font, title, width / 2, y, INK);
        for (var line : font.split(Component.translatable("screen.agartha.travel.name.body", shrine.place()), 300)) {
            y += 12;
            graphics.drawCenteredString(font, line, width / 2, y + 4, INK);
        }
        graphics.drawString(font, box.getMessage(), box.getX(), box.getY() - 12, INK);
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            if (getFocused() == box) {
                done();
                return true;
            }
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void done() {
        onClose();
        var connection = Minecraft.getInstance().getConnection();
        if (connection != null) {
            connection.sendCommand("agartha shrine_name " + shrine.pos().asLong() + " " + ShrineTravel.quoted(box.getValue()));
        }
    }
}
