package dev.agartha.client.dream;

import dev.agartha.network.DreamStatePayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Consent and persistent faction choice share a server-confirmed status page. */
public final class DreamScreen extends Screen {
    private DreamStatePayload state;
    private final Screen parent;
    private boolean sent;
    private int panelWidth;
    private int contentBottom;
    private int scroll, maxScroll;

    DreamScreen(DreamStatePayload state, Screen parent) {
        super(Component.literal("Guardian of the Threshold"));
        this.state = state;
        this.parent = parent;
    }

    void update(DreamStatePayload payload) {
        state = payload;
        sent = false;
        scroll = 0;
        if (DreamClient.hudVisible()) minecraft.setScreen(null);
        else rebuildWidgets();
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        panelWidth = Math.max(1,width - 64);
        int left = (width - panelWidth) / 2;
        int y = Math.max(60, height - (DreamClient.faction(state) ? 128 : 64));
        contentBottom = y - 10;
        if (DreamClient.consent(state)) {
            boolean fight = DreamClient.token(state.stage()).equals("guardian");
            boolean lesson = dev.agartha.boss.DreamLessons.isLesson(DreamClient.token(state.stage()));
            addRenderableWidget(Button.builder(Component.literal(fight ? "Face your fears"
                    : lesson ? "Follow the lesson" : "Drift into the trial"), b -> choose(1))
                    .bounds(left, y, panelWidth, 20).build());
            addRenderableWidget(Button.builder(Component.literal("Wake up"), b -> choose(0))
                    .bounds(left, y + 24, panelWidth, 20).build());
        } else if (DreamClient.faction(state)) {
            String[] labels = {"Keeper — preserve the threshold", "Hollow — embrace the depths",
                    "Wayfarer — walk beyond", "Seeker — uncover the truth"};
            for (int i = 0; i < labels.length; i++) {
                final int choice = i + 2;
                addRenderableWidget(Button.builder(Component.literal(labels[i]), b -> choose(choice))
                        .bounds(left, y + i * 24, panelWidth, 20).build());
            }
            addRenderableWidget(Button.builder(Component.literal("Decide later"), b -> onClose())
                    .bounds(left, y + 96, panelWidth, 20).build());
        } else {
            addRenderableWidget(Button.builder(Component.literal("Refresh"), b -> DreamClient.openStatus())
                    .bounds(left, y, (panelWidth - 4) / 2, 20).build());
            addRenderableWidget(Button.builder(Component.literal("Back"), b -> onClose())
                    .bounds(left + (panelWidth + 4) / 2, y, (panelWidth - 4) / 2, 20).build());
        }
    }

    private void choose(int choice) {
        if (sent) return;
        sent = true;
        children().forEach(child -> { if (child instanceof Button button) button.active = false; });
        DreamClient.send(choice);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        scroll = Math.clamp(scroll - (int) Math.signum(scrollY) * 22, 0, maxScroll);
        return true;
    }

    @Override
    public void onClose() {
        // Escape is an explicit refusal only while consent is being requested.
        if (DreamClient.consent(state) && !sent) DreamClient.send(0);
        minecraft.setScreen(parent instanceof DreamScreen ? null : parent);
    }

    /** 1.21.1: a solid panel without the menu blur (Screen.render would blur this text otherwise). */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0,0,width,height,0xF510141E);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Background and buttons first, then the text on top.
        super.render(graphics, mouseX, mouseY, partialTick);
        int left = (width - panelWidth) / 2;
        // A lesson dream is named for itself, without the Guardian's title or progress.
        boolean lesson = dev.agartha.boss.DreamLessons.isLesson(DreamClient.token(state.stage()));
        Component heading = lesson ? Component.literal(DreamHud.lessonTitle(DreamClient.token(state.stage()))) : title;
        graphics.drawString(font, heading, left + (panelWidth - font.width(heading)) / 2, 24, 0xFFE0D3AB, false);
        int y = 44;
        String progress = "Trials passed: " + Integer.bitCount(state.completed() & 15) + "/4  •  "
                + (state.victory() ? "Guardian defeated" : "Guardian undefeated");
        if (!lesson) for (FormattedCharSequence line : font.split(Component.literal(progress), panelWidth)) {
            graphics.drawString(font, line, left, y, 0xFFA8BBCB, false); y += 11;
        }
        y += 6;
        String body = state.text();
        if (DreamClient.faction(state)) body += "\nChoose your path to complete the reward. You may decide later from the journal.";
        if (!lesson && !state.faction().isBlank()) body += "\nFaction: " + state.faction();
        maxScroll = Math.max(0, font.split(Component.literal(body), panelWidth).size() * 11 - Math.max(0, contentBottom - y));
        scroll = Math.clamp(scroll, 0, maxScroll);
        graphics.enableScissor(left, y, left + panelWidth, Math.max(y, contentBottom));
        y -= scroll;
        for (FormattedCharSequence line : font.split(Component.literal(body), panelWidth)) {
            graphics.drawString(font, line, left, y, 0xFFEBEEF5, false); y += 11;
        }
        graphics.disableScissor();
        if (maxScroll > 0) graphics.drawString(font, Component.literal("Scroll to read"), left, contentBottom - 9, 0xFFA8BBCB, false);
        if (sent) graphics.drawString(font, Component.literal("Awaiting the dream…"), left, contentBottom - 10, 0xFFE0D3AB, false);
    }
}
