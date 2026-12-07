package dev.agartha.client.quest;

import dev.agartha.Agartha;
import dev.agartha.network.JournalPayload;
import dev.agartha.network.JournalRequestPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The journal ({@code J}), a book with tabs like the Wayshrine dialog: <b>Chapter</b> (chapter 3's
 * steps up to the current goal) and <b>Discoveries</b>. The left page lists a tab's entries, a
 * page at a time (the arrows, the mouse wheel, or Left / Right); clicking one, finished steps
 * included, opens it on the right page to read again. The server sends the entries
 * ({@link JournalPayload}) when the journal opens.
 */
public final class JournalScreen extends Screen {
    private static final Identifier BOOK = texture("book_spread");
    private static final Identifier TAB = texture("tab"), TAB_SELECTED = texture("tab_selected");
    private static final Identifier PAGE_BACK = texture("page_back"), PAGE_BACK_HOVER = texture("page_back_hover");
    private static final Identifier PAGE_FORWARD = texture("page_forward"), PAGE_FORWARD_HOVER = texture("page_forward_hover");
    private static final int BOOK_WIDTH = 292, BOOK_HEIGHT = 180;
    /** Each page's text area inside the spread. */
    private static final int PAGE_LEFT_X = 18, PAGE_RIGHT_X = 156, PAGE_TOP = 16, PAGE_WIDTH = 118, PAGE_BOTTOM = 164;
    private static final int LIST_TOP = PAGE_TOP + 14, ROW_HEIGHT = 20, ROWS = 6;
    private static final int ARROW_WIDTH = 23, ARROW_HEIGHT = 13, ARROW_Y = PAGE_BOTTOM - 12;
    private static final int TAB_WIDTH = 28, TAB_HEIGHT = 24, TAB_GAP = 2, TAB_OVERLAP = 3, TAB_LEFT = 14;
    private static final int INK = 0xFF3B2A18, MUTED = 0xFF7A6A4F, GOAL = 0xFF9A6A12, LINE = 9;
    private static final int TAB_CHAPTER = 0, TAB_DISCOVERIES = 1, TABS = 2;
    private static final String[] TAB_NAMES = {"chapter", "discoveries"};
    private static final ItemStack[] TAB_ICONS = {icon("wayshrine"), icon("polar_compass")};

    private List<JournalPayload.Entry> entries;
    private int tab = TAB_CHAPTER;
    /** The list page shown on the left, and the entry open on the right (an index into the tab's list). */
    private int page, selected = -1;
    /** How many lines of the open entry are scrolled past. */
    private int readScroll;

    public JournalScreen() {
        super(Component.translatable("screen.agartha.journal"));
    }

