package dev.agartha.client.vril;

import dev.agartha.network.ShrineTravelPayload;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** The lit shrines to travel to, nearest first; a button runs {@code /agartha shrine_travel}, which checks everything. */
public final class ShrineTravelScreen extends Screen {
    private static final int BUTTON_WIDTH = 190, GAP = 4, ROW = 24, TOP = 48, BOTTOM = 36, INK = 0xFFFFFFFF;

    private final ShrineTravelPayload shrines;

    private ShrineTravelScreen(ShrineTravelPayload shrines) {
        super(Component.translatable("screen.agartha.travel"));
        this.shrines = shrines;
    }

    public static void open(ShrineTravelPayload payload) {
        Minecraft.getInstance().setScreen(new ShrineTravelScreen(payload));
    }

    @Override
    protected void init() {
        // One column where two do not fit.
        int columns = width >= 2 * BUTTON_WIDTH + GAP + 40 ? 2 : 1;
        addRenderableWidget(new Goals(columns));
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> onClose()).bounds(width / 2 - 75, height - 28, 150, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, 14, INK);
        graphics.drawCenteredString(font, Component.translatable("screen.agartha.travel.body"), width / 2, 30, INK);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void travel(ShrineTravelPayload.Goal goal) {
        onClose();
        var connection = Minecraft.getInstance().getConnection();
        if (connection != null) connection.sendCommand("agartha shrine_travel " + shrines.from().asLong() + " " + goal.pos().asLong());
    }

    private final class Goals extends ContainerObjectSelectionList<Goals.Row> {
        private final int columns;

        Goals(int columns) {
            super(ShrineTravelScreen.this.minecraft, ShrineTravelScreen.this.width, ShrineTravelScreen.this.height - TOP - BOTTOM, TOP, ROW);
            this.columns = columns;
            var goals = shrines.goals();
            for (int i = 0; i < goals.size(); i += columns) {
                addEntry(new Row(goals.subList(i, Math.min(goals.size(), i + columns)).stream().map(this::button).toList()));
            }
        }

        private Button button(ShrineTravelPayload.Goal goal) {
            return Button.builder(goal.label(), pressed -> travel(goal)).tooltip(Tooltip.create(goal.tooltip())).size(BUTTON_WIDTH, 20).build();
        }

        @Override
        public int getRowWidth() {
            return columns * (BUTTON_WIDTH + GAP) - GAP;
        }

        @Override
        protected int getScrollbarPosition() {
            return getRowLeft() + getRowWidth() + 8;
        }

        private final class Row extends ContainerObjectSelectionList.Entry<Row> {
            private final List<Button> buttons;

            Row(List<Button> buttons) {
                this.buttons = buttons;
            }

            @Override
            public void render(GuiGraphics graphics, int index, int top, int left, int rowWidth, int rowHeight, int mouseX, int mouseY,
                    boolean hovering, float partialTick) {
                for (int i = 0; i < buttons.size(); i++) {
                    Button button = buttons.get(i);
                    button.setPosition(getRowLeft() + i * (BUTTON_WIDTH + GAP), top);
                    button.render(graphics, mouseX, mouseY, partialTick);
                }
            }

            @Override
            public List<? extends GuiEventListener> children() {
                return buttons;
            }

            @Override
            public List<? extends NarratableEntry> narratables() {
                return buttons;
            }
        }
    }
}
