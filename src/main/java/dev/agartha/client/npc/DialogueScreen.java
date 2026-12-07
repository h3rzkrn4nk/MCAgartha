package dev.agartha.client.npc;

import dev.agartha.Agartha;
import dev.agartha.network.DialogueChoicePayload;
import dev.agartha.network.DialoguePayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * A conversation with a Vael NPC: portrait, name, their words and the choices the server allows
 * now. Picking a choice (click, or keys 1–6) sends only its index; the server answers with the
 * next node or ends the talk. Uses the Wayshrine dialog's sprites.
 */
public final class DialogueScreen extends Screen {
    private static final Identifier PANEL = sprite("dialogue/panel");
    private static final Identifier PORTRAIT = sprite("dialogue/portrait_frame");
    private static final Identifier DIVIDER = sprite("dialogue/divider");
    private static final Identifier CHOICE = sprite("dialogue/choice_normal");
    private static final Identifier CHOICE_HOVER = sprite("dialogue/choice_hover");
    private static final int INK = 0xFF3B2A18;
    private static final int MUTED = 0xFF6B5634;
    private static final int WIDTH = 260, PAD = 12, PORTRAIT_SIZE = 40, LINE = 10, BUTTON_GAP = 4;

    private DialoguePayload node;
    /** Set when the server ended the talk, so closing doesn't report it back. */
    private boolean closedByServer;
    private int panelX, panelY;
    private final List<int[]> choiceBounds = new ArrayList<>();

    private DialogueScreen(DialoguePayload node) {
        super(node.name());
        this.node = node;
    }

    private static Identifier sprite(String path) {
        return Identifier.fromNamespaceAndPath(Agartha.MOD_ID, path);
    }

    /** Client handler for {@link DialoguePayload}. */
    public static void onPayload(DialoguePayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (payload.isClose()) {
            if (minecraft.gui.screen() instanceof DialogueScreen screen) {
                screen.closedByServer = true;
                screen.onClose();
            }
            return;
        }
        if (minecraft.gui.screen() instanceof DialogueScreen screen) {
            screen.node = payload;
        } else {
            minecraft.gui.setScreen(new DialogueScreen(payload));
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean isInGameUi() {
        return true;
    }

    @Override
    public void removed() {
        if (!closedByServer) ClientPacketDistributor.sendToServer(new DialogueChoicePayload(DialogueChoicePayload.CLOSED));
    }

    /** The labels to show: the node's choices, or a lone farewell that only closes. */
    private List<Component> labels() {
        return node.choices().isEmpty() ? List.of(Component.translatable("screen.agartha.dialogue.farewell"))
                : node.choices();
    }

    private void pick(int index) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        if (node.choices().isEmpty()) {
            onClose();
            return;
        }
        ClientPacketDistributor.sendToServer(new DialogueChoicePayload(index));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            for (int i = 0; i < choiceBounds.size(); i++) {
                int[] b = choiceBounds.get(i);
                if (event.x() >= b[0] && event.x() < b[0] + b[2] && event.y() >= b[1] && event.y() < b[1] + b[3]) {
                    pick(i);
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int index = event.key() - GLFW.GLFW_KEY_1;
        if (index >= 0 && index < labels().size()) {
            pick(index);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        int inner = WIDTH - 2 * PAD;
        List<FormattedCharSequence> text = font.split(node.text(), inner);
        List<Component> labels = labels();
        List<List<FormattedCharSequence>> labelLines = new ArrayList<>();
        int choicesHeight = 0;
        for (int i = 0; i < labels.size(); i++) {
            List<FormattedCharSequence> lines = font.split(
                    Component.literal((i + 1) + ". ").append(labels.get(i)), inner - 12);
            labelLines.add(lines);
            choicesHeight += buttonHeight(lines) + BUTTON_GAP;
        }
        int headerHeight = PORTRAIT_SIZE + 6 + 7 + 6;
        int panelHeight = PAD + headerHeight + text.size() * LINE + 8 + choicesHeight + PAD - BUTTON_GAP;
        panelX = (width - WIDTH) / 2;
        // Low on the screen, so the NPC stays in view above it.
        panelY = Math.max(4, height - panelHeight - 12);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, PANEL, panelX, panelY, WIDTH, panelHeight);

        int left = panelX + PAD, y = panelY + PAD;
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, PORTRAIT, left, y, PORTRAIT_SIZE, PORTRAIT_SIZE);
        // The face from the NPC's skin (64x64 player layout): head front, then the hat layer.
        graphics.blit(RenderPipelines.GUI_TEXTURED, node.texture(), left + 4, y + 4, 8, 8, 32, 32, 8, 8, 64, 64);
        graphics.blit(RenderPipelines.GUI_TEXTURED, node.texture(), left + 4, y + 4, 40, 8, 32, 32, 8, 8, 64, 64);
        graphics.text(font, node.name(), left + PORTRAIT_SIZE + 8, y + 8, INK, false);
        if (node.title().isPresent()) {
            graphics.text(font, node.title().get(), left + PORTRAIT_SIZE + 8, y + 22, MUTED, false);
        }
        y += PORTRAIT_SIZE + 6;
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, DIVIDER, panelX + (WIDTH - 96) / 2, y, 96, 7);
        y += 7 + 6;
        for (FormattedCharSequence line : text) {
            graphics.text(font, line, left, y, INK, false);
            y += LINE;
        }
        y += 8;
        choiceBounds.clear();
        for (List<FormattedCharSequence> lines : labelLines) {
            int h = buttonHeight(lines);
            boolean hovered = mouseX >= left && mouseX < left + inner && mouseY >= y && mouseY < y + h;
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, hovered ? CHOICE_HOVER : CHOICE, left, y, inner, h);
            int ty = y + (h - lines.size() * LINE + 2) / 2;
            for (FormattedCharSequence line : lines) {
                graphics.text(font, line, left + 6, ty, INK, false);
                ty += LINE;
            }
            choiceBounds.add(new int[] {left, y, inner, h});
            y += h + BUTTON_GAP;
        }
    }

    private static int buttonHeight(List<FormattedCharSequence> lines) {
        return Math.max(20, lines.size() * LINE + 10);
    }
}
