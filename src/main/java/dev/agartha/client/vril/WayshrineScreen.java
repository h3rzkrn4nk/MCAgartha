package dev.agartha.client.vril;

import dev.agartha.Agartha;
import dev.agartha.crossing.AgarthaAttachments;
import dev.agartha.item.VrilFocusItem;
import dev.agartha.item.VrilFocusItem.Kind;
import dev.agartha.item.VrilGauntletItem;
import dev.agartha.network.CopySpellsPayload;
import dev.agartha.network.SaveSpellPayload;
import dev.agartha.network.WayshrineActionPayload;
import dev.agartha.network.WayshrineStatusPayload;
import dev.agartha.registry.AgarthaMagic;
import dev.agartha.vril.Glyph;
import dev.agartha.vril.GlyphEffects;
import dev.agartha.vril.Mastery;
import dev.agartha.vril.SpellLevels;
import dev.agartha.vril.Spells;
import dev.agartha.vril.VrilBalance;
import dev.agartha.vril.VrilData;
import dev.agartha.vril.VrilPath;
import dev.agartha.vril.VrilRegistries;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Map;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
/**
 * The Wayshrine dialogue, drawn from the dialogue, ritual and HUD sprites under
 * {@code textures/gui/sprites}. Dormant: the Kindling checklist for the bowl on the shrine,
 * and the ritual's progress while it runs. Kindled: the player's Vril and corruption, and a
 * Meditate choice that holds while the dialog stays open. All state comes from the server
 * ({@link WayshrineStatusPayload}), polled while open. A kindled shrine has seven tabs.
 */
public final class WayshrineScreen extends Screen {
    private static final Identifier PANEL = sprite("dialogue/panel");
    private static final Identifier PORTRAIT = sprite("dialogue/portrait_frame");
    private static final Identifier DIVIDER = sprite("dialogue/divider");
    private static final Identifier CHOICE = sprite("dialogue/choice_normal");
    private static final Identifier CHOICE_HOVER = sprite("dialogue/choice_hover");
    private static final Identifier CHOICE_DISABLED = sprite("dialogue/choice_disabled");
    private static final Identifier SUCCESS = sprite("ritual/success");
    private static final Identifier FAILURE = sprite("ritual/failure");
    private static final Identifier PENDING = sprite("ritual/pending");
    private static final Identifier PIP_FULL = sprite("ritual/pip_full");
    private static final Identifier PIP_EMPTY = sprite("ritual/pip_empty");
    private static final Identifier PROGRESS_BACKGROUND = sprite("ritual/progress_background");
    private static final Identifier PROGRESS_FILL = sprite("ritual/progress_fill");
    private static final Identifier VRIL_ICON = sprite("hud/vril_icon");
    private static final Identifier VRIL_BACKGROUND = sprite("hud/vril_meter_background");
    private static final Identifier VRIL_PROGRESS = sprite("hud/vril_meter_progress");
    private static final Identifier CORRUPTION_ICON = sprite("hud/corruption_icon");
    private static final Identifier CORRUPTION_BACKGROUND = sprite("hud/corruption_meter_background");
    private static final Identifier CORRUPTION_PROGRESS = sprite("hud/corruption_meter_progress");

    private static final int WIDTH = 240;
    private static final int PAD = 12;
    private static final int ROW = 18;
    private static final int BUTTON_HEIGHT = 20;
    private static final int BUTTON_GAP = 4;
    private static final int METER_WIDTH = 81, METER_HEIGHT = 9;
    private static final int PROGRESS_WIDTH = 64, PROGRESS_HEIGHT = 7;
    private static final int POLL_TICKS = 10;

    private static final int INK = 0xFF3B2A18;
    private static final int MUTED = 0xFF6B5634;
    private static final int BAD = 0xFF8A2A1E;
    private static final int KINDLED = 0xFF9A6A12;
    private static final int DISABLED = 0xFF7A725F;
    private static final int MASTERY_STRENGTH = 0xFFE66B4E;
    private static final int MASTERY_COOLDOWN = 0xFF45B4D3;
    private static final int MASTERY_COST = 0xFF65B978;
    private static final int MASTERY_SPECIAL = 0xFFB381D3;

