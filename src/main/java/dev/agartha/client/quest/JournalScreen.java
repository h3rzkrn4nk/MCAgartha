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
 * The journal ({@code J}) has Discoveries and Rituals tabs (the Keepers chapter is off in this build). The left page lists
 * entries and the right page shows the selected entry. Quests and discoveries arrive in a
 * {@link JournalPayload}; ritual ingredients come from the synced ritual registry.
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
    /**
     * Below the book: up to {@link #HINT_LINES} lines of hint, a little wider than the book. Three lines still fit
     * under it on the smallest (320x240) screen; the toggle sits above the book, right of the tabs.
     */
    private static final int HINT_LINES = 3, HINT_LINE_HEIGHT = 10, HINT_WIDTH = 304, FOOTER = 6 + HINT_LINES * HINT_LINE_HEIGHT;
    private static final int HINT_LABEL = 0xFFD8C8A0, HINT_TEXT = 0xFFF3E2B0;
    private static final int INK = 0xFF3B2A18, MUTED = 0xFF7A6A4F, GOAL = 0xFF9A6A12, LINE = 9;
    private static final int TAB_CHAPTER = 0, TAB_DISCOVERIES = 1, TAB_RITUALS = 2, TAB_QUESTS = 3, TAB_BIOMES = 4, TAB_CREATURES = 5;
    private static final String[] TAB_NAMES = {"chapter", "discoveries", "rituals", "quests", "biomes", "creatures"};
    /**
     * The tabs that show, left to right. The Keepers chapter is left out of this build (its steps are the
     * progress hint's now), and the Quests tab shows only while quests are on.
     */
    private static int[] shownTabs() {
        return dev.agartha.quest.Quests.enabled() ? new int[] {TAB_DISCOVERIES, TAB_RITUALS, TAB_BIOMES, TAB_CREATURES, TAB_QUESTS}
                : new int[] {TAB_DISCOVERIES, TAB_RITUALS, TAB_BIOMES, TAB_CREATURES};
    }

    private static int tabPosition(int tab) {
        int[] shown = shownTabs();
        for (int i = 0; i < shown.length; i++) if (shown[i] == tab) return i;
        return 0;
    }

    private static final ItemStack[] TAB_ICONS = {icon("wayshrine"), icon("polar_compass"), icon("offering_bowl"),
            icon("glyph_scroll"), icon("spiritwood_sapling"), icon("spirit_deer_spawn_egg")};

    private List<JournalPayload.Entry> entries;
    /** The next-step hint the server sent, shown below the book while hints are on. */
    private Component hint = Component.empty();
    private List<RitualGuide.Recipe> rituals = List.of();
    private List<RitualRow> ritualRows = List.of();
    private int selectedRitual;
    private int tab = TAB_DISCOVERIES;
    /** The list page shown on the left, and the entry open on the right (an index into the tab's list). */
    private int page, selected = -1;
    /** Reading scroll in lines for journal entries and in pixels for recipes. */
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
        Minecraft.getInstance().setScreen(new JournalScreen());
        Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                dev.agartha.registry.AgarthaSounds.cue("ui.journal.open"), 1.0F));
        ClientPacketDistributor.sendToServer(JournalRequestPayload.INSTANCE);
    }

    /** Client handler for {@link JournalPayload}. */
    public static void onPayload(JournalPayload payload) {
        if (Minecraft.getInstance().screen instanceof JournalScreen screen) {
            screen.entries = payload.entries();
            screen.hint = payload.hint();
            screen.known = payload.rituals();
            screen.rebuildRituals();
            if (screen.tab == TAB_RITUALS) screen.selectDefault();
            if (screen.tab != TAB_RITUALS) screen.selectDefault();
        }
    }

    /** Rites the server says this player has learned; the rest show as unknown. */
    private List<Identifier> known = List.of();

    private void rebuildRituals() {
        rituals = minecraft == null || minecraft.level == null ? List.of()
                : RitualGuide.recipes(minecraft.level.registryAccess(), known);
    }

    @Override
    protected void init() {
        rebuildRituals();
        if (tab == TAB_RITUALS) selectDefault();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---- Entries ----

    private static boolean current(JournalPayload.Entry entry) {
        return entry.state() == JournalPayload.Entry.CURRENT || entry.state() == JournalPayload.Entry.QUEST_ACTIVE;
    }

    /** The open tab's entries, in order. */
    private List<JournalPayload.Entry> shown() {
        if (entries == null) return List.of();
        List<JournalPayload.Entry> list = new ArrayList<>();
        for (JournalPayload.Entry entry : entries) {
            int in = switch (entry.state()) {
                case JournalPayload.Entry.FOUND -> TAB_DISCOVERIES;
                case JournalPayload.Entry.QUEST_ACTIVE, JournalPayload.Entry.QUEST_DONE -> TAB_QUESTS;
                case JournalPayload.Entry.BIOME -> TAB_BIOMES;
                case JournalPayload.Entry.CREATURE -> TAB_CREATURES;
                default -> TAB_CHAPTER;
            };
            if (in == tab) list.add(entry);
        }
        return list;
    }

    private int entryCount() {
        return tab == TAB_RITUALS ? rituals.size() : shown().size();
    }

    private int pages() {
        return Math.max(1, (entryCount() + ROWS - 1) / ROWS);
    }

    /** Opens the tab's natural entry: the current goal in the chapter, the first discovery. */
    private void selectDefault() {
        if (tab == TAB_RITUALS) {
            selected = rituals.isEmpty() ? -1 : Math.clamp(selectedRitual, 0, rituals.size() - 1);
            page = selected < 0 ? 0 : selected / ROWS;
            showRitual();
            return;
        }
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
        int count = entryCount();
        if (count == 0) return;
        index = Math.clamp(index, 0, count - 1);
        if (index == selected) return;
        selected = index;
        page = index / ROWS;
        readScroll = 0;
        if (tab == TAB_RITUALS) showRitual();
        click();
    }

    private void turnPage(int delta) {
        int target = Math.clamp(page + delta, 0, pages() - 1);
        if (target == page) return;
        page = target;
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
            case GLFW.GLFW_KEY_H -> toggleHints();
            case GLFW.GLFW_KEY_TAB -> {
                int[] shown = shownTabs();
                selectTab(shown[(tabPosition(tab) + (event.hasShiftDown() ? shown.length - 1 : 1)) % shown.length]);
            }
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
            if (overHintToggle(event.x(), event.y())) {
                toggleHints();
                return true;
            }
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
            int step = tab == TAB_RITUALS ? 18 : 2;
            readScroll = Math.clamp(readScroll - (int) Math.signum(scrollY) * step, 0, maxReadScroll());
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
        return Math.max(TAB_HEIGHT - TAB_OVERLAP + 2, (height - BOOK_HEIGHT - FOOTER) / 2);
    }

    private int tabX(int t) {
        return bookX() + TAB_LEFT + t * (TAB_WIDTH + TAB_GAP);
    }

    private int tabY() {
        return bookY() - TAB_HEIGHT + TAB_OVERLAP;
    }

    private int tabAt(double x, double y) {
        int[] shown = shownTabs();
        for (int i = 0; i < shown.length; i++) {
            int tx = tabX(i), ty = tabY();
            if (x >= tx && x < tx + TAB_WIDTH && y >= ty && y < ty + TAB_HEIGHT - TAB_OVERLAP) return shown[i];
        }
        return -1;
    }

    /** The index (into the tab's list) of the row under the mouse, or -1. */
    private int rowAt(double x, double y) {
        int left = bookX() + PAGE_LEFT_X, top = bookY() + LIST_TOP;
        if (x < left || x >= left + PAGE_WIDTH || y < top || y >= top + ROWS * ROW_HEIGHT) return -1;
        int index = page * ROWS + (int) ((y - top) / ROW_HEIGHT);
        return index < entryCount() ? index : -1;
    }

    private boolean overBack(double x, double y) {
        int ax = bookX() + PAGE_LEFT_X, ay = bookY() + ARROW_Y;
        return page > 0 && x >= ax && x < ax + ARROW_WIDTH && y >= ay && y < ay + ARROW_HEIGHT;
    }

    private boolean overForward(double x, double y) {
        int ax = bookX() + PAGE_LEFT_X + PAGE_WIDTH - ARROW_WIDTH, ay = bookY() + ARROW_Y;
        return page < pages() - 1 && x >= ax && x < ax + ARROW_WIDTH && y >= ay && y < ay + ARROW_HEIGHT;
    }

    private Component hintToggleLabel() {
        return Component.translatable(dev.agartha.config.AgarthaConfig.journalHints()
                ? "screen.agartha.journal.hint.on" : "screen.agartha.journal.hint.off");
    }

    private int hintToggleX() {
        return bookX() + BOOK_WIDTH - PAGE_LEFT_X - font.width(hintToggleLabel());
    }

    private int hintToggleY() {
        return bookY() - LINE - 3;
    }

    private boolean overHintToggle(double x, double y) {
        int tx = hintToggleX(), ty = hintToggleY();
        return x >= tx && x < tx + font.width(hintToggleLabel()) && y >= ty - 1 && y < ty + LINE + 1;
    }

    private void toggleHints() {
        dev.agartha.config.AgarthaConfig.setJournalHints(!dev.agartha.config.AgarthaConfig.journalHints());
        click();
    }

    /** The toggle above the book and, while it is on, the next-step hint below the book. */
    private void drawHint(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        Component label = hintToggleLabel();
        if (overHintToggle(mouseX, mouseY)) label = label.copy().withStyle(ChatFormatting.UNDERLINE);
        graphics.text(font, label, hintToggleX(), hintToggleY(), HINT_LABEL, true);
        if (!dev.agartha.config.AgarthaConfig.journalHints() || hint.getString().isEmpty()) return;
        List<FormattedCharSequence> lines = font.split(hint.copy().withStyle(ChatFormatting.ITALIC),
                HINT_WIDTH);
        int x = (width - HINT_WIDTH) / 2, y = bookY() + BOOK_HEIGHT + 4;
        for (int i = 0; i < lines.size() && i < HINT_LINES; i++) {
            graphics.text(font, lines.get(i), x, y, HINT_TEXT, true);
            y += HINT_LINE_HEIGHT;
        }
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
        if (tab == TAB_RITUALS) {
            drawRituals(graphics, left, y, mouseX, mouseY);
        } else {
            drawEntries(graphics, left, y, mouseX, mouseY);
        }
        drawHint(graphics, mouseX, mouseY);
        int hoveredTab = tabAt(mouseX, mouseY);
        if (hoveredTab >= 0) {
            graphics.setTooltipForNextFrame(font, List.of(Component.translatable(
                    "screen.agartha.journal." + TAB_NAMES[hoveredTab])), Optional.empty(), mouseX, mouseY);
        }
    }

    private void drawEntries(GuiGraphicsExtractor graphics, int left, int y, int mouseX, int mouseY) {
        if (entries == null) {
            graphics.text(font, Component.literal("…"), left, y + LIST_TOP, MUTED, false);
            return;
        }
        List<JournalPayload.Entry> list = shown();
        if (list.isEmpty()) drawEmpty(graphics, "screen.agartha.journal.nothing_yet", left, y);
        int hovered = rowAt(mouseX, mouseY);
        for (int row = 0; row < ROWS; row++) {
            int index = page * ROWS + row;
            if (index >= list.size()) break;
            JournalPayload.Entry entry = list.get(index);
            boolean done = entry.state() == JournalPayload.Entry.DONE || entry.state() == JournalPayload.Entry.QUEST_DONE;
            Component title = done ? Component.literal("✔ ").append(entry.title()) : entry.title();
            int color = current(entry) ? GOAL : done ? MUTED : INK;
            drawRow(graphics, title, Optional.of(entry.icon()), color, left, y + LIST_TOP + row * ROW_HEIGHT,
                    index == selected, index == hovered);
        }
        drawArrows(graphics, mouseX, mouseY);
        if (selected >= 0 && selected < list.size()) {
            drawReading(graphics, list.get(selected), bookX() + PAGE_RIGHT_X, y + PAGE_TOP);
        }
    }

    private void drawRituals(GuiGraphicsExtractor graphics, int left, int y, int mouseX, int mouseY) {
        if (rituals.isEmpty()) {
            drawEmpty(graphics, "screen.agartha.ritual_guide.empty", left, y);
            return;
        }
        int hovered = rowAt(mouseX, mouseY);
        for (int row = 0; row < ROWS; row++) {
            int index = page * ROWS + row;
            if (index >= rituals.size()) break;
            drawRow(graphics, rituals.get(index).title(), Optional.empty(), rituals.get(index).known() ? INK : MUTED, left, y + LIST_TOP + row * ROW_HEIGHT,
                    index == selected, index == hovered);
        }
        drawArrows(graphics, mouseX, mouseY);
        drawRitualRecipe(graphics, bookX() + PAGE_RIGHT_X, y + PAGE_TOP, mouseX, mouseY);
    }

    private void drawEmpty(GuiGraphicsExtractor graphics, String key, int left, int y) {
        for (FormattedCharSequence line : font.split(Component.translatable(key), PAGE_WIDTH)) {
            graphics.text(font, line, left, y + LIST_TOP, MUTED, false);
            y += LINE;
        }
    }

    private void drawTabs(GuiGraphicsExtractor graphics, boolean selectedPass) {
        int[] shown = shownTabs();
        for (int i = 0; i < shown.length; i++) {
            int t = shown[i];
            boolean isSelected = t == tab;
            if (isSelected != selectedPass) continue;
            int tx = tabX(i), ty = tabY() + (isSelected ? 0 : 2);
            graphics.blit(RenderPipelines.GUI_TEXTURED, isSelected ? TAB_SELECTED : TAB, tx, ty, 0, 0,
                    TAB_WIDTH, TAB_HEIGHT, TAB_WIDTH, TAB_HEIGHT, TAB_WIDTH, TAB_HEIGHT);
            graphics.item(TAB_ICONS[t], tx + (TAB_WIDTH - 16) / 2, ty + 4);
        }
    }

    private void heading(GuiGraphicsExtractor graphics, Component text, int x, int y) {
        Component bold = text.copy().withStyle(ChatFormatting.BOLD);
        graphics.text(font, bold, x + (PAGE_WIDTH - font.width(bold)) / 2, y, INK, false);
    }

    /** One list row, cut short with an ellipsis when its title wraps. */
    private void drawRow(GuiGraphicsExtractor graphics, Component title, Optional<Identifier> icon, int color, int x,
            int y, boolean isSelected, boolean isHovered) {
        if (isSelected || isHovered) {
            graphics.fill(x - 2, y, x + PAGE_WIDTH + 2, y + ROW_HEIGHT - 1, isSelected ? 0x303B2A18 : 0x183B2A18);
        }
        icon.flatMap(BuiltInRegistries.ITEM::getOptional)
                .ifPresent(item -> graphics.item(new ItemStack(item), x, y + 1));
        int inset = icon.isPresent() ? 20 : 2;
        int available = PAGE_WIDTH - inset - 2;
        List<FormattedCharSequence> lines = font.split(title, available);
        if (lines.isEmpty()) return;
        FormattedCharSequence line = lines.size() == 1 ? lines.getFirst()
                : FormattedCharSequence.composite(font.split(title, available - font.width("…")).getFirst(),
                        FormattedCharSequence.forward("…", Style.EMPTY));
        graphics.text(font, line, x + inset, y + 6, color, false);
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
            case JournalPayload.Entry.DONE, JournalPayload.Entry.QUEST_DONE -> "done";
            case JournalPayload.Entry.CURRENT, JournalPayload.Entry.QUEST_ACTIVE -> "current";
            default -> "found";
        };
        lines.add(new ReadLine(Component.translatable("screen.agartha.journal.state." + state)
                .withStyle(ChatFormatting.ITALIC).getVisualOrderText(), current(entry) ? GOAL : MUTED));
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
        if (tab == TAB_RITUALS) {
            int visible = PAGE_BOTTOM - PAGE_TOP - ritualReadTop();
            return Math.max(0, ritualRows.stream().mapToInt(RitualRow::height).sum() - visible);
        }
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
        drawReadScrollbar(graphics, x, top, y + PAGE_BOTTOM - PAGE_TOP, capacity, lines.size());
    }

    private record RitualRow(List<FormattedCharSequence> text, ItemStack icon, int color, int height) {}

    private void showRitual() {
        readScroll = 0;
        if (selected < 0) {
            ritualRows = List.of();
            return;
        }
        selectedRitual = selected;
        ritualRows = rituals.get(selected).lines().stream().map(line -> {
            boolean hasIcon = !line.icon().isEmpty();
            var text = font.split(line.text(), PAGE_WIDTH - (hasIcon ? 20 : 0));
            int rowHeight = Math.max(hasIcon ? 18 : 12, text.size() * LINE + 3);
            return new RitualRow(text, line.icon(), line.muted() ? MUTED : INK, rowHeight);
        }).toList();
    }

    private List<FormattedCharSequence> ritualTitle() {
        return font.split(rituals.get(selectedRitual).title().copy().withStyle(ChatFormatting.BOLD), PAGE_WIDTH);
    }

    private int ritualReadTop() {
        return ritualRows.isEmpty() ? 0 : ritualTitle().size() * LINE + 6;
    }

    private void drawRitualRecipe(GuiGraphicsExtractor graphics, int x, int y, int mouseX, int mouseY) {
        int titleY = y;
        for (FormattedCharSequence title : ritualTitle()) {
            graphics.text(font, title, x, titleY, INK, false);
            titleY += LINE;
        }
        int top = y + ritualReadTop(), bottom = y + PAGE_BOTTOM - PAGE_TOP;
        graphics.fill(x, top - 3, x + PAGE_WIDTH, top - 2, 0x403B2A18);
        graphics.enableScissor(x, top, x + PAGE_WIDTH, bottom);
        int rowY = top - readScroll;
        for (RitualRow row : ritualRows) {
            if (rowY >= bottom) break;
            if (rowY + row.height() > top) {
                int textX = x;
                if (!row.icon().isEmpty()) {
                    int iconY = rowY + (row.height() - 16) / 2;
                    graphics.item(row.icon(), x, iconY);
                    if (mouseX >= x && mouseX < x + 16 && mouseY >= Math.max(iconY, top)
                            && mouseY < Math.min(iconY + 16, bottom)) {
                        graphics.setTooltipForNextFrame(font, List.of(row.icon().getHoverName()), Optional.empty(), mouseX, mouseY);
                    }
                    textX += 20;
                }
                int textY = rowY + (row.height() - row.text().size() * LINE) / 2;
                for (FormattedCharSequence line : row.text()) {
                    graphics.text(font, line, textX, textY, row.color(), false);
                    textY += LINE;
                }
            }
            rowY += row.height();
        }
        graphics.disableScissor();
        drawReadScrollbar(graphics, x, top, bottom, bottom - top, ritualRows.stream().mapToInt(RitualRow::height).sum());
    }

    private void drawReadScrollbar(GuiGraphicsExtractor graphics, int x, int top, int bottom, int visible, int total) {
        if (total <= visible) return;
        int thumb = Math.max(8, (bottom - top) * visible / total);
        int thumbTop = top + (bottom - top - thumb) * readScroll / (total - visible);
        graphics.fill(x + PAGE_WIDTH + 2, top, x + PAGE_WIDTH + 4, bottom, 0x403B2A18);
        graphics.fill(x + PAGE_WIDTH + 2, thumbTop, x + PAGE_WIDTH + 4, thumbTop + thumb, 0xC09A6A12);
    }

    private void click() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }
}