    private static Identifier texture(String name) {
        return Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "textures/gui/journal/" + name + ".png");
    }

    private static ItemStack icon(String item) {
        return BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath(Agartha.MOD_ID, item))
                .map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    /** Opens the journal and asks the server for its entries. */
    public static void open() {
        Minecraft.getInstance().gui.setScreen(new JournalScreen());
        ClientPacketDistributor.sendToServer(JournalRequestPayload.INSTANCE);
    }

    /** Client handler for {@link JournalPayload}. */
    public static void onPayload(JournalPayload payload) {
        if (Minecraft.getInstance().gui.screen() instanceof JournalScreen screen) {
            screen.entries = payload.entries();
            screen.selectDefault();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---- Entries ----

    /** The open tab's entries, in order. */
    private List<JournalPayload.Entry> shown() {
        if (entries == null) return List.of();
        List<JournalPayload.Entry> list = new ArrayList<>();
        for (JournalPayload.Entry entry : entries) {
            if ((entry.state() == JournalPayload.Entry.FOUND) == (tab == TAB_DISCOVERIES)) list.add(entry);
        }
        return list;
    }

    private int pages() {
        return Math.max(1, (shown().size() + ROWS - 1) / ROWS);
    }

    /** Opens the tab's natural entry: the current goal in the chapter, the first discovery. */
    private void selectDefault() {
        List<JournalPayload.Entry> list = shown();
        selected = list.isEmpty() ? -1 : 0;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).state() == JournalPayload.Entry.CURRENT) selected = i;
        }
        if (tab == TAB_CHAPTER && selected < 0 && !list.isEmpty()) selected = list.size() - 1;
        page = selected < 0 ? 0 : selected / ROWS;
        readScroll = 0;
    }

    private void select(int index) {
        int count = shown().size();
        if (count == 0) return;
        index = Math.clamp(index, 0, count - 1);
        if (index == selected) return;
        selected = index;
        page = index / ROWS;
        readScroll = 0;
        click();
    }

    private void turnPage(int delta) {
        int target = Math.clamp(page + delta, 0, pages() - 1);
        if (target == page) return;
        page = target;
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F));
    }

    private void selectTab(int target) {
        if (target == tab) return;
        tab = target;
        selectDefault();
        click();
    }

    // ---- Input ----

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (dev.agartha.client.vril.VrilClient.JOURNAL.matches(event)) {
            onClose();
            return true;
        }
        switch (event.key()) {
            case GLFW.GLFW_KEY_TAB -> selectTab((tab + (event.hasShiftDown() ? TABS - 1 : 1)) % TABS);
            case GLFW.GLFW_KEY_UP -> select(selected - 1);
            case GLFW.GLFW_KEY_DOWN -> select(selected + 1);
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_PAGE_UP -> turnPage(-1);
            case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_PAGE_DOWN -> turnPage(1);
            default -> {
                return super.keyPressed(event);
            }
        }
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            int hitTab = tabAt(event.x(), event.y());
            if (hitTab >= 0) {
                selectTab(hitTab);
                return true;
            }
            if (overBack(event.x(), event.y())) {
                turnPage(-1);
                return true;
            }
            if (overForward(event.x(), event.y())) {
                turnPage(1);
                return true;
            }
            int row = rowAt(event.x(), event.y());
            if (row >= 0) {
                select(row);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (scrollY == 0) return false;
        if (x >= bookX() + PAGE_RIGHT_X - 4) {
            readScroll = Math.clamp(readScroll - (int) Math.signum(scrollY) * 2, 0, maxReadScroll());
        } else {
            turnPage(scrollY > 0 ? -1 : 1);
        }
        return true;
    }

    // ---- Layout ----

    private int bookX() {
        return (width - BOOK_WIDTH) / 2;
    }

    private int bookY() {
        // Room above the book for the tabs.
        return Math.max(TAB_HEIGHT - TAB_OVERLAP + 2, (height - BOOK_HEIGHT) / 2);
    }

    private int tabX(int t) {
        return bookX() + TAB_LEFT + t * (TAB_WIDTH + TAB_GAP);
    }

    private int tabY() {
        return bookY() - TAB_HEIGHT + TAB_OVERLAP;
    }

    private int tabAt(double x, double y) {
        for (int t = 0; t < TABS; t++) {
            int tx = tabX(t), ty = tabY();
            if (x >= tx && x < tx + TAB_WIDTH && y >= ty && y < ty + TAB_HEIGHT - TAB_OVERLAP) return t;
        }
        return -1;
    }

    /** The index (into the tab's list) of the row under the mouse, or -1. */
    private int rowAt(double x, double y) {
        int left = bookX() + PAGE_LEFT_X, top = bookY() + LIST_TOP;
        if (x < left || x >= left + PAGE_WIDTH || y < top || y >= top + ROWS * ROW_HEIGHT) return -1;
        int index = page * ROWS + (int) ((y - top) / ROW_HEIGHT);
        return index < shown().size() ? index : -1;
    }

    private boolean overBack(double x, double y) {
        int ax = bookX() + PAGE_LEFT_X, ay = bookY() + ARROW_Y;
        return page > 0 && x >= ax && x < ax + ARROW_WIDTH && y >= ay && y < ay + ARROW_HEIGHT;
    }

    private boolean overForward(double x, double y) {
        int ax = bookX() + PAGE_LEFT_X + PAGE_WIDTH - ARROW_WIDTH, ay = bookY() + ARROW_Y;
        return page < pages() - 1 && x >= ax && x < ax + ARROW_WIDTH && y >= ay && y < ay + ARROW_HEIGHT;
    }

    // ---- Drawing ----

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        int x = bookX(), y = bookY();
        drawTabs(graphics, false);
        graphics.blit(RenderPipelines.GUI_TEXTURED, BOOK, x, y, 0, 0, BOOK_WIDTH, BOOK_HEIGHT, BOOK_WIDTH, BOOK_HEIGHT);
        drawTabs(graphics, true);
        int left = x + PAGE_LEFT_X;
        heading(graphics, Component.translatable("screen.agartha.journal." + TAB_NAMES[tab]), left, y + PAGE_TOP);
        if (entries == null) {
            graphics.text(font, Component.literal("…"), left, y + LIST_TOP, MUTED, false);
            return;
        }
        List<JournalPayload.Entry> list = shown();
        if (list.isEmpty()) {
            for (FormattedCharSequence line : font.split(Component.translatable("screen.agartha.journal.nothing_yet"), PAGE_WIDTH)) {
                graphics.text(font, line, left, y + LIST_TOP, MUTED, false);
            }
        }
        int hovered = rowAt(mouseX, mouseY);
        for (int row = 0; row < ROWS; row++) {
            int index = page * ROWS + row;
            if (index >= list.size()) break;
            drawRow(graphics, list.get(index), left, y + LIST_TOP + row * ROW_HEIGHT, index == selected, index == hovered);
        }
        drawArrows(graphics, mouseX, mouseY);
        if (selected >= 0 && selected < list.size()) drawReading(graphics, list.get(selected), x + PAGE_RIGHT_X, y + PAGE_TOP);
        int hoveredTab = tabAt(mouseX, mouseY);
        if (hoveredTab >= 0) {
            graphics.setTooltipForNextFrame(font, List.of(Component.translatable(
                    "screen.agartha.journal." + TAB_NAMES[hoveredTab])), Optional.empty(), mouseX, mouseY);
        }
    }

    private void drawTabs(GuiGraphicsExtractor graphics, boolean selectedPass) {
        for (int t = 0; t < TABS; t++) {
            boolean isSelected = t == tab;
            if (isSelected != selectedPass) continue;
            int tx = tabX(t), ty = tabY() + (isSelected ? 0 : 2);
            graphics.blit(RenderPipelines.GUI_TEXTURED, isSelected ? TAB_SELECTED : TAB, tx, ty, 0, 0,
                    TAB_WIDTH, TAB_HEIGHT, TAB_WIDTH, TAB_HEIGHT, TAB_WIDTH, TAB_HEIGHT);
            graphics.item(TAB_ICONS[t], tx + (TAB_WIDTH - 16) / 2, ty + 4);
        }
    }

    private void heading(GuiGraphicsExtractor graphics, Component text, int x, int y) {
        Component bold = text.copy().withStyle(ChatFormatting.BOLD);
        graphics.text(font, bold, x + (PAGE_WIDTH - font.width(bold)) / 2, y, INK, false);
    }

    /** One list row: icon and title (one line, cut short with an ellipsis). */
    private void drawRow(GuiGraphicsExtractor graphics, JournalPayload.Entry entry, int x, int y, boolean isSelected,
            boolean isHovered) {
        if (isSelected || isHovered) {
            graphics.fill(x - 2, y, x + PAGE_WIDTH + 2, y + ROW_HEIGHT - 1, isSelected ? 0x303B2A18 : 0x183B2A18);
        }
        BuiltInRegistries.ITEM.getOptional(entry.icon()).ifPresent(item -> graphics.item(new ItemStack(item), x, y + 1));
        boolean done = entry.state() == JournalPayload.Entry.DONE;
        Component title = done ? Component.literal("✔ ").append(entry.title()) : entry.title();
        List<FormattedCharSequence> lines = font.split(title, PAGE_WIDTH - 22);
        if (lines.isEmpty()) return;
        FormattedCharSequence line = lines.size() == 1 ? lines.get(0)
                : FormattedCharSequence.composite(font.split(title, PAGE_WIDTH - 22 - font.width("…")).get(0),
                        FormattedCharSequence.forward("…", Style.EMPTY));
        int color = entry.state() == JournalPayload.Entry.CURRENT ? GOAL : done ? MUTED : INK;
        graphics.text(font, line, x + 20, y + 6, color, false);
    }

    private void drawArrows(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int ax = bookX() + PAGE_LEFT_X, ay = bookY() + ARROW_Y;
        if (page > 0) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, overBack(mouseX, mouseY) ? PAGE_BACK_HOVER : PAGE_BACK,
                    ax, ay, 0, 0, ARROW_WIDTH, ARROW_HEIGHT, ARROW_WIDTH, ARROW_HEIGHT);
        }
        if (page < pages() - 1) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, overForward(mouseX, mouseY) ? PAGE_FORWARD_HOVER : PAGE_FORWARD,
                    ax + PAGE_WIDTH - ARROW_WIDTH, ay, 0, 0, ARROW_WIDTH, ARROW_HEIGHT, ARROW_WIDTH, ARROW_HEIGHT);
        }
        if (pages() > 1) {
            Component count = Component.translatable("screen.agartha.journal.page", page + 1, pages());
            graphics.text(font, count, ax + (PAGE_WIDTH - font.width(count)) / 2, ay + 3, MUTED, false);
        }
    }

    /** A line of the reading page, with its colour; null text is a paragraph gap. */
    private record ReadLine(FormattedCharSequence text, int color) {
    }

    /** The open entry's page: everything below the title, as lines to scroll through. */
    private List<ReadLine> readLines(JournalPayload.Entry entry) {
        List<ReadLine> lines = new ArrayList<>();
        String state = switch (entry.state()) {
            case JournalPayload.Entry.DONE -> "done";
            case JournalPayload.Entry.CURRENT -> "current";
            default -> "found";
        };
        lines.add(new ReadLine(Component.translatable("screen.agartha.journal.state." + state)
                .withStyle(ChatFormatting.ITALIC).getVisualOrderText(), entry.state() == JournalPayload.Entry.CURRENT ? GOAL : MUTED));
        lines.add(new ReadLine(null, 0));
        for (FormattedCharSequence line : font.split(entry.description(), PAGE_WIDTH)) lines.add(new ReadLine(line, INK));
        if (!entry.detail().getString().isEmpty()) {
            lines.add(new ReadLine(null, 0));
            for (FormattedCharSequence line : font.split(entry.detail(), PAGE_WIDTH)) lines.add(new ReadLine(line, INK));
        }
        if (!entry.progress().getString().isEmpty()) {
            lines.add(new ReadLine(null, 0));
            for (FormattedCharSequence line : font.split(entry.progress(), PAGE_WIDTH)) lines.add(new ReadLine(line, GOAL));
        }
        return lines;
    }

    /** Where the reading page's text starts below its title, and how many lines fit. */
    private int readTop(JournalPayload.Entry entry) {
        return Math.max(18, font.split(entry.title(), PAGE_WIDTH - 20).size() * LINE + 4) + 4;
    }

    private int readCapacity(JournalPayload.Entry entry) {
        return (PAGE_BOTTOM - PAGE_TOP - readTop(entry)) / LINE;
    }

    private int maxReadScroll() {
        List<JournalPayload.Entry> list = shown();
        if (selected < 0 || selected >= list.size()) return 0;
        JournalPayload.Entry entry = list.get(selected);
        return Math.max(0, readLines(entry).size() - readCapacity(entry));
    }

    private void drawReading(GuiGraphicsExtractor graphics, JournalPayload.Entry entry, int x, int y) {
        BuiltInRegistries.ITEM.getOptional(entry.icon()).ifPresent(item -> graphics.item(new ItemStack(item), x, y));
        List<FormattedCharSequence> title = font.split(entry.title().copy().withStyle(ChatFormatting.BOLD), PAGE_WIDTH - 20);
        int ty = y + (title.size() == 1 ? 4 : 0);
        for (FormattedCharSequence line : title) {
            graphics.text(font, line, x + 20, ty, INK, false);
            ty += LINE;
        }
        int top = y + readTop(entry);
        graphics.fill(x, top - 3, x + PAGE_WIDTH, top - 2, 0x403B2A18);
        List<ReadLine> lines = readLines(entry);
        int capacity = readCapacity(entry);
        readScroll = Math.clamp(readScroll, 0, Math.max(0, lines.size() - capacity));
        int ly = top;
        for (int i = readScroll; i < lines.size() && i < readScroll + capacity; i++) {
            ReadLine line = lines.get(i);
            if (line.text() != null) graphics.text(font, line.text(), x, ly, line.color(), false);
            ly += line.text() == null ? LINE / 2 : LINE;
        }
        if (lines.size() > capacity) {
            // A thin scroll bar along the page's outer edge.
            int barTop = top, barBottom = y + PAGE_BOTTOM - PAGE_TOP;
            int thumb = Math.max(8, (barBottom - barTop) * capacity / lines.size());
            int thumbTop = barTop + (barBottom - barTop - thumb) * readScroll / Math.max(1, lines.size() - capacity);
            graphics.fill(x + PAGE_WIDTH + 2, barTop, x + PAGE_WIDTH + 4, barBottom, 0x403B2A18);
            graphics.fill(x + PAGE_WIDTH + 2, thumbTop, x + PAGE_WIDTH + 4, thumbTop + thumb, 0xC09A6A12);
        }
    }

    private void click() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }
}