    private static final int SLOT_ROW = 16, SLOT_GAP = 2;
    private static final Identifier TAB =
        Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "textures/gui/journal/tab.png");
    private static final Identifier TAB_SELECTED =
        Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "textures/gui/journal/tab_selected.png");
    private static final int TAB_REST = 0, TAB_PATH = 1, TAB_LEVEL = 2, TAB_GLYPH = 3, TAB_INSCRIBE = 4, TAB_MASTERY = 5,
            TAB_SPELLS = 6, TAB_PROGRESS = 7, TABS = 8;
    private static final Identifier[] TAB_ICONS = {sprite("glyph/effect_cleanse"), sprite("path/keeper"),
            sprite("glyph/effect_grow"), sprite("glyph/effect_reveal"), sprite("glyph/effect_bind"),
            sprite("glyph/modifier_focus"), sprite("glyph/modifier_power"), sprite("glyph/effect_sense")};
    private static final String[] TAB_NAMES = {"rest", "path", "level", "glyph", "inscribe", "mastery", "spells", "progress"};
    private static final VrilPath[] PATHS = VrilPath.AWAKENABLE.toArray(VrilPath[]::new);
    private static final int TAB_WIDTH = 28, TAB_HEIGHT = 24, TAB_GAP = 2;
    /** How far a tab reaches down over the panel's top edge. */
    private static final int TAB_OVERLAP = 3;
    /** A kindled shrine's open tab, one of the TAB_ constants. */
    private int tab = TAB_REST;
    /** The mouse position this frame, for hover states inside the body. */
    private int mouseX, mouseY;

    private record Choice(Component label, boolean enabled, Runnable action) {}

    /** A Path the player chose to awaken or reopen while two are active: the Paths tab then asks
     *  which active Path to quiet. Null when nothing waits. */
    private @Nullable VrilPath pendingPath;
    /** Whether {@link #pendingPath} is a reopening (rather than an awakening). */
    private boolean pendingReopen;
    /** The Inscribe tab's Gauntlet menu is open: pick which of its spells the prepared spell replaces. */
    private boolean gauntletMenu;
    private boolean copyMenu;
    private @Nullable Kind copyTarget;
    /** The glyph selected on the Mastery tab, or null. */
    private @Nullable Identifier masteryGlyph;
    /** The upgrade selected for confirmation, or null while choosing. */
    private Mastery.@Nullable Choice masteryChoice;
    /** Mastery rows drawn this frame, for clicks and tooltips. */
    private final List<MasteryRow> masteryRows = new ArrayList<>();
    /** The glyph selected on the Spell levels tab, or null. */
    private @Nullable Identifier spellGlyph;
    /** Spell-level rows drawn this frame, for clicks and tooltips. */
    private final List<MasteryRow> spellRows = new ArrayList<>();

    /** A glyph's row on the Mastery tab as last drawn, {@code height} tall. */
    private record MasteryRow(Identifier id, Glyph glyph, int x, int y, int height) {}

    private final BlockPos pos;
    private WayshrineStatusPayload status;
    /** Ticks since {@link #status} arrived, to advance its timers between polls. */
    private int age;
    private int panelX, panelY, panelHeight;
    private List<Choice> choices = List.of();

    private WayshrineScreen(WayshrineStatusPayload status) {
        super(Component.translatable(status.shrineType().key()));
        this.pos = status.pos();
        this.status = status;
    }

    private static Identifier sprite(String path) {
        return Identifier.fromNamespaceAndPath(Agartha.MOD_ID, path);
    }

    /** Client handler for {@link WayshrineStatusPayload}: opens or refreshes the dialog. */
    public static void onStatus(WayshrineStatusPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof WayshrineScreen screen && screen.pos.equals(payload.pos())) {
            if (!payload.present()) screen.onClose();
            else screen.update(payload);
        } else if (payload.open() && payload.present() && minecraft.screen == null && minecraft.player != null) {
            minecraft.setScreen(new WayshrineScreen(payload));
        }
    }

    private void update(WayshrineStatusPayload payload) {
        status = payload;
        age = 0;
    }

    private static void send(BlockPos pos, int action) {
        ClientPacketDistributor.sendToServer(new WayshrineActionPayload(pos, action));
    }

    private static void send(BlockPos pos, int action, VrilPath path) {
        ClientPacketDistributor.sendToServer(new WayshrineActionPayload(pos, action, path.ordinal()));
    }

    private static void send(BlockPos pos, int action, VrilPath path, VrilPath quiet) {
        ClientPacketDistributor.sendToServer(new WayshrineActionPayload(pos, action, path.ordinal(), quiet.ordinal(),
                WayshrineActionPayload.NO_GLYPH));
    }

    private static Component pathName(VrilPath path) {
        return Component.translatable("screen.agartha.wayshrine.path." + path.getSerializedName());
    }

    /** Whether this player can pay for {@code tier} now (creative players always can). */
    private boolean affordable(VrilData data, int tier) {
        LocalPlayer player = minecraft.player;
        if (player == null) return false;
        if (player.getAbilities().instabuild) return true;
        return data.availableAttunement() >= VrilBalance.tierUpAttunement(tier)
                && player.experienceLevel >= VrilBalance.tierUpLevels(tier);
    }

    /** Whether this player can buy the next max-Vril widening now. */
    private boolean wideningAffordable(VrilData data) {
        int cost = VrilBalance.wideningCost(data.widenings());
        if (minecraft.player == null) return false;
        return minecraft.player.getAbilities().instabuild || data.availableAttunement() >= cost;
    }

    /** Every glyph the player's Paths still have to teach, in order: the Learn tab shows them all,
     *  brightening the ones the next lesson can be ({@link #shrineGlyphs}). */
    private List<Identifier> glyphsLeft() {
        if (minecraft.level == null) return List.of();
        return minecraft.level.registryAccess().lookup(VrilRegistries.GLYPH)
                .map(r -> debugShrine() ? Spells.debugGlyphs(r, data()) : Spells.shrineGlyphs(r, data(), teachingShrine()))
                .orElse(List.of())
                .stream().sorted(java.util.Comparator.comparing(Identifier::toString)).toList();
    }

    /** The glyphs the next lesson at this shrine can be. */
    private List<Identifier> shrineGlyphs() {
        if (minecraft.level == null) return List.of();
        return minecraft.level.registryAccess().lookup(VrilRegistries.GLYPH)
                .map(r -> debugShrine() ? Spells.debugGlyphs(r, data()) : Spells.lessonPool(r, data(), teachingShrine()))
                .orElse(List.of());
    }

    /** The creative-only Debug Wayshrine (never runs out): it teaches every glyph. */
    private boolean debugShrine() {
        return status.kindlingsLeft() == dev.agartha.network.WayshrineStatusPayload.UNLIMITED;
    }

    /** The shrine whose glyphs the Learn tab offers; null (every shrine's) under the old-behaviour option. */
    private dev.agartha.vril.@Nullable ShrineType teachingShrine() {
        return dev.agartha.config.AgarthaConfig.wayshrineTeachesAll() ? null : status.shrineType();
    }

    /** A per-shrine variant of {@code key} ({@code key.<shrine>}) when the language has one. */
    private String shrineKey(String key) {
        dev.agartha.vril.ShrineType type = status.shrineType();
        if (type == dev.agartha.vril.ShrineType.WAYSHRINE) return key;
        String variant = key + "." + type.getSerializedName();
        return net.minecraft.client.resources.language.I18n.exists(variant) ? variant : key;
    }

    private ItemStack shrineIcon() {
        return new ItemStack(switch (status.shrineType()) {
            case HOLLOW_ALTAR -> AgarthaMagic.HOLLOW_ALTAR_ITEM.get();
            case WAYSTONE -> AgarthaMagic.WAYSTONE_ITEM.get();
            case STAR_LENS -> AgarthaMagic.STAR_LENS_ITEM.get();
            default -> AgarthaMagic.WAYSHRINE_ITEM.get();
        });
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
    public void tick() {
        age++;
        if (age % POLL_TICKS == 0) send(pos, WayshrineActionPayload.REFRESH);
    }

    @Override
    public void removed() {
        if (meditating()) send(pos, WayshrineActionPayload.STOP);
    }

    private boolean meditating() {
        return status.meditationTicks() >= 0;
    }

    private int cooldownTicks() {
        return Math.max(0, status.meditationCooldown() - age);
    }

    private VrilData data() {
        LocalPlayer player = minecraft.player;
        return player == null ? new VrilData() : player.getData(AgarthaAttachments.VRIL);
    }

    // ---- Input ----

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int hitTab = tabAt(event.x(), event.y());
        if (hitTab >= 0 && event.button() == 0) {
            selectTab(hitTab);
            return true;
        }
        if (event.button() == 0 && status.lit() && tab == TAB_MASTERY && inView(event.y())) {
            for (MasteryRow row : masteryRows) {
                if (event.x() >= row.x() && event.x() < row.x() + WIDTH - 2 * PAD
                        && event.y() >= row.y() && event.y() < row.y() + row.height()) {
                    masteryGlyph = row.id();
                    masteryChoice = null;
                    scroll = 0;
                    click();
                    return true;
                }
            }
        }
        if (event.button() == 0 && status.lit() && tab == TAB_SPELLS && inView(event.y())) {
            for (MasteryRow row : spellRows) {
                if (event.x() >= row.x() && event.x() < row.x() + WIDTH - 2 * PAD
                        && event.y() >= row.y() && event.y() < row.y() + row.height()) {
                    spellGlyph = row.id();
                    scroll = 0;
                    click();
                    return true;
                }
            }
        }
        int slot = slotAt(event.x(), event.y());
        if (slot >= 0) {
            if (event.button() == 0) saveSlot(slot);
            else if (event.button() == 1) clearSlot(slot);
            return true;
        }
        if (event.button() == 0) {
            int i = choiceAt(event.x(), event.y());
            if (i >= 0 && choices.get(i).enabled()) {
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                choices.get(i).action().run();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int digit = event.getDigit();
        if (status.lit() && event.key() == GLFW.GLFW_KEY_TAB) {
            selectTab((tab + (event.hasShiftDown() ? TABS - 1 : 1)) % TABS);
            return true;
        }
        if (status.lit() && tab == TAB_INSCRIBE && digit >= 1 && digit <= VrilData.SPELL_SLOTS) {
            if (event.hasControlDown()) clearSlot(digit - 1);
            else saveSlot(digit - 1);
            return true;
        }
        return super.keyPressed(event);
    }

    private int choiceAt(double mouseX, double mouseY) {
        int x = panelX + PAD, w = WIDTH - 2 * PAD;
        int by = choicesTop();
        for (Choice c : choices) {
            int h = choiceHeight(c);
            if (mouseX >= x && mouseX < x + w && mouseY >= by && mouseY < by + h) return choices.indexOf(c);
            by += h + BUTTON_GAP;
        }
        return -1;
    }

    /** A button label's lines, wrapped to the button's width less a margin. */
    private List<FormattedCharSequence> choiceLines(Choice c) {
        return font.split(c.label(), WIDTH - 2 * PAD - 12);
    }

    /** A button's height: one line fits the standard height; longer labels wrap and grow it. */
    private int choiceHeight(Choice c) {
        int lines = choiceLines(c).size();
        return lines <= 1 ? BUTTON_HEIGHT : lines * 10 + 8;
    }

    /** All buttons' height together, gaps included. */
    private int choicesHeight(List<Choice> list) {
        int h = 0;
        for (Choice c : list) h += choiceHeight(c) + BUTTON_GAP;
        return Math.max(0, h - BUTTON_GAP);
    }

    private int choicesTop() {
        return panelY + panelHeight - PAD - choicesHeight(choices);
    }

    private List<Choice> buildChoices() {
        List<Choice> list = new ArrayList<>();
        if (status.lit() && tab == TAB_PATH) pathChoices(list, data());
        if (status.lit() && tab == TAB_MASTERY) masteryChoices(list, data());
        if (status.lit() && tab == TAB_SPELLS) spellChoices(list, data());
        if (status.lit() && tab == TAB_LEVEL) {
            VrilData data = data();
            for (VrilPath path : PATHS) {
                if (!data.awakened(path)) continue;
                int next = data.tier(path) + 1;
                if (next > VrilBalance.MAX_TIER) {
                    list.add(new Choice(Component.translatable("screen.agartha.wayshrine.level.max", pathName(path)),
                            false, () -> {}));
                } else if (tierGate(data, path, next) != null) {
                    list.add(new Choice(Component.translatable("screen.agartha.wayshrine.level.sealed", pathName(path),
                            next), false, () -> {}));
                } else {
                    // Deepening puts the shrine to sleep, so it asks for a second click like Extinguish.
                    boolean confirming = deepenArmed == path && deepenArmedUntil > age;
                    list.add(new Choice(Component.translatable(confirming ? "screen.agartha.wayshrine.level.deepen.confirm"
                            : "screen.agartha.wayshrine.level.deepen", pathName(path), next), affordable(data, next), () -> {
                        if (deepenArmed == path && deepenArmedUntil > age) {
                            deepenArmed = null;
                            send(pos, WayshrineActionPayload.LEVEL_UP, path);
                        } else {
                            deepenArmed = path;
                            deepenArmedUntil = age + EXTINGUISH_CONFIRM_TICKS;
                        }
                    }));
                }
            }
            if (data.awakened(VrilPath.NONE)) {
                int cost = VrilBalance.wideningCost(data.widenings());
                list.add(new Choice(Component.translatable("screen.agartha.wayshrine.widen",
                        VrilBalance.VRIL_PER_WIDENING, cost),
                        wideningAffordable(data), () -> send(pos, WayshrineActionPayload.WIDEN)));
            }
        }
        if (status.lit() && tab == TAB_INSCRIBE && copyMenu) {
            copyChoices(list, data());
        } else if (status.lit() && tab == TAB_INSCRIBE && gauntletMenu) {
            gauntletChoices(list, data());
        } else if (status.lit() && tab == TAB_INSCRIBE) {
            boolean hide = dev.agartha.config.AgarthaConfig.hideUnboundEffects();
            list.add(new Choice(Component.translatable(hide ? "screen.agartha.wayshrine.wheel.unbound_hidden"
                    : "screen.agartha.wayshrine.wheel.unbound_shown"), true,
                    () -> dev.agartha.config.AgarthaConfig.setHideUnboundEffects(!hide)));
            // The Vril Gauntlet's three spells: one entry opens a menu of its slots.
            if (minecraft.player != null && VrilGauntletItem.owned(minecraft.player)) {
                list.add(new Choice(Component.translatable("screen.agartha.wayshrine.gauntlet.open"),
                        !data().prepared(focus()).isEmpty(), () -> gauntletMenu = true));
            }
            list.add(new Choice(Component.translatable("screen.agartha.wayshrine.copy.open"),
                    data().hasSavedSpells(focus()), () -> copyMenu = true));
        }
        if (status.lit() && tab == TAB_GLYPH) {
            boolean canPay = data().availableAttunement() >= VrilBalance.LESSON_ATTUNEMENT
                    || (minecraft.player != null && minecraft.player.getAbilities().instabuild);
            list.add(new Choice(Component.translatable("screen.agartha.wayshrine.glyph.learn",
                    VrilBalance.LESSON_ATTUNEMENT), !shrineGlyphs().isEmpty() && canPay,
                    () -> send(pos, WayshrineActionPayload.LEARN, VrilPath.NONE)));
        }
        if (status.lit() && tab == TAB_REST) {
            int cooldown = cooldownTicks();
            if (meditating()) {
                list.add(new Choice(Component.translatable(shrineKey("screen.agartha.wayshrine.meditating")), false, () -> {}));
            } else if (cooldown > 0) {
                list.add(new Choice(Component.translatable("screen.agartha.wayshrine.rested", (cooldown + 19) / 20),
                        false, () -> {}));
            } else {
                list.add(new Choice(Component.translatable(shrineKey("screen.agartha.wayshrine.meditate")), true,
                        () -> send(pos, WayshrineActionPayload.MEDITATE)));
            }
            if (status.shrineType() == dev.agartha.vril.ShrineType.WAYSTONE) {
                list.add(new Choice(Component.translatable("screen.agartha.wayshrine.rest_here"), true,
                        () -> send(pos, WayshrineActionPayload.REST_HERE)));
            }
            list.add(new Choice(Component.translatable("screen.agartha.wayshrine.travel"), true,
                    () -> send(pos, WayshrineActionPayload.TRAVEL)));
            list.add(new Choice(Component.translatable("screen.agartha.wayshrine.name"), true,
                    () -> send(pos, WayshrineActionPayload.NAME)));
            // Putting the flame out costs a new offering to undo, so it asks for a second click.
            boolean confirming = extinguishArmedUntil > age;
            list.add(new Choice(Component.translatable(confirming ? "screen.agartha.wayshrine.extinguish.confirm"
                    : "screen.agartha.wayshrine.extinguish"), true, () -> {
                if (extinguishArmedUntil > age) {
                    extinguishArmedUntil = 0;
                    send(pos, WayshrineActionPayload.EXTINGUISH);
                } else {
                    extinguishArmedUntil = age + EXTINGUISH_CONFIRM_TICKS;
                }
            }));
        }
        list.add(new Choice(Component.translatable("screen.agartha.wayshrine.leave"), true, this::onClose));
        return list;
    }

    /** The Paths tab's buttons: awaken, reopen, make primary, or (while one waits) which Path to quiet. */
    private void pathChoices(List<Choice> list, VrilData data) {
        if (pendingPath != null) {
            VrilPath waiting = pendingPath;
            int action = pendingReopen ? WayshrineActionPayload.REOPEN : WayshrineActionPayload.AWAKEN;
            for (VrilPath quiet : data.activePaths()) {
                list.add(new Choice(Component.translatable(pendingReopen ? "screen.agartha.wayshrine.path.quiet_reopen"
                        : "screen.agartha.wayshrine.path.quiet_awaken", pathName(quiet), pathName(waiting)), true, () -> {
                    pendingPath = null;
                    send(pos, action, waiting, quiet);
                }));
            }
            list.add(new Choice(Component.translatable("screen.agartha.wayshrine.path.cancel"), true,
                    () -> pendingPath = null));
            return;
        }
        for (VrilPath path : PATHS) {
            if (!data.awakened(path)) {
                boolean here = dev.agartha.vril.Wayshrines.awakens(status.shrineType(), path, data, debugShrine());
                list.add(new Choice(Component.translatable(here ? "screen.agartha.wayshrine.path.awaken"
                        : "screen.agartha.wayshrine.path.awaken_elsewhere", pathName(path),
                        Component.translatable(dev.agartha.vril.ShrineType.of(path).key())), here,
                        () -> choosePath(data, path, false)));
            } else if (data.quieted(path)) {
                list.add(new Choice(Component.translatable("screen.agartha.wayshrine.path.reopen", pathName(path)), true,
                        () -> choosePath(data, path, true)));
            } else if (data.primary() == path) {
                list.add(new Choice(Component.translatable("screen.agartha.wayshrine.path.is_primary", pathName(path)),
                        false, () -> {}));
            } else {
                list.add(new Choice(Component.translatable("screen.agartha.wayshrine.path.make_primary", pathName(path)),
                        true, () -> send(pos, WayshrineActionPayload.PRIMARY, path)));
            }
        }
    }

    private void copyChoices(List<Choice> list, VrilData data) {
        Kind source = focus();
        if (copyTarget == null) {
            for (Kind target : Kind.values()) {
                if (target == source) continue;
                if (target == Kind.GAUNTLET && (minecraft.player == null || !VrilGauntletItem.owned(minecraft.player))) continue;
                int count = data.copyableSlots(source, target).size();
                list.add(new Choice(Component.translatable("screen.agartha.wayshrine.copy.target",
                        Component.translatable(target.nameKey()), count), count > 0, () -> copyTarget = target));
            }
        } else {
            Kind target = copyTarget;
            List<Integer> slots = data.copyableSlots(source, target);
            String numbers = String.join(", ", slots.stream().map(i -> Integer.toString(i + 1)).toList());
            list.add(new Choice(Component.translatable("screen.agartha.wayshrine.copy.confirm",
                    Component.translatable(target.nameKey()), numbers), !slots.isEmpty(), () -> {
                ClientPacketDistributor.sendToServer(new CopySpellsPayload(source, target));
                closeCopyMenu();
            }));
        }
        list.add(new Choice(Component.translatable("screen.agartha.wayshrine.path.cancel"), true, this::closeCopyMenu));
    }

    private void closeCopyMenu() {
        copyMenu = false;
        copyTarget = null;
    }

    /** The Gauntlet menu: the prepared spell goes into one of its three slots (one Modifier, no Beam
     *  or Rune; the server says if it doesn't fit), or back out. */
    private void gauntletChoices(List<Choice> list, VrilData data) {
        if (minecraft.player == null || !VrilGauntletItem.owned(minecraft.player) || data.prepared(focus()).isEmpty()) {
            gauntletMenu = false;
            return;
        }
        for (int i = 0; i < VrilBalance.GAUNTLET_LOADOUT; i++) {
            int slot = i;
            List<Identifier> held = data.gauntletSpell(slot);
            list.add(new Choice(held.isEmpty()
                    ? Component.translatable("screen.agartha.wayshrine.gauntlet.slot_empty", slot + 1)
                    : Component.translatable("screen.agartha.wayshrine.gauntlet.slot_replace", slot + 1, Spells.spellName(held)),
                    true, () -> {
                        gauntletMenu = false;
                        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(
                                new dev.agartha.network.VrilActionPayload(dev.agartha.network.VrilActionPayload.SET_GAUNTLET, slot));
                    }));
        }
        list.add(new Choice(Component.translatable("screen.agartha.wayshrine.path.cancel"), true, () -> gauntletMenu = false));
    }

    private void choosePath(VrilData data, VrilPath path, boolean reopen) {
        if (data.roomForPath()) {
            send(pos, reopen ? WayshrineActionPayload.REOPEN : WayshrineActionPayload.AWAKEN, path);
        } else {
            pendingPath = path;
            pendingReopen = reopen;
        }
    }

    /** Why the next tier of {@code path} is closed, as a translation key; null when open. */
    private @Nullable String tierGate(VrilData data, VrilPath path, int next) {
        if (minecraft.player != null && minecraft.player.getAbilities().instabuild) return null;
        if (data.quieted(path)) return "message.agartha.path.tier.quieted";
        if (next == VrilBalance.GUARDIAN_TIER && !status.guardianTierOpen()) return "message.agartha.path.tier.needs_guardian";
        if (next == VrilBalance.FACTION_TIER && !status.factionTierOpen(path)) return "message.agartha.path.tier.needs_faction";
        return null;
    }

    private @Nullable Glyph glyph(Identifier id) {
        return minecraft.level == null ? null
                : minecraft.level.registryAccess().lookup(VrilRegistries.GLYPH).map(r -> r.getValue(id)).orElse(null);
    }

    /** Known Forms and Effects, the glyphs that can be mastered, sorted by Path and name. */
    private List<Map.Entry<Identifier, Glyph>> masterable(VrilData data) {
        return allGlyphs().stream().filter(e -> data.glyphs().contains(e.getKey())
                && e.getValue().kind() != Glyph.Kind.MODIFIER).toList();
    }

    /** The Mastery tab first selects an upgrade, then requires a separate confirmation click. */
    private void masteryChoices(List<Choice> list, VrilData data) {
        if (masteryGlyph == null) {
            list.add(new Choice(Component.translatable("screen.agartha.wayshrine.mastery.choose"), false, () -> {}));
            return;
        }
        Identifier id = masteryGlyph;
        Glyph selected = glyph(id);
        if (selected == null) {
            masteryGlyph = null;
            masteryChoice = null;
            return;
        }
        int next = data.mastery(id) + 1;
        String refusal = Spells.masteryGate(data, id, glyph(id));
        boolean creative = minecraft.player != null && minecraft.player.getAbilities().instabuild;
        if (next > VrilBalance.MAX_MASTERY) {
            list.add(new Choice(Component.translatable("screen.agartha.wayshrine.mastery.max",
                    Component.translatable(Spells.glyphKey(id))), false, () -> {}));
            list.add(new Choice(Component.translatable("screen.agartha.wayshrine.mastery.back"), true,
                    () -> masteryGlyph = null));
            return;
        }
        boolean affordable = refusal == null
                && (creative || data.availableInsight() >= VrilBalance.masteryInsight(next));
        List<Mastery.Choice> eligible = Mastery.eligibleChoices(data, id, selected);
        if (masteryChoice != null && !eligible.contains(masteryChoice)) masteryChoice = null;
        if (masteryChoice != null) {
            Mastery.Choice confirmed = masteryChoice;
            list.add(new Choice(Component.translatable("screen.agartha.wayshrine.mastery.confirm",
                masteryChoiceLabel(data, id, confirmed)), affordable, () -> {
                ClientPacketDistributor.sendToServer(new WayshrineActionPayload(pos,
                        WayshrineActionPayload.MASTERY, confirmed.ordinal(), 0, id));
                masteryChoice = null;
            }));
            list.add(new Choice(Component.translatable("screen.agartha.wayshrine.mastery.back"), true,
                    () -> masteryChoice = null));
        } else {
            for (Mastery.Choice option : eligible) {
                list.add(new Choice(masteryChoiceLabel(data, id, option), affordable,
                        () -> masteryChoice = option));
            }
            if (eligible.isEmpty()) {
                list.add(new Choice(Component.translatable("screen.agartha.wayshrine.mastery.no_options"), false,
                        () -> {}));
            }
            list.add(new Choice(Component.translatable("screen.agartha.wayshrine.mastery.back"), true,
                    () -> masteryGlyph = null));
        }
    }

    /** An upgrade's name and what it does to this glyph, with the numbers before and after. */
    private Component masteryChoiceLabel(VrilData data, Identifier id, Mastery.Choice choice) {
        String choiceKey = "screen.agartha.wayshrine.mastery.choice." + choice.getSerializedName();
        return Component.translatable(choiceKey).copy()
                .withStyle(style -> style.withColor(TextColor.fromRgb(masteryColor(choice))))
                .append(Component.literal(": ").withStyle(ChatFormatting.GRAY))
                .append(masteryEffect(data, id, choice).copy().withStyle(ChatFormatting.GRAY));
    }

    private Component masteryEffect(VrilData data, Identifier id, Mastery.Choice choice) {
        Glyph glyph = glyph(id);
        if (glyph == null) return Component.empty();
        String key = "screen.agartha.wayshrine.mastery.choice." + choice.getSerializedName();
        int ranks = data.masteryCount(id, choice);
        Component name = Component.translatable(Spells.glyphKey(id));
        return switch (choice) {
            case STRENGTH -> {
                if (glyph.kind() == Glyph.Kind.FORM) {
                    yield Component.translatable(key + ".form", name, percent(Mastery.GENERIC_STRENGTH));
                }
                boolean damage = GlyphEffects.damages(id.getPath(), false);
                yield Component.translatable(key + ".effect", Component.translatable(Spells.glyphKey(id) + ".strength"),
                        number(glyph.magnitude() * Mastery.strength(ranks, damage)),
                        number(glyph.magnitude() * Mastery.strength(ranks + 1, damage)));
            }
            case COOLDOWN -> {
                double now = Math.max(VrilBalance.MIN_CAST_COOLDOWN, Mastery.baseCooldown(id, glyph))
                        * Math.pow(Mastery.GENERIC_COOLDOWN, ranks);
                yield Component.translatable(key + ".effect", number(now / 20.0),
                        number(Math.max(VrilBalance.MIN_CAST_COOLDOWN, now * Mastery.GENERIC_COOLDOWN) / 20.0));
            }
            case COST -> {
                double now = glyph.cost() * Math.pow(Mastery.GENERIC_COST, ranks);
                yield Component.translatable(key + ".effect", number(now), number(now * Mastery.GENERIC_COST));
            }
            case SPECIAL -> Component.empty();
        };
    }

    private static String number(double value) {
        return value >= 10 || Math.abs(value - Math.round(value)) < 0.05
                ? String.valueOf(Math.round(value)) : String.format(java.util.Locale.ROOT, "%.1f", value);
    }

    /** {@code factor} as the percentage it adds, such as "+44%". */
    private static String percent(double factor) {
        return "+" + Math.round((factor - 1) * 100) + "%";
    }

    private static int masteryColor(Mastery.Choice choice) {
        return switch (choice) {
            case STRENGTH -> MASTERY_STRENGTH;
            case COOLDOWN -> MASTERY_COOLDOWN;
            case COST -> MASTERY_COST;
            case SPECIAL -> MASTERY_SPECIAL;
        };
    }

    private void drawMasteryPip(GuiGraphicsExtractor graphics, int x, int y, Mastery.Choice choice) {
        if (choice == null) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, PIP_EMPTY, x, y, 8, 8);
            return;
        }
        int color = 0xFF000000 | masteryColor(choice);
        graphics.fill(x + 3, y, x + 5, y + 1, color);
        graphics.fill(x + 2, y + 1, x + 6, y + 2, color);
        graphics.fill(x + 1, y + 2, x + 7, y + 6, color);
        graphics.fill(x + 2, y + 6, x + 6, y + 7, color);
        graphics.fill(x + 3, y + 7, x + 5, y + 8, color);
    }

    private static String roman(int rank) {
        return switch (rank) { case 1 -> "I"; case 2 -> "II"; case 3 -> "III"; default -> String.valueOf(rank); };
    }

    // ---- Drawing ----

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        if (!status.lit()) tab = TAB_REST;
        if (!status.lit() || tab != TAB_INSCRIBE) slotsTop = -1;
        int minY = status.lit() ? 4 + TAB_HEIGHT - TAB_OVERLAP : 4;
        int available = height - minY - 4;
        // The panel keeps one size across tabs (the tallest), so switching doesn't move it. On a
        // short screen the header shrinks to one line, and if that is still too tall the panel
        // takes the screen's height: the buttons stay at its bottom and the text above scrolls.
        compact = false;
        int tallest = tallestPanel(graphics);
        if (tallest > available) {
            compact = true;
            tallest = tallestPanel(graphics);
        }
        panelHeight = Math.min(tallest, available);
        choices = buildChoices();
        panelX = (width - WIDTH) / 2;
        panelY = Math.max(minY, (height - panelHeight) / 2);
        viewTop = panelY + PAD;
        viewBottom = choicesTop() - 6;
        maxScroll = Math.max(0, body(graphics, 0, 0, false, mouseX, mouseY) - (viewBottom - viewTop));
        scroll = Math.clamp(scroll, 0, maxScroll);

        if (status.lit()) drawTabs(graphics, false);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, PANEL, panelX, panelY, WIDTH, panelHeight);
        if (status.lit()) drawTabs(graphics, true);
        glyphPoolTop = -1;
        progressIcons.clear();
        if (maxScroll > 0) {
            graphics.enableScissor(panelX, viewTop, panelX + WIDTH, viewBottom);
            body(graphics, panelX, viewTop - scroll, true, mouseX, mouseY);
            graphics.disableScissor();
            // A slim scroll bar at the panel's right edge.
            int track = viewBottom - viewTop, bx = panelX + WIDTH - PAD / 2 - 1;
            int thumb = Math.max(12, track * track / (track + maxScroll));
            int ty = viewTop + Math.round((track - thumb) * (scroll / (float) maxScroll));
            graphics.fill(bx, viewTop, bx + 2, viewBottom, 0x403B2A18);
            graphics.fill(bx, ty, bx + 2, ty + thumb, 0xC09A6A12);
        } else {
            body(graphics, panelX, viewTop, true, mouseX, mouseY);
        }

        int hovered = choiceAt(mouseX, mouseY);
        int bx = panelX + PAD, bw = WIDTH - 2 * PAD, by = choicesTop();
        int y = by;
        for (int i = 0; i < choices.size(); i++) {
            Choice c = choices.get(i);
            int h = choiceHeight(c);
            Identifier frame = !c.enabled() ? CHOICE_DISABLED : i == hovered ? CHOICE_HOVER : CHOICE;
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, frame, bx, y, bw, h);
            List<FormattedCharSequence> lines = choiceLines(c);
            int ty = y + (h - lines.size() * 10 + 2) / 2;
            for (FormattedCharSequence line : lines) {
                graphics.text(font, line, bx + (bw - font.width(line)) / 2, ty, c.enabled() ? INK : DISABLED, false);
                ty += 10;
            }
            y += h + BUTTON_GAP;
        }
        if (status.lit() && tab == TAB_INSCRIBE) slotTooltip(graphics, mouseX, mouseY);
        if (status.lit() && tab == TAB_GLYPH) glyphTooltip(graphics, mouseX, mouseY);
        if (status.lit() && tab == TAB_PROGRESS) progressTooltip(graphics, mouseX, mouseY);
        if (status.lit() && tab == TAB_MASTERY) masteryTooltip(graphics, mouseX, mouseY);
        if (status.lit() && tab == TAB_SPELLS) spellTooltip(graphics, mouseX, mouseY);
        int hoveredTab = tabAt(mouseX, mouseY);
        if (hoveredTab >= 0) {
            graphics.setTooltipForNextFrame(font, List.of(Component.translatable(
                    "screen.agartha.wayshrine.tab." + TAB_NAMES[hoveredTab])), Optional.empty(), mouseX, mouseY);
        }
    }

    /** Until this tick ({@link #age}) the Extinguish button waits for its confirming click. */
    private int extinguishArmedUntil;
    private static final int EXTINGUISH_CONFIRM_TICKS = 60;
    /** The Path whose Deepen button waits for its confirming click, until {@link #deepenArmedUntil}. */
    private @Nullable VrilPath deepenArmed;
    private int deepenArmedUntil;

    /** Whether the header is one line (no portrait), for short screens. */
    private boolean compact;
    /** How far the body is scrolled, and the most it can be; its visible band on screen. */
    private int scroll, maxScroll, viewTop, viewBottom;

    private int tallestPanel(GuiGraphicsExtractor graphics) {
        int tallest = panelHeight(graphics, tab);
        if (status.lit()) for (int t = 0; t < TABS; t++) tallest = Math.max(tallest, panelHeight(graphics, t));
        return tallest;
    }

    /** Whether screen row {@code y} shows body content (not scrolled out of view). */
    private boolean inView(double y) {
        return maxScroll == 0 || (y >= viewTop && y < viewBottom);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (maxScroll > 0) {
            scroll = Math.clamp(scroll - (int) Math.round(scrollY * 12), 0, maxScroll);
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    /** The panel's height on the given tab: header, body and that tab's choices. */
    private int panelHeight(GuiGraphicsExtractor graphics, int measured) {
        int was = tab;
        tab = measured;
        int bodyHeight = body(graphics, 0, 0, false, mouseX, mouseY);
        int buttons = choicesHeight(buildChoices());
        tab = was;
        return PAD + bodyHeight + 6 + buttons + PAD;
    }

    // ---- Tabs (kindled shrine only) ----

    private int tabX(int tab) {
        // Centred: eight tabs are wider than the panel's text column.
        return panelX + (WIDTH - TABS * (TAB_WIDTH + TAB_GAP) + TAB_GAP) / 2 + tab * (TAB_WIDTH + TAB_GAP);
    }

    private int tabY() {
        return panelY - TAB_HEIGHT + TAB_OVERLAP;
    }

    /** Draws the unselected tabs (behind the panel) or the selected one (over its edge). */
    private void drawTabs(GuiGraphicsExtractor graphics, boolean selected) {
        for (int t = 0; t < TABS; t++) {
            boolean isSelected = t == tab;
            if (isSelected != selected) continue;
            int x = tabX(t), y = tabY() + (isSelected ? 0 : 2);
            graphics.blit(RenderPipelines.GUI_TEXTURED, isSelected ? TAB_SELECTED : TAB, x, y, 0, 0,
                    TAB_WIDTH, TAB_HEIGHT, TAB_WIDTH, TAB_HEIGHT, TAB_WIDTH, TAB_HEIGHT);
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, TAB_ICONS[t],
                    x + (TAB_WIDTH - 16) / 2, y + 4, 16, 16, isSelected ? 1F : 0.6F);
        }
    }

    private int tabAt(double x, double y) {
        if (!status.lit()) return -1;
        for (int t = 0; t < TABS; t++) {
            int tx = tabX(t), ty = tabY();
            if (x >= tx && x < tx + TAB_WIDTH && y >= ty && y < ty + TAB_HEIGHT - TAB_OVERLAP) return t;
        }
        return -1;
    }

    private void selectTab(int selected) {
        if (tab == selected) return;
        scroll = 0;
        extinguishArmedUntil = 0;
        deepenArmed = null;
        pendingPath = null;
        gauntletMenu = false;
        closeCopyMenu();
        if (selected != TAB_MASTERY) {
            masteryGlyph = null;
            masteryChoice = null;
        }
        if (selected != TAB_SPELLS) spellGlyph = null;
        tab = selected;
        click();
    }

    /** The header's state: kindled or dormant, and how many Kindlings the shrine has left for life. */
    private Component stateLine() {
        Component state = Component.translatable(status.lit()
                ? "screen.agartha.wayshrine.kindled" : "screen.agartha.wayshrine.dormant");
        // An unrolled shrine's lifetime is decided by its first Kindling's offering.
        if (status.kindlingsLeft() < 0) return Component.translatable("screen.agartha.wayshrine.state_unknown", state);
        if (status.kindlingsLeft() == dev.agartha.network.WayshrineStatusPayload.UNLIMITED) {
            return Component.translatable("screen.agartha.wayshrine.state_unlimited", state);
        }
        return Component.translatable("screen.agartha.wayshrine.state_left", state, status.kindlingsLeft());
    }

    /** Lays out (and, if {@code draw}, draws) the header and body from {@code top}; returns its height. */
    private int body(GuiGraphicsExtractor graphics, int x0, int top, boolean draw, int mouseX, int mouseY) {
        int inner = WIDTH - 2 * PAD;
        int left = x0 + PAD;
        int y = top;

        // Header: the shrine in the portrait frame, its name and state. When compact, the two share a line
        // if both fit (a dormant shrine's state is long), or else the state goes below the name.
        Component state = stateLine();
        int stateColor = status.lit() ? KINDLED : MUTED;
        boolean oneLine = font.width(title) + 8 + font.width(state) <= inner;
        if (compact) {
            if (draw) {
                graphics.text(font, title, left, y, INK, false);
                if (oneLine) graphics.text(font, state, left + inner - font.width(state), y, stateColor, false);
            }
            y = oneLine ? y + 12 : paragraph(graphics, state, left, y + 10, inner, stateColor, draw) + 2;
        } else if (draw) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, PORTRAIT, left, y, 40, 40);
            graphics.pose().pushMatrix();
            graphics.pose().translate(left + 4, y + 4);
            graphics.pose().scale(2F, 2F);
            graphics.fakeItem(shrineIcon(), 0, 0);
            graphics.pose().popMatrix();
            graphics.text(font, title, left + 48, y + 8, INK, false);
            paragraph(graphics, state, left + 48, y + 22, inner - 48, stateColor, true);
        }
        if (!compact) y += 44;

        // Paths, Inscribe, Level up, Mastery and Spell levels speak for themselves: no intro text above them.
        boolean intro = !status.lit() || (tab != TAB_PATH && tab != TAB_INSCRIBE && tab != TAB_LEVEL
                && tab != TAB_MASTERY && tab != TAB_SPELLS);
        if (intro) {
            y = paragraph(graphics, Component.translatable(!status.lit() ? shrineKey("screen.agartha.wayshrine.dormant.text")
                    : tab == TAB_REST ? shrineKey("screen.agartha.wayshrine.lit.text")
                    : "screen.agartha.wayshrine." + TAB_NAMES[tab] + ".text", VrilBalance.LESSON_ATTUNEMENT), left, y,
                    inner, MUTED, draw);
            y += 2;
            if (draw) graphics.blitSprite(RenderPipelines.GUI_TEXTURED, DIVIDER, x0 + (WIDTH - 96) / 2, y, 96, 7);
            y += 11;
        }

        return (status.lit() ? kindled(graphics, left, y, inner, draw) : dormant(graphics, left, y, inner, draw,
                mouseX, mouseY)) - top;
    }

    private int kindled(GuiGraphicsExtractor graphics, int left, int y, int inner, boolean draw) {
        VrilData data = data();
        switch (tab) {
            case TAB_INSCRIBE -> { return slots(graphics, left, y, inner, draw, data); }
            case TAB_PATH -> { return paths(graphics, left, y, inner, draw, data); }
            case TAB_LEVEL -> { return levels(graphics, left, y, inner, draw, data); }
            case TAB_GLYPH -> { return glyphs(graphics, left, y, inner, draw, data); }
            case TAB_PROGRESS -> { return progress(graphics, left, y, inner, draw, data); }
            case TAB_MASTERY -> { return mastery(graphics, left, y, inner, draw, data); }
            case TAB_SPELLS -> { return spellLevels(graphics, left, y, inner, draw, data); }
            default -> { }
        }
        y = meterRow(graphics, left, y, VRIL_ICON, VRIL_BACKGROUND, VRIL_PROGRESS, data.vril() / data.maxVril(),
                Component.literal(VrilBalance.formatVril(data.vril()) + " / " + VrilBalance.formatVril(data.maxVril())), draw);
        if (data.corruption() > 0F) {
            y = meterRow(graphics, left, y, CORRUPTION_ICON, CORRUPTION_BACKGROUND, CORRUPTION_PROGRESS,
                    data.corruption(), Component.literal(Math.round(data.corruption() * 100) + "%"), draw);
        }
        if (meditating()) {
            float progress = Math.clamp((status.meditationTicks() + age) / (float) VrilBalance.MEDITATION_TICKS, 0F, 1F);
            y = progressRow(graphics, left, y, inner, Component.translatable(shrineKey("screen.agartha.wayshrine.meditating")),
                    progress, draw);
        }
        y += 2;
        return paragraph(graphics, Component.translatable("screen.agartha.wayshrine.crouch_hint"), left, y, inner,
                DISABLED, draw);
    }

    // ---- Paths, tiers and glyphs (kindled shrine) ----

    /** One line per Path: its icon, name and whether it is awake (and at which tier). */
    private int paths(GuiGraphicsExtractor graphics, int left, int y, int inner, boolean draw, VrilData data) {
        if (pendingPath != null) {
            y = paragraph(graphics, Component.translatable(pendingReopen ? "screen.agartha.wayshrine.path.limit_reopen"
                    : "screen.agartha.wayshrine.path.limit_awaken", pathName(pendingPath), VrilBalance.MAX_ACTIVE_PATHS),
                    left, y, inner, BAD, draw) + 6;
        }
        for (VrilPath path : PATHS) {
            boolean active = data.active(path);
            boolean quieted = data.quieted(path);
            Component state = !data.awakened(path) ? Component.translatable("screen.agartha.wayshrine.path.dormant")
                    : quieted ? Component.translatable("screen.agartha.wayshrine.path.quieted", data.tier(path))
                    : data.primary() == path ? Component.translatable("screen.agartha.wayshrine.path.primary", data.tier(path))
                    : Component.translatable("screen.agartha.wayshrine.path.tier", data.tier(path));
            if (draw) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite("path/" + path.getSerializedName()),
                        left, y, 16, 16, active ? 1F : quieted ? 0.4F : 0.6F);
                graphics.text(font, pathName(path), left + 20, y + 1, INK, false);
                graphics.text(font, state, left + inner - font.width(state), y + 1,
                        active ? KINDLED : DISABLED, false);
            }
            y += 11;
            y = paragraph(graphics, Component.translatable("screen.agartha.wayshrine.path." + path.getSerializedName()
                    + ".desc"), left + 20, y, inner - 20, MUTED, draw);
            y += 4;
        }
        return y;
    }

    /** What the player can spend, then each awakened Path's next tier and its price. */
    private int levels(GuiGraphicsExtractor graphics, int left, int y, int inner, boolean draw, VrilData data) {
        LocalPlayer player = minecraft.player;
        int levels = player == null ? 0 : player.experienceLevel;
        if (draw) {
            graphics.text(font, Component.translatable("screen.agartha.wayshrine.level.attunement",
                    data.availableAttunement()), left, y, INK, false);
            graphics.text(font, Component.translatable("screen.agartha.wayshrine.level.experience", levels),
                    left, y + 11, INK, false);
        }
        y += 26;
        boolean any = false;
        for (VrilPath path : PATHS) {
            if (!data.awakened(path)) continue;
            any = true;
            int next = data.tier(path) + 1;
            Component label;
            Identifier icon;
            String gate = next > VrilBalance.MAX_TIER ? null : tierGate(data, path, next);
            if (next > VrilBalance.MAX_TIER) {
                label = Component.translatable("screen.agartha.wayshrine.level.at_max", pathName(path), data.tier(path));
                icon = SUCCESS;
            } else if (gate != null) {
                label = Component.translatable("screen.agartha.wayshrine.level.gated", pathName(path), next,
                        Component.translatable(gate, pathName(path), next));
                icon = FAILURE;
            } else {
                label = Component.translatable("screen.agartha.wayshrine.level.cost", pathName(path), next,
                        VrilBalance.tierUpAttunement(next), VrilBalance.tierUpLevels(next));
                icon = affordable(data, next) ? SUCCESS : FAILURE;
            }
            if (draw) graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite("path/" + path.getSerializedName()),
                    left, y, 16, 16);
            y = checkRow(graphics, left + 18, y, inner - 18, icon, label, 0, 0, draw);
        }
        if (!any) {
            y = paragraph(graphics, Component.translatable("screen.agartha.wayshrine.no_path"), left, y, inner, BAD, draw);
        } else {
            int cost = VrilBalance.wideningCost(data.widenings());
            Component label = Component.translatable("screen.agartha.wayshrine.widen.cost",
                    VrilBalance.formatVril(data.maxVril()),
                    VrilBalance.formatVril(data.maxVril() + VrilBalance.VRIL_PER_WIDENING), cost);
            if (draw) graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite("hud/vril_icon"), left, y, 16, 16);
            y = checkRow(graphics, left + 18, y, inner - 18, wideningAffordable(data) ? SUCCESS : FAILURE,
                    label, 0, 0, draw);
        }
        return y;
    }

    /** The glyphs the flame could choose from, then the warning that the shrine sleeps after. */
    private int glyphs(GuiGraphicsExtractor graphics, int left, int y, int inner, boolean draw, VrilData data) {
        if (!data.awakened(VrilPath.NONE)) {
            return paragraph(graphics, Component.translatable("screen.agartha.wayshrine.no_path"), left, y, inner, BAD, draw);
        }
        List<Identifier> pool = glyphsLeft();
        List<Identifier> next = shrineGlyphs();
        if (pool.isEmpty() || next.isEmpty()) {
            return paragraph(graphics, Component.translatable("screen.agartha.wayshrine.glyph.none"), left, y, inner,
                    DISABLED, draw);
        }
        y = paragraph(graphics, Component.translatable("screen.agartha.wayshrine.glyph.pool", pool.size()),
                left, y, inner, INK, draw) + 2;
        if (draw) {
            glyphPoolTop = y;
            Optional<Registry<Glyph>> registry = minecraft.level == null ? Optional.empty()
                    : minecraft.level.registryAccess().lookup(VrilRegistries.GLYPH);
            int perRow = glyphsPerRow();
            for (int i = 0; i < pool.size(); i++) {
                Identifier id = pool.get(i);
                int x = left + (i % perRow) * 20, gy = y + (i / perRow) * 20;
                Glyph g = registry.map(r -> r.getValue(id)).orElse(null);
                if (g != null) {
                    boolean castable = data.tier(g.path()) >= g.tier();
                    boolean candidate = next.contains(id);
                    graphics.blitSprite(RenderPipelines.GUI_TEXTURED, g.icon(), x, gy, 16, 16,
                            candidate ? (castable ? 1F : 0.6F) : 0.3F);
                    if (candidate) graphics.fill(x, gy + 17, x + 16, gy + 18, KINDLED);
                }
            }
        }
        // The icons wrap onto as many rows as the pool needs.
        y += ((pool.size() + glyphsPerRow() - 1) / glyphsPerRow()) * 20 + 2;
        if (draw) graphics.blitSprite(RenderPipelines.GUI_TEXTURED, FAILURE, left, y, 16, 16);
        int after = paragraph(graphics, Component.translatable("screen.agartha.wayshrine.glyph.warning"), left + 20, y + 4,
                inner - 20, BAD, draw);
        return Math.max(after, y + ROW);
    }

    /** How many 16 px glyph icons (20 px apart) fit across the panel. */
    private static int glyphsPerRow() {
        return Math.max(1, (WIDTH - 2 * PAD + 4) / 20);
    }

    /** Top of the glyph pool icons as last drawn. */
    private int glyphPoolTop = -1;

    private void glyphTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (glyphPoolTop < 0 || mouseY < glyphPoolTop || !inView(mouseY)) return;
        List<Identifier> pool = glyphsLeft();
        int dx = mouseX - (panelX + PAD), dy = mouseY - glyphPoolTop;
        if (dx < 0 || dx % 20 >= 16 || dy % 20 >= 16 || dx / 20 >= glyphsPerRow()) return;
        int i = (dy / 20) * glyphsPerRow() + dx / 20;
        if (i >= pool.size()) return;
        Identifier id = pool.get(i);
        Glyph g = minecraft.level == null ? null
                : minecraft.level.registryAccess().lookup(VrilRegistries.GLYPH).map(r -> r.getValue(id)).orElse(null);
        if (g == null) return;
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(Spells.glyphKey(id)).withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("screen.agartha.wayshrine.glyph.of_tier", pathName(g.path()), g.tier())
                .withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(Spells.glyphKey(id) + ".desc"));
        if (data().tier(g.path()) < g.tier()) {
            lines.add(Component.translatable("screen.agartha.wayshrine.glyph.not_yet", g.tier()).withStyle(ChatFormatting.RED));
        }
        lines.add(Component.translatable(shrineGlyphs().contains(id) ? "screen.agartha.wayshrine.glyph.next"
                : "screen.agartha.wayshrine.glyph.later").withStyle(ChatFormatting.DARK_AQUA));
        graphics.setTooltipForNextFrame(font, lines, Optional.empty(), mouseX, mouseY);
    }

    // ---- Mastery (kindled shrine) ----

    /** Insight to spend, then one row per known Form and Effect with its rank pips. */
    private int mastery(GuiGraphicsExtractor graphics, int left, int y, int inner, boolean draw, VrilData data) {
        if (draw) masteryRows.clear();
        if (draw) {
            graphics.text(font, Component.translatable("screen.agartha.wayshrine.mastery.insight",
                    data.availableInsight(), data.insight()), left, y, INK, false);
        }
        y += 14;
        List<Map.Entry<Identifier, Glyph>> glyphs = masterable(data);
        if (glyphs.isEmpty()) {
            return paragraph(graphics, Component.translatable("screen.agartha.wayshrine.mastery.none"), left, y, inner,
                    DISABLED, draw);
        }
        if (masteryGlyph != null && glyphs.stream().noneMatch(e -> e.getKey().equals(masteryGlyph))) masteryGlyph = null;
        if (masteryGlyph != null) {
            Identifier id = masteryGlyph;
            Glyph selected = glyph(id);
            if (selected == null) {
                masteryGlyph = null;
                masteryChoice = null;
            } else {
                int rank = data.mastery(id);
                if (draw) {
                    graphics.blitSprite(RenderPipelines.GUI_TEXTURED, selected.icon(), left, y, 16, 16);
                    graphics.text(font, Component.translatable(Spells.glyphKey(id)), left + 20, y + 2, INK, false);
                    for (int r = 0; r < VrilBalance.MAX_MASTERY; r++) {
                        drawMasteryPip(graphics, left + inner - (VrilBalance.MAX_MASTERY - r) * 9, y + 2,
                            data.masteryChoice(id, r + 1));
                    }
                }
                y += 20;
                y = paragraph(graphics, Component.translatable(Spells.glyphKey(id) + ".desc"), left, y, inner,
                        MUTED, draw) + 2;
                int next = rank + 1;
                if (next > VrilBalance.MAX_MASTERY) {
                    y = paragraph(graphics, Component.translatable("screen.agartha.wayshrine.mastery.done"), left,
                            y, inner, KINDLED, draw);
                } else {
                    y = paragraph(graphics, Component.translatable("screen.agartha.wayshrine.mastery.rank_cost",
                            roman(next), VrilBalance.masteryInsight(next)), left, y, inner, INK, draw) + 2;
                    String refusal = Spells.masteryGate(data, id, selected);
                    if (refusal != null && (minecraft.player == null || !minecraft.player.getAbilities().instabuild)) {
                        y = paragraph(graphics, Component.translatable(refusal, Component.translatable(Spells.glyphKey(id)),
                                VrilBalance.masteryTier(next), roman(next)), left, y, inner, BAD, draw) + 2;
                    }
                    List<Mastery.Choice> options = Mastery.eligibleChoices(data, id, selected);
                    if (options.isEmpty()) {
                        y = paragraph(graphics, Component.translatable("screen.agartha.wayshrine.mastery.no_options"),
                                left, y, inner, DISABLED, draw);
                    } else {
                        for (Mastery.Choice option : options) {
                            y = paragraph(graphics, masteryChoiceLabel(data, id, option), left, y, inner,
                                    option == masteryChoice ? KINDLED : MUTED, draw) + 1;
                        }
                    }
                    if (masteryChoice != null) {
                        y = paragraph(graphics, Component.translatable("screen.agartha.wayshrine.mastery.confirm.prompt"),
                                left, y + 2, inner, KINDLED, draw);
                    }
                }
                y += 2;
                return paragraph(graphics, Component.translatable("screen.agartha.wayshrine.mastery.hint"), left, y,
                        inner, DISABLED, draw);
            }
        }
        for (Map.Entry<Identifier, Glyph> e : glyphs) {
            int rank = data.mastery(e.getKey());
            Component next = rank >= VrilBalance.MAX_MASTERY
                    ? Component.translatable("screen.agartha.wayshrine.mastery.done")
                    : Component.translatable("screen.agartha.wayshrine.mastery.next", roman(rank + 1),
                            Component.translatable("screen.agartha.wayshrine.mastery.choose_upgrade"));
            int lineTop = y + 12;
            int height = Math.max(ROW, paragraph(graphics, next, left + 20, lineTop, inner - 20, MUTED, false) - y + 3);
            if (draw) {
                boolean selected = e.getKey().equals(masteryGlyph);
                boolean usable = Spells.usable(data, e.getValue());
                if (selected) graphics.fill(left - 2, y - 2, left + inner + 2, y + height - 2, 0x40FFD27A);
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, e.getValue().icon(), left, y, 16, 16, usable ? 1F : 0.4F);
                graphics.text(font, Component.translatable(Spells.glyphKey(e.getKey())), left + 20, y + 2,
                        usable ? INK : DISABLED, false);
                for (int r = 0; r < VrilBalance.MAX_MASTERY; r++) {
                    drawMasteryPip(graphics, left + inner - (VrilBalance.MAX_MASTERY - r) * 9, y + 2,
                        data.masteryChoice(e.getKey(), r + 1));
                }
                paragraph(graphics, next, left + 20, lineTop, inner - 20, rank >= VrilBalance.MAX_MASTERY ? KINDLED
                        : MUTED, true);
                masteryRows.add(new MasteryRow(e.getKey(), e.getValue(), left, y, height));
            }
            y += height;
        }
        y += 2;
        return paragraph(graphics, Component.translatable("screen.agartha.wayshrine.mastery.hint",
                VrilBalance.CHAPTER_INSIGHT, VrilBalance.BOSS_INSIGHT), left, y, inner, DISABLED, draw);
    }

    private void masteryTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (!inView(mouseY)) return;
        for (MasteryRow row : masteryRows) {
            if (mouseX >= row.x() && mouseX < row.x() + 16 && mouseY >= row.y() && mouseY < row.y() + 16) {
                List<Component> lines = new ArrayList<>();
                lines.add(Component.translatable(Spells.glyphKey(row.id())).withStyle(ChatFormatting.GOLD));
                lines.add(Component.translatable("screen.agartha.wayshrine.glyph.of_tier", pathName(row.glyph().path()),
                        row.glyph().tier()).withStyle(ChatFormatting.GRAY));
                lines.add(Component.translatable(Spells.glyphKey(row.id()) + ".desc"));
                int rank = data().mastery(row.id());
                for (int r = 1; r <= VrilBalance.MAX_MASTERY; r++) {
                    if (r > rank) break;
                    Mastery.Choice choice = data().masteryChoice(row.id(), r);
                    if (choice == null || choice == Mastery.Choice.SPECIAL) continue;
                    lines.add(Component.translatable("screen.agartha.wayshrine.mastery.rank", roman(r),
                            Component.translatable("screen.agartha.wayshrine.mastery.choice." + choice.getSerializedName())
                                    .withStyle(style -> style.withColor(TextColor.fromRgb(masteryColor(choice)))))
                            .withStyle(ChatFormatting.GOLD));
                }
                graphics.setTooltipForNextFrame(font, lines, Optional.empty(), mouseX, mouseY);
                return;
            }
        }
    }

    // ---- Spell levels (kindled shrine) ----

    /** The player's experience levels, then one row per known Form and Effect with its level pips;
     *  a selected glyph shows its strength and its two specials. */
    private int spellLevels(GuiGraphicsExtractor graphics, int left, int y, int inner, boolean draw, VrilData data) {
        if (draw) spellRows.clear();
        int xp = minecraft.player == null ? 0 : minecraft.player.experienceLevel;
        if (draw) {
            graphics.text(font, Component.translatable("screen.agartha.wayshrine.spells.xp", xp), left, y, INK, false);
        }
        y += 14;
        List<Map.Entry<Identifier, Glyph>> glyphs = masterable(data);
        if (glyphs.isEmpty()) {
            return paragraph(graphics, Component.translatable("screen.agartha.wayshrine.spells.none"), left, y, inner,
                    DISABLED, draw);
        }
        if (spellGlyph != null && glyphs.stream().noneMatch(e -> e.getKey().equals(spellGlyph))) spellGlyph = null;
        Glyph selected = spellGlyph == null ? null : glyph(spellGlyph);
        if (selected != null) {
            Identifier id = spellGlyph;
            int level = data.spellLevel(id);
            if (draw) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, selected.icon(), left, y, 16, 16);
                graphics.text(font, Component.translatable(Spells.glyphKey(id)), left + 20, y + 2, INK, false);
                drawLevelPips(graphics, left + inner - SpellLevels.MAX_LEVEL * 6, y + 4, level);
            }
            y += 20;
            y = paragraph(graphics, Component.translatable(Spells.glyphKey(id) + ".desc"), left, y, inner, MUTED, draw) + 2;
            // Strength only where it does something (not for Satchel, Steed, Recall and the like).
            boolean strengthens = Mastery.strengthens(id, selected);
            y = paragraph(graphics, strengthens
                    ? Component.translatable("screen.agartha.wayshrine.spells.level", level, SpellLevels.MAX_LEVEL,
                            percent(SpellLevels.strength(level)))
                    : Component.translatable("screen.agartha.wayshrine.spells.level.plain", level, SpellLevels.MAX_LEVEL),
                    left, y, inner, INK, draw) + 2;
            for (int special : new int[] {SpellLevels.FIRST_SPECIAL, SpellLevels.SECOND_SPECIAL}) {
                boolean unlocked = level >= special;
                y = paragraph(graphics, Component.translatable(unlocked ? "screen.agartha.wayshrine.spells.special.unlocked"
                        : "screen.agartha.wayshrine.spells.special.locked", special,
                        Component.translatable(Spells.glyphKey(id) + ".special." + special)), left, y, inner,
                        unlocked ? KINDLED : MUTED, draw) + 2;
            }
            if (level < SpellLevels.MAX_LEVEL) {
                y = paragraph(graphics, strengthens
                        ? Component.translatable("screen.agartha.wayshrine.spells.next", level + 1,
                                SpellLevels.xpCost(level + 1), percent(SpellLevels.strength(level + 1)))
                        : Component.translatable("screen.agartha.wayshrine.spells.next.plain", level + 1,
                                SpellLevels.xpCost(level + 1)), left, y, inner, INK, draw) + 2;
                String refusal = SpellLevels.gate(data, id, selected);
                if (refusal != null) {
                    y = paragraph(graphics, Component.translatable(refusal, Component.translatable(Spells.glyphKey(id))),
                            left, y, inner, BAD, draw) + 2;
                }
            } else {
                y = paragraph(graphics, Component.translatable("screen.agartha.wayshrine.spells.done"), left, y, inner,
                        KINDLED, draw) + 2;
            }
            return y;
        }
        // Spells being raised (levels 2 to 9) first, then the untouched ones (level 1), and the
        // finished ones (level 10) last; the usual glyph order holds within each group.
        List<Map.Entry<Identifier, Glyph>> ordered = new ArrayList<>(glyphs);
        ordered.sort(java.util.Comparator.comparingInt(e -> spellGroup(data.spellLevel(e.getKey()))));
        for (Map.Entry<Identifier, Glyph> e : ordered) {
            int level = data.spellLevel(e.getKey());
            Component next = level >= SpellLevels.MAX_LEVEL
                    ? Component.translatable("screen.agartha.wayshrine.spells.done")
                    : Component.translatable("screen.agartha.wayshrine.spells.row", level + 1, SpellLevels.xpCost(level + 1));
            int lineTop = y + 12;
            int height = Math.max(ROW, paragraph(graphics, next, left + 20, lineTop, inner - 20, MUTED, false) - y + 3);
            if (draw) {
                boolean usable = Spells.usable(data, e.getValue());
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, e.getValue().icon(), left, y, 16, 16, usable ? 1F : 0.4F);
                graphics.text(font, Component.translatable(Spells.glyphKey(e.getKey())), left + 20, y + 2,
                        usable ? INK : DISABLED, false);
                drawLevelPips(graphics, left + inner - SpellLevels.MAX_LEVEL * 6, y + 4, level);
                paragraph(graphics, next, left + 20, lineTop, inner - 20,
                        level >= SpellLevels.MAX_LEVEL ? KINDLED : MUTED, true);
                spellRows.add(new MasteryRow(e.getKey(), e.getValue(), left, y, height));
            }
            y += height;
        }
        y += 2;
        return y;
    }

    /** Ten small pips, filled up to {@code level}; the special levels 5 and 10 are gold. */
    private static void drawLevelPips(GuiGraphicsExtractor graphics, int x, int y, int level) {
        for (int l = 1; l <= SpellLevels.MAX_LEVEL; l++) {
            boolean special = l == SpellLevels.FIRST_SPECIAL || l == SpellLevels.SECOND_SPECIAL;
            int px = x + (l - 1) * 6;
            graphics.fill(px, y, px + 5, y + 5, 0xFF5A4A30);
            if (l <= level) graphics.fill(px + 1, y + 1, px + 4, y + 4, special ? 0xFFFFC94A : 0xFF8FD3E8);
            else if (special) graphics.fill(px + 2, y + 2, px + 3, y + 3, 0xFFFFC94A);
        }
    }

    /** Where a spell sits in the Spell levels list: 0 levels 2 to 9, 1 level 1, 2 the highest level. */
    static int spellGroup(int level) {
        return level >= SpellLevels.MAX_LEVEL ? 2 : level <= 1 ? 1 : 0;
    }

    private void spellChoices(List<Choice> list, VrilData data) {
        Glyph selected = spellGlyph == null ? null : glyph(spellGlyph);
        if (selected == null) {
            spellGlyph = null;
            list.add(new Choice(Component.translatable("screen.agartha.wayshrine.spells.choose"), false, () -> {}));
            return;
        }
        Identifier id = spellGlyph;
        int next = data.spellLevel(id) + 1;
        if (next <= SpellLevels.MAX_LEVEL) {
            int cost = SpellLevels.xpCost(next);
            boolean creative = minecraft.player != null && minecraft.player.getAbilities().instabuild;
            boolean affordable = SpellLevels.gate(data, id, selected) == null
                    && (creative || minecraft.player != null && minecraft.player.experienceLevel >= cost);
            list.add(new Choice(Component.translatable("screen.agartha.wayshrine.spells.raise", next, cost), affordable,
                    () -> ClientPacketDistributor.sendToServer(new WayshrineActionPayload(pos,
                            WayshrineActionPayload.SPELL_LEVEL, 0, 0, id))));
        }
        list.add(new Choice(Component.translatable("screen.agartha.wayshrine.mastery.back"), true, () -> spellGlyph = null));
    }

    private void spellTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (!inView(mouseY)) return;
        for (MasteryRow row : spellRows) {
            if (mouseX >= row.x() && mouseX < row.x() + 16 && mouseY >= row.y() && mouseY < row.y() + 16) {
                int level = data().spellLevel(row.id());
                List<Component> lines = new ArrayList<>();
                lines.add(Component.translatable(Spells.glyphKey(row.id())).withStyle(ChatFormatting.GOLD));
                lines.add(Component.translatable(Spells.glyphKey(row.id()) + ".desc"));
                for (int special : new int[] {SpellLevels.FIRST_SPECIAL, SpellLevels.SECOND_SPECIAL}) {
                    lines.add(Component.translatable(level >= special ? "screen.agartha.wayshrine.spells.special.unlocked"
                            : "screen.agartha.wayshrine.spells.special.locked", special,
                            Component.translatable(Spells.glyphKey(row.id()) + ".special." + special))
                            .withStyle(level >= special ? ChatFormatting.GOLD : ChatFormatting.GRAY));
                }
                graphics.setTooltipForNextFrame(font, lines, Optional.empty(), mouseX, mouseY);
                return;
            }
        }
    }

    // ---- Progress (kindled shrine) ----

    /** Glyph icons drawn on the Progress tab this frame, for their tooltips. */
    private final List<GlyphIcon> progressIcons = new ArrayList<>();

    private record GlyphIcon(Identifier id, Glyph glyph, int x, int y) {}

    /** Every glyph in the game, sorted by Path and tier. */
    private List<Map.Entry<Identifier, Glyph>> allGlyphs() {
        if (minecraft.level == null) return List.of();
        return minecraft.level.registryAccess().lookup(VrilRegistries.GLYPH)
                .map(r -> r.entrySet().stream()
                        .map(e -> Map.entry(e.getKey().identifier(), e.getValue()))
                        .sorted(Comparator.<Map.Entry<Identifier, Glyph>>comparingInt(e -> e.getValue().path().ordinal())
                                .thenComparingInt(e -> e.getValue().tier())
                                .thenComparing(e -> e.getKey().toString()))
                        .toList())
                .orElse(List.of());
    }

    /** The player's whole journey: attunement and capacity, Path tiers, the glyph collection,
     *  counts of shrines kindled and nodes found, and a hint for the next step. */
    private int progress(GuiGraphicsExtractor graphics, int left, int y, int inner, boolean draw, VrilData data) {
        // Neither attunement nor capacity has a ceiling: the first bar fills toward the next
        // widening's price, the second shows how full the well is now.
        int nextWidening = VrilBalance.wideningCost(data.widenings());
        y = barRow(graphics, left, y, inner, Component.translatable("screen.agartha.wayshrine.progress.attunement",
                data.availableAttunement(), nextWidening),
                data.availableAttunement() / (float) nextWidening, draw);
        y = barRow(graphics, left, y, inner, Component.translatable("screen.agartha.wayshrine.progress.capacity",
                VrilBalance.formatVril(data.vril()), VrilBalance.formatVril(data.maxVril()), data.widenings()),
                data.vril() / data.maxVril(), draw);
        y += 2;
        for (VrilPath path : PATHS) {
            boolean awake = data.awakened(path);
            boolean quieted = data.quieted(path);
            boolean active = data.active(path);
            if (draw) {
                Component state = !awake ? Component.translatable("screen.agartha.wayshrine.path.dormant")
                        : quieted ? Component.translatable("screen.agartha.wayshrine.path.quieted", data.tier(path))
                        : data.primary() == path
                                ? Component.translatable("screen.agartha.wayshrine.path.primary", data.tier(path))
                                : Component.translatable("screen.agartha.wayshrine.path.tier", data.tier(path));
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite("path/" + path.getSerializedName()),
                        left, y, 16, 16, active ? 1F : 0.4F);
                graphics.text(font, pathName(path), left + 20, y + 4, active ? INK : DISABLED, false);
                // The tier pips sit at the right edge; the state label goes just left of them.
                int pipsWidth = awake ? VrilBalance.MAX_TIER * 9 + 4 : 0;
                graphics.text(font, state, left + inner - pipsWidth - font.width(state), y + 4,
                        active ? KINDLED : DISABLED, false);
                if (awake) {
                    for (int t = 0; t < VrilBalance.MAX_TIER; t++) {
                        int px = left + inner - (VrilBalance.MAX_TIER - t) * 9;
                        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, t < data.tier(path) ? PIP_FULL : PIP_EMPTY,
                                px, y + 4, 8, 8, quieted ? 0.35F : 1F);
                    }
                }
            }
            y += ROW;
        }
        y += 2;
        for (dev.agartha.vril.Faction faction : dev.agartha.vril.Standing.enabled() ? dev.agartha.vril.Faction.values()
                : new dev.agartha.vril.Faction[0]) {
            int value = data.standing(faction);
            Component line = Component.translatable("screen.agartha.wayshrine.progress.standing",
                    Component.translatable("faction.agartha." + faction.getSerializedName()),
                    Component.translatable(VrilBalance.standingLevel(value).key()), value);
            if (draw) graphics.text(font, line, left, y + 2, faction == status.shrineType().faction() ? INK : MUTED, false);
            y += 12;
        }
        y += 2;
        List<Map.Entry<Identifier, Glyph>> glyphs = allGlyphs();
        long known = glyphs.stream().filter(e -> data.glyphs().contains(e.getKey())).count();
        if (draw) graphics.text(font, Component.translatable("screen.agartha.wayshrine.progress.glyphs", known,
                glyphs.size()), left, y, INK, false);
        y += 12;
        int perRow = Math.max(1, (inner + 4) / 20);
        for (int i = 0; i < glyphs.size(); i++) {
            int gx = left + (i % perRow) * 20, gy = y + (i / perRow) * 20;
            if (draw) {
                Map.Entry<Identifier, Glyph> e = glyphs.get(i);
                boolean has = data.glyphs().contains(e.getKey());
                boolean usable = has && Spells.usable(data, e.getValue());
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, e.getValue().icon(), gx, gy, 16, 16,
                        usable ? 1F : 0.2F);
                progressIcons.add(new GlyphIcon(e.getKey(), e.getValue(), gx, gy));
            }
        }
        if (!glyphs.isEmpty()) y += ((glyphs.size() + perRow - 1) / perRow) * 20;
        y += 2;
        if (draw) {
            graphics.text(font, Component.translatable("screen.agartha.wayshrine.progress.kindlings", data.kindlings()),
                    left, y, MUTED, false);
            graphics.text(font, Component.translatable("screen.agartha.wayshrine.progress.nodes",
                    data.visitedNodeCount()), left, y + 10, MUTED, false);
            graphics.text(font, Component.translatable("screen.agartha.wayshrine.progress.corruption",
                    Math.round(data.corruption() * 100)), left, y + 20, data.stage() > 0 ? BAD : MUTED, false);
        }
        y += 34;
        return paragraph(graphics, nextStep(data), left, y, inner, KINDLED, draw);
    }

    /** What the player could do next, in order of what unlocks the most. */
    private Component nextStep(VrilData data) {
        if (!data.awakened(VrilPath.NONE)) return Component.translatable("screen.agartha.wayshrine.progress.next.awaken");
        for (VrilPath path : PATHS) {
            int next = data.tier(path) + 1;
            if (data.awakened(path) && next <= VrilBalance.MAX_TIER && affordable(data, next)) {
                return Component.translatable("screen.agartha.wayshrine.progress.next.level", pathName(path), next);
            }
        }
        if (!shrineGlyphs().isEmpty()) return Component.translatable("screen.agartha.wayshrine.progress.next.learn");
        for (VrilPath path : PATHS) {
            if (data.awakened(path) && data.tier(path) < VrilBalance.MAX_TIER) {
                return Component.translatable("screen.agartha.wayshrine.progress.next.earn",
                        VrilBalance.tierUpAttunement(data.tier(path) + 1), VrilBalance.tierUpLevels(data.tier(path) + 1));
            }
        }
        if (VrilPath.AWAKENABLE.stream().anyMatch(path -> !data.awakened(path))) {
            return Component.translatable("screen.agartha.wayshrine.progress.next.other_path");
        }
        return Component.translatable("screen.agartha.wayshrine.progress.next.done");
    }

    /** A label with a slim progress bar under it. */
    private int barRow(GuiGraphicsExtractor graphics, int left, int y, int inner, Component label, float fraction,
            boolean draw) {
        if (draw) {
            graphics.text(font, label, left, y, INK, false);
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, PROGRESS_BACKGROUND, left, y + 10, inner, PROGRESS_HEIGHT);
            int filled = Math.round(inner * Math.clamp(fraction, 0F, 1F));
            if (filled > 0) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, PROGRESS_FILL, inner, PROGRESS_HEIGHT, 0, 0,
                        left, y + 10, filled, PROGRESS_HEIGHT);
            }
        }
        return y + 20;
    }

    private void progressTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (!inView(mouseY)) return;
        for (GlyphIcon icon : progressIcons) {
            if (mouseX < icon.x() || mouseX >= icon.x() + 16 || mouseY < icon.y() || mouseY >= icon.y() + 16) continue;
            Glyph g = icon.glyph();
            VrilData data = data();
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable(Spells.glyphKey(icon.id())).withStyle(ChatFormatting.GOLD));
            lines.add(g.path() == VrilPath.NONE
                    ? Component.translatable("screen.agartha.wayshrine.progress.any_path").withStyle(ChatFormatting.GRAY)
                    : Component.translatable("screen.agartha.wayshrine.glyph.of_tier", pathName(g.path()), g.tier())
                            .withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable(Spells.glyphKey(icon.id()) + ".desc"));
            if (data.glyphs().contains(icon.id())) {
                lines.add(Component.translatable("screen.agartha.wayshrine.progress.known").withStyle(ChatFormatting.GREEN));
            } else {
                String source = "screen.agartha.wayshrine.progress.source." + g.learnedFrom().getSerializedName();
                // Each deed is its own: name it.
                if (g.learnedFrom() == Glyph.Source.DEED) source += "." + icon.id().getPath();
                lines.add(Component.translatable(source).withStyle(ChatFormatting.YELLOW));
            }
            graphics.setTooltipForNextFrame(font, lines, Optional.empty(), mouseX, mouseY);
            return;
        }
    }

    // ---- Saved spells (inscribed at a kindled shrine, bound from the glyph wheel) ----

    /** Top of the first slot row as last drawn; -1 when no rows are shown. */
    private int slotsTop = -1;
    /** Each slot row's top and height as last laid out (rows grow when a long spell name wraps). */
    private final int[] slotRowTop = new int[VrilData.SPELL_SLOTS], slotRowHeight = new int[VrilData.SPELL_SLOTS];

    /** A saved spell's name, wrapped to what is left of the row after its glyph icons. */
    private List<net.minecraft.util.FormattedCharSequence> slotNameLines(List<Identifier> saved, int inner) {
        if (saved.isEmpty()) return List.of();
        int textLeft = 17 + saved.size() * 14 + 2;
        return font.split(Spells.spellName(saved), Math.max(40, inner - textLeft - 4));
    }

    private int slots(GuiGraphicsExtractor graphics, int left, int y, int inner, boolean draw, VrilData data) {
        if (data.prepared(focus()).size() < 2) {
            y = paragraph(graphics, Component.translatable("screen.agartha.wayshrine.slots.none_bound"), left, y, inner,
                    BAD, draw);
        }
        // Each focus kind keeps its own saved spells: these are the held focus's.
        y = paragraph(graphics, Component.translatable("screen.agartha.wayshrine.slots.focus",
                Component.translatable(focus().nameKey())), left, y, inner, INK, draw);
        y += 3;
        if (draw) slotsTop = y;
        Optional<Registry<Glyph>> registry = minecraft.level == null ? Optional.empty()
                : minecraft.level.registryAccess().lookup(VrilRegistries.GLYPH);
        boolean canSave = data.prepared(focus()).size() >= 2;
        for (int i = 0; i < VrilData.SPELL_SLOTS; i++) {
            List<net.minecraft.util.FormattedCharSequence> nameLines = slotNameLines(data.slot(focus(), i), inner);
            int rowHeight = Math.max(SLOT_ROW, nameLines.size() * 9 + 7);
            if (draw) {
                slotRowTop[i] = y;
                slotRowHeight[i] = rowHeight;
                List<Identifier> saved = data.slot(focus(), i);
                boolean hovered = i == slotAt(mouseX, mouseY);
                Identifier frame = !canSave && saved.isEmpty() ? CHOICE_DISABLED
                        : hovered ? CHOICE_HOVER : CHOICE;
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, frame, left, y, inner, rowHeight);
                graphics.text(font, String.valueOf(i + 1), left + 6, y + 4, saved.isEmpty() ? DISABLED : INK, false);
                if (saved.isEmpty()) {
                    graphics.text(font, Component.translatable("screen.agartha.glyph_wheel.slot_empty"), left + 18, y + 4,
                            DISABLED, false);
                } else {
                    int ix = left + 17;
                    for (Identifier id : saved) {
                        Glyph g = registry.map(r -> r.getValue(id)).orElse(null);
                        if (g != null) graphics.blitSprite(RenderPipelines.GUI_TEXTURED, g.icon(), ix, y + 2, 12, 12);
                        ix += 14;
                    }
                    for (int l = 0; l < nameLines.size(); l++) {
                        graphics.text(font, nameLines.get(l), ix + 2, y + 4 + l * 9, INK, false);
                    }
                }
            }
            y += rowHeight + SLOT_GAP;
        }
        y += 1;
        if (draw) graphics.text(font, Component.translatable("screen.agartha.wayshrine.slots_hint"), left, y, DISABLED, false);
        return y + 10;
    }

    private int slotAt(double x, double y) {
        if (!status.lit() || tab != TAB_INSCRIBE || slotsTop < 0 || !inView(y)) return -1;
        int left = panelX + PAD, inner = WIDTH - 2 * PAD;
        if (x < left || x >= left + inner) return -1;
        for (int i = 0; i < VrilData.SPELL_SLOTS; i++) {
            if (y >= slotRowTop[i] && y < slotRowTop[i] + slotRowHeight[i]) return i;
        }
        return -1;
    }

    /** Whose saved spells the Inscribe tab lists and saves into: the held focus's. */
    private Kind focus() {
        return minecraft.player == null ? Kind.STAFF : VrilFocusItem.slotKind(minecraft.player);
    }

    /** Saves the bound spell to {@code slot}. */
    private void saveSlot(int slot) {
        List<Identifier> bound = data().prepared(focus());
        if (bound.size() < 2) return;
        click();
        ClientPacketDistributor.sendToServer(new SaveSpellPayload(slot, List.copyOf(bound)));
    }

    private void clearSlot(int slot) {
        if (data().slot(focus(), slot).isEmpty()) return;
        click();
        ClientPacketDistributor.sendToServer(new SaveSpellPayload(slot, List.of()));
    }

    private void click() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    private void slotTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int i = slotAt(mouseX, mouseY);
        if (i < 0) return;
        VrilData data = data();
        List<Identifier> saved = data.slot(focus(), i);
        String key = String.valueOf(i + 1);
        List<Component> lines = new ArrayList<>();
        if (!saved.isEmpty()) {
            lines.add(Spells.spellName(saved).copy().withStyle(ChatFormatting.GOLD));
            for (Identifier id : saved) {
                lines.add(Component.translatable(Spells.glyphKey(id) + ".desc").withStyle(ChatFormatting.GRAY));
            }
        }
        if (data.prepared(focus()).size() >= 2) {
            lines.add(Component.translatable(saved.isEmpty() ? "screen.agartha.wayshrine.slot.save"
                    : "screen.agartha.wayshrine.slot.replace", key, Spells.spellName(data.prepared(focus())))
                    .withStyle(ChatFormatting.GRAY));
        } else {
            lines.add(Component.translatable("screen.agartha.wayshrine.slots.none_bound").withStyle(ChatFormatting.GRAY));
        }
        if (!saved.isEmpty()) {
            lines.add(Component.translatable("screen.agartha.wayshrine.slot.clear", key).withStyle(ChatFormatting.GRAY));
        }
        graphics.setTooltipForNextFrame(font, lines, Optional.empty(), mouseX, mouseY);
    }

    private int dormant(GuiGraphicsExtractor graphics, int left, int y, int inner, boolean draw, int mouseX, int mouseY) {
        if (!status.kindling()) {
            return paragraph(graphics, Component.translatable("screen.agartha.wayshrine.no_ritual"), left, y, inner,
                    BAD, draw);
        }
        if (status.kindlingsLeft() == 0 && status.ritualProgress() <= 0F) {
            return paragraph(graphics, Component.translatable(shrineKey("screen.agartha.wayshrine.exhausted")), left, y, inner,
                    BAD, draw);
        }
        if (draw) graphics.text(font, Component.translatable(shrineKey("screen.agartha.wayshrine.kindling")), left, y, INK,
                false);
        y += 12;
        if (status.kindlingsLeft() < 0) {
            // The first Kindling rolls this shrine's lifetime once per item in the bowl and keeps the best.
            y = paragraph(graphics, Component.translatable("screen.agartha.wayshrine.offer_more",
                    Math.max(1, status.offeringCount()), VrilBalance.MAX_OFFERING), left, y, inner, KINDLED, draw) + 4;
        }
        if (status.ritualProgress() > 0F) {
            y = progressRow(graphics, left, y, inner, Component.translatable(shrineKey("screen.agartha.wayshrine.ritual_running")),
                    status.ritualProgress(), draw);
            return paragraph(graphics, Component.translatable("screen.agartha.wayshrine.ritual_running.text"), left,
                    y + 2, inner, MUTED, draw);
        }
        List<ItemStack> offerings = status.offeringItems().stream()
                .map(id -> new ItemStack(BuiltInRegistries.ITEM.getValue(id))).filter(s -> !s.isEmpty()).toList();
        MutableComponent offeringName = Component.empty();
        for (int i = 0; i < offerings.size(); i++) {
            if (i > 0) offeringName.append(" / ");
            offeringName.append(offerings.get(i).getHoverName());
        }
        if (offerings.isEmpty()) offeringName = Component.translatable("screen.agartha.wayshrine.an_offering");

        y = checkRow(graphics, left, y, inner, status.bowl() ? SUCCESS : FAILURE,
                Component.translatable("screen.agartha.wayshrine.bowl"), 0, 0, draw);
        int offeringY = y;
        // The bowl's real count: several only before a shrine's first Kindling (each is one more roll).
        int capacity = status.kindlingsLeft() < 0 ? VrilBalance.MAX_OFFERING : 1;
        Component offeringLabel = status.offeringCount() > 0
                ? Component.translatable("screen.agartha.wayshrine.offering_count", offeringName,
                        status.offeringCount(), capacity)
                : Component.translatable("screen.agartha.wayshrine.offering", offeringName);
        y = checkRow(graphics, left, y, inner, !status.bowl() ? PENDING : status.offering() ? SUCCESS : FAILURE,
                offeringLabel, 0, 0, draw);
        for (int i = 0; draw && i < offerings.size(); i++) {
            int ix = left + inner - 16 - (offerings.size() - 1 - i) * 18;
            graphics.fakeItem(offerings.get(i), ix, offeringY);
            if (mouseX >= ix && mouseX < ix + 16 && mouseY >= offeringY && mouseY < offeringY + 16) {
                graphics.setTooltipForNextFrame(font, offerings.get(i), mouseX, mouseY);
            }
        }
        if (status.candlesNeeded() > 0) {
            y = checkRow(graphics, left, y, inner, status.candles() >= status.candlesNeeded() ? SUCCESS : FAILURE,
                    Component.translatable("screen.agartha.wayshrine.candles"), status.candles(), status.candlesNeeded(),
                    draw);
        }
        if (status.crystalsNeeded() > 0) {
            y = checkRow(graphics, left, y, inner, status.crystals() >= status.crystalsNeeded() ? SUCCESS : FAILURE,
                    Component.translatable("screen.agartha.wayshrine.crystals"), status.crystals(),
                    status.crystalsNeeded(), draw);
        }
        if (status.needsField()) {
            y = checkRow(graphics, left, y, inner, status.fieldOk() ? SUCCESS : FAILURE,
                    Component.translatable("screen.agartha.wayshrine.field"), 0, 0, draw);
        }
        if (status.vrilCost() > 0F) {
            boolean enough = data().vril() + 1.0E-4F >= status.vrilCost()
                    || (minecraft.player != null && minecraft.player.getAbilities().instabuild);
            y = checkRow(graphics, left, y, inner, enough ? SUCCESS : FAILURE,
                    Component.translatable("screen.agartha.wayshrine.vril", Math.round(status.vrilCost())), 0, 0, draw);
        }
        // The faction shrines' own checks (unlit candles, lanterns, roots, travel, sky, the lens), from the server.
        for (WayshrineStatusPayload.Row row : status.rows()) {
            y = checkRow(graphics, left, y, inner, row.state() == 1 ? SUCCESS : row.state() == 2 ? FAILURE : PENDING,
                    row.label(), 0, 0, draw);
        }
        return paragraph(graphics, Component.translatable(shrineKey("screen.agartha.wayshrine.hint")), left, y + 2, inner,
                MUTED, draw);
    }

    /** A status icon and label; with {@code need > 0}, pips for {@code have} of {@code need} at the right. */
    private int checkRow(GuiGraphicsExtractor graphics, int left, int y, int inner, Identifier icon, Component label,
            int have, int need, boolean draw) {
        if (draw) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, icon, left, y, 16, 16);
            for (int i = 0; i < need; i++) {
                int px = left + inner - (need - i) * 9;
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, i < have ? PIP_FULL : PIP_EMPTY, px, y + 4, 8, 8);
            }
        }
        // The label wraps beside the icon, clear of the pips, and the row grows to fit it.
        List<FormattedCharSequence> lines = font.split(label, Math.max(40, inner - 20 - need * 9 - 2));
        int ty = y + 4;
        for (FormattedCharSequence line : lines) {
            if (draw) graphics.text(font, line, left + 20, ty, icon == FAILURE ? BAD : INK, false);
            ty += 10;
        }
        return Math.max(y + ROW, ty + 2);
    }

    private int meterRow(GuiGraphicsExtractor graphics, int left, int y, Identifier icon, Identifier background,
            Identifier progress, float fraction, Component value, boolean draw) {
        if (draw) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, icon, left + 3, y + 4, 9, 9);
            int mx = left + 20;
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, background, mx, y + 4, METER_WIDTH, METER_HEIGHT);
            int filled = Math.round(METER_WIDTH * Math.clamp(fraction, 0F, 1F));
            if (filled > 0) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, progress, METER_WIDTH, METER_HEIGHT, 0, 0,
                        mx, y + 4, filled, METER_HEIGHT);
            }
            graphics.text(font, value, mx + METER_WIDTH + 6, y + 5, INK, false);
        }
        return y + ROW;
    }

    private int progressRow(GuiGraphicsExtractor graphics, int left, int y, int inner, Component label, float fraction,
            boolean draw) {
        if (draw) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, PENDING, left, y, 16, 16);
            graphics.text(font, label, left + 20, y + 4, INK, false);
            int px = left + inner - PROGRESS_WIDTH;
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, PROGRESS_BACKGROUND, px, y + 5, PROGRESS_WIDTH,
                    PROGRESS_HEIGHT);
            int filled = Math.round(PROGRESS_WIDTH * Math.clamp(fraction, 0F, 1F));
            if (filled > 0) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, PROGRESS_FILL, PROGRESS_WIDTH, PROGRESS_HEIGHT, 0, 0,
                        px, y + 5, filled, PROGRESS_HEIGHT);
            }
        }
        return y + ROW;
    }

    private int paragraph(GuiGraphicsExtractor graphics, Component text, int left, int y, int inner, int color,
            boolean draw) {
        for (FormattedCharSequence line : font.split(text, inner)) {
            if (draw) graphics.text(font, line, left, y, color, false);
            y += 10;
        }
        return y;
    }
}
