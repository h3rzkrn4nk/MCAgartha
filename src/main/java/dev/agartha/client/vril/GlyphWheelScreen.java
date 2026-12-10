package dev.agartha.client.vril;

import dev.agartha.Agartha;
import dev.agartha.client.gui.GuiTextures;
import dev.agartha.crossing.AgarthaAttachments;
import dev.agartha.network.PrepareSpellPayload;
import dev.agartha.vril.Glyph;
import dev.agartha.vril.GlyphOrder;
import dev.agartha.vril.VrilPath;
import dev.agartha.vril.SpellGrammar;
import dev.agartha.vril.Spells;
import dev.agartha.vril.VrilData;
import dev.agartha.vril.VrilRegistries;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import com.mojang.math.Axis;
import org.lwjgl.glfw.GLFW;
import javax.annotation.Nullable;

/**
 * The glyph wheel (design §15.6: "a hold-to-draw glyph wheel"). Hold the key and click glyphs
 * in order - a Form, an Effect, then any Modifiers - and release the key to bind the spell. A
 * quick tap leaves the wheel open instead; press the key again (or Enter, or click the hub) to
 * bind. Right-click takes back the last glyph; Escape cancels. Only glyphs the player can cast
 * now appear: learned, of an active (not quieted) Path, at its tier ({@link Spells#usable}).
 * Effects that do not bind with the chosen Form show locked, or are hidden (a client setting,
 * toggled on a Wayshrine's Inscribe tab).
 *
 * <p>At the Effect step each active Path has its own ring: the primary Path inside, the other
 * outside. Pathless Effects sit in a column on the left. Within a ring, glyphs keep Glyph
 * Compendium order ({@link GlyphOrder}), so every Effect two Paths can cast has a place.
 *
 * <p>Beside the wheel sit {@link VrilData#SPELL_SLOTS} saved spells: 1-6 (or a click) binds one
 * at once, anywhere. Spells are saved to the slots in a kindled Wayshrine's dialog
 * ({@link WayshrineScreen}).
 */
final class GlyphWheelScreen extends Screen {
    private static final ResourceLocation RING = tex("ring");
    private static final ResourceLocation HUB = tex("hub");
    private static final ResourceLocation WEDGE = tex("wedge_highlight");
    private static final ResourceLocation RING_OUTER = tex("ring_outer");
    private static final ResourceLocation WEDGE_OUTER = tex("wedge_outer");
    /** The outer ring's texture size and band, in the inner ring's texture pixels. */
    private static final int OUTER_TEXTURE = 384;
    private static final float OUTER_INNER = 126F, OUTER_OUTER = 184F;
    private static final int RING_INSIDE = 0, RING_OUTSIDE = 1, COLUMN = 2;
    private static final int COLUMN_WIDTH = 92;
    private static final ResourceLocation SLOT = tex("slot_normal");
    private static final ResourceLocation SLOT_HOVER = tex("slot_hover");
    private static final ResourceLocation SLOT_LOCKED = tex("slot_locked");
    private static final int TEXTURE = 256;
    private static final int SEGMENTS = 12;
    /** Ring geometry in texture pixels: inner hole and outer edge radii. */
    private static final float INNER = 66F;
    private static final float OUTER = 124F;
    private static final int SLOT_SIZE = 26;
    private static final ResourceLocation SLOT_ROW = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "dialogue/choice_normal");
    private static final ResourceLocation SLOT_ROW_HOVER = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "dialogue/choice_hover");
    private static final ResourceLocation SLOT_ROW_EMPTY = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "dialogue/choice_disabled");
    private static final int ROW_WIDTH = 78, ROW_HEIGHT = 18, ROW_GAP = 3, ROW_ICON = 12;
    private static final int INK = 0xFF3B2A18, INK_MUTED = 0xFF7A725F;
    /** A press shorter than this many ticks opens the wheel in tap mode. */
    private static final int TAP_TICKS = 6;

    private record Option(ResourceLocation id, Glyph glyph, boolean binds, int ring, int segment) {}

    private final List<ResourceLocation> drawn = new ArrayList<>();
    private List<Option> options = List.of();
    private boolean twoRings;
    private int heldTicks;
    private boolean tapMode;

    GlyphWheelScreen() {
        super(Component.translatable("screen.agartha.glyph_wheel"));
    }

    private static ResourceLocation tex(String name) {
        return ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "textures/gui/glyph_wheel/" + name + ".png");
    }

    @Override
    protected void init() {
        rebuild();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private Optional<Registry<Glyph>> registry() {
        return minecraft.level == null ? Optional.empty()
                : minecraft.level.registryAccess().registry(VrilRegistries.GLYPH);
    }

    private VrilData data() {
        LocalPlayer player = minecraft.player;
        return player == null ? new VrilData() : player.getData(AgarthaAttachments.VRIL);
    }

    /** Lays out the glyphs offered at the current step. */
    private void rebuild() {
        Optional<Registry<Glyph>> registry = registry();
        twoRings = false;
        if (registry.isEmpty()) {
            options = List.of();
            return;
        }
        VrilData data = data();
        Glyph.Kind kind = drawn.isEmpty() ? Glyph.Kind.FORM
                : drawn.size() == 1 ? Glyph.Kind.EFFECT : Glyph.Kind.MODIFIER;
        boolean hideUnbound = kind == Glyph.Kind.EFFECT && dev.agartha.config.AgarthaConfig.hideUnboundEffects();
        List<Option> found = new ArrayList<>();
        // A lesson dream offers only what it lends.
        java.util.Set<String> lesson = dev.agartha.client.dream.DreamClient.lessonGlyphs();
        if (drawn.size() < dev.agartha.item.VrilFocusItem.maxLength(minecraft.player)) {
            for (Holder.Reference<Glyph> holder : registry.get().holders().toList()) {
                ResourceLocation id = holder.key().location();
                Glyph g = holder.value();
                if (g.kind() != kind || !data.glyphs().contains(id) || drawn.contains(id)
                        || (lesson == null && !Spells.usable(data, g))) continue;
                if (lesson != null && !(id.getNamespace().equals(dev.agartha.Agartha.MOD_ID) && lesson.contains(id.getPath()))) continue;
                boolean binds = kind != Glyph.Kind.EFFECT || g.forms().isEmpty() || g.forms().contains(drawn.get(0));
                if (hideUnbound && !binds) continue;
                // Only Modifiers that change something about this Form and Effect.
                if (kind == Glyph.Kind.MODIFIER && !dev.agartha.vril.GlyphEffects.modifierApplies(
                        drawn.get(0).getPath(), drawn.get(1).getPath(), id.getPath())) continue;
                found.add(new Option(id, g, binds, RING_INSIDE, 0));
            }
        }
        found.sort(java.util.Comparator.<Option>comparingInt(o -> GlyphOrder.rank(o.id().getPath()))
                .thenComparing(Option::id));
        List<Option> placed = new ArrayList<>(found.size());
        if (kind != Glyph.Kind.EFFECT) {
            place(found, RING_INSIDE, placed);
        } else {
            // One ring per active Path (the primary inside), Pathless Effects in the column.
            VrilPath inner = innerPath(data);
            List<Option> inside = new ArrayList<>(), outside = new ArrayList<>(), column = new ArrayList<>();
            for (Option o : found) {
                if (o.glyph().path() == VrilPath.NONE) column.add(o);
                else if (o.glyph().path() == inner) inside.add(o);
                else outside.add(o);
            }
            place(inside, RING_INSIDE, placed);
            place(outside, RING_OUTSIDE, placed);
            for (int i = 0; i < Math.min(column.size(), GlyphOrder.PATHLESS_COLUMN); i++) {
                Option o = column.get(i);
                placed.add(new Option(o.id(), o.glyph(), o.binds(), COLUMN, i));
            }
            twoRings = !outside.isEmpty();
        }
        options = placed;
    }

    /** The Path on the inner ring: the primary Path, or else the first active one. */
    private static VrilPath innerPath(VrilData data) {
        if (data.primary() != VrilPath.NONE && data.active(data.primary())) return data.primary();
        for (VrilPath p : VrilPath.AWAKENABLE) if (data.active(p)) return p;
        return VrilPath.NONE;
    }

    private static void place(List<Option> group, int ring, List<Option> into) {
        int n = Math.min(group.size(), GlyphOrder.RING_SEGMENTS);
        for (int i = 0; i < n; i++) {
            Option o = group.get(i);
            into.add(new Option(o.id(), o.glyph(), o.binds(), ring, Math.round((float) i * SEGMENTS / n) % SEGMENTS));
        }
    }

    /** Pixels per ring-texture pixel: one ring fills up to 200 px; two rings up to 300 together. */
    private float scale() {
        return twoRings ? Math.min(300, height - 48) / (float) OUTER_TEXTURE : Math.min(200, height - 48) / (float) TEXTURE;
    }

    /** The inner ring's drawn size. */
    private int size() {
        return Math.round(TEXTURE * scale());
    }

    /** The whole wheel's drawn size (both rings when there are two). */
    private int extent() {
        return twoRings ? Math.round(OUTER_TEXTURE * scale()) : size();
    }

    private @Nullable Option hovered(double mouseX, double mouseY) {
        double dx = mouseX - width / 2.0, dy = mouseY - height / 2.0;
        int row = columnRow(mouseX, mouseY);
        if (row >= 0) {
            for (Option o : options) if (o.ring() == COLUMN && o.segment() == row) return o;
            return null;
        }
        double distance = Math.sqrt(dx * dx + dy * dy) / scale();
        int ring;
        if (distance >= INNER * 0.8 && distance < (OUTER + OUTER_INNER) / 2) ring = RING_INSIDE;
        else if (twoRings && distance >= (OUTER + OUTER_INNER) / 2 && distance <= OUTER_OUTER * 1.08) ring = RING_OUTSIDE;
        else if (!twoRings && distance >= INNER * 0.8 && distance <= OUTER * 1.15) ring = RING_INSIDE;
        else return null;
        double degrees = Math.toDegrees(Math.atan2(dy, dx)) + 90.0;
        int segment = Math.floorMod((int) Math.round(degrees / (360.0 / SEGMENTS)), SEGMENTS);
        for (Option o : options) if (o.ring() == ring && o.segment() == segment) return o;
        return null;
    }

    private boolean overHub(double mouseX, double mouseY) {
        double dx = mouseX - width / 2.0, dy = mouseY - height / 2.0;
        return dx * dx + dy * dy < Math.pow(INNER * scale() * 0.8, 2);
    }

    @Override
    public void tick() {
        heldTicks++;
        // The focus went (dropped, swapped away, taken off): the wheel closes with it, drawing nothing.
        var player = net.minecraft.client.Minecraft.getInstance().player;
        if (player != null && !dev.agartha.item.VrilFocusItem.hasFocus(player)
                && (dev.agartha.client.dream.DreamClient.lessonGlyphs() == null
                        || !dev.agartha.item.VrilFocusItem.inHotbar(player))) {
            drawn.clear();
            onClose();
        }
    }

    // ---- Input ----

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int slot = slotAt(mouseX, mouseY);
        if (slot >= 0) {
            if (button == 0) bindSlot(slot);
            return true;
        }
        if (button == 1) {
            if (!drawn.isEmpty()) {
                drawn.remove(drawn.size() - 1);
                rebuild();
            }
            return true;
        }
        if (button != 0) return false;
        if (overHub(mouseX, mouseY)) {
            confirm();
            return true;
        }
        Option o = hovered(mouseX, mouseY);
        if (o != null && o.binds()) {
            drawn.add(o.id());
            rebuild();
        }
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        int digit = keyCode == GLFW.GLFW_KEY_0 ? 10 : keyCode - GLFW.GLFW_KEY_1 + 1;
        if (digit >= 1 && digit <= VrilData.SPELL_SLOTS) {
            bindSlot(digit - 1);
            return true;
        }
        if (VrilClient.GLYPH_WHEEL.matches(keyCode, scanCode) && tapMode) {
            confirm();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER || keyCode == GLFW.GLFW_KEY_SPACE) {
            confirm();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (VrilClient.GLYPH_WHEEL.matches(keyCode, scanCode) && !tapMode) {
            if (heldTicks < TAP_TICKS && drawn.isEmpty()) {
                tapMode = true;
            } else {
                confirm();
            }
            return true;
        }
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    // ---- Pathless column ----

    private boolean hasColumn() {
        for (Option o : options) if (o.ring() == COLUMN) return true;
        return false;
    }

    /** Left edge of the Pathless column: left of the wheel, or right of it when the saved spells took the left. */
    private int columnX() {
        int left = width / 2 - extent() / 2 - 14 - COLUMN_WIDTH;
        boolean slotsLeft = slotsX() < width / 2;
        return slotsLeft ? width / 2 + extent() / 2 + 14 : Math.max(4, left);
    }

    private int columnY() {
        return height / 2 - (GlyphOrder.PATHLESS_COLUMN * (ROW_HEIGHT + ROW_GAP) - ROW_GAP) / 2;
    }

    private int columnRow(double mouseX, double mouseY) {
        if (!hasColumn()) return -1;
        int x = columnX(), y = columnY();
        if (mouseX < x || mouseX >= x + COLUMN_WIDTH) return -1;
        for (int i = 0; i < GlyphOrder.PATHLESS_COLUMN; i++) {
            int ry = y + i * (ROW_HEIGHT + ROW_GAP);
            if (mouseY >= ry && mouseY < ry + ROW_HEIGHT) return i;
        }
        return -1;
    }

    private void drawColumn(GuiGraphics graphics, @Nullable Option hover) {
        if (!hasColumn()) return;
        int x = columnX(), y = columnY();
        graphics.drawCenteredString(font, Component.translatable("screen.agartha.glyph_wheel.pathless"), x + COLUMN_WIDTH / 2,
                y - 12, 0xFFF3E7C4);
        for (Option o : options) {
            if (o.ring() != COLUMN) continue;
            int ry = y + o.segment() * (ROW_HEIGHT + ROW_GAP);
            ResourceLocation frame = !o.binds() ? SLOT_ROW_EMPTY : o == hover ? SLOT_ROW_HOVER : SLOT_ROW;
            graphics.blitSprite(frame, x, ry, COLUMN_WIDTH, ROW_HEIGHT);
            graphics.blitSprite(o.glyph().icon(), x + 4, ry + 1, 16, 16);
            String name = font.plainSubstrByWidth(Component.translatable(Spells.glyphKey(o.id())).getString(),
                    COLUMN_WIDTH - 26);
            graphics.drawString(font, name, x + 23, ry + 5, o.binds() ? INK : INK_MUTED, false);
        }
    }

    // ---- Saved spells ----

    /** Whose saved spells the wheel lists: the held focus's (each focus kind has its own). */
    private dev.agartha.item.VrilFocusItem.Kind focus() {
        return minecraft.player == null ? dev.agartha.item.VrilFocusItem.Kind.STAFF
                : dev.agartha.item.VrilFocusItem.slotKind(minecraft.player);
    }

    /** Binds the spell saved in {@code slot} and closes the wheel. */
    private void bindSlot(int slot) {
        List<ResourceLocation> saved = data().slot(focus(), slot);
        if (saved.size() < 2 || slotRefusal(saved) != null) return;
        PacketDistributor.sendToServer(new PrepareSpellPayload(List.copyOf(saved)));
        onClose();
    }

    /** Why a saved spell can't be bound now ("sealed" or "locked"), or null if it can. */
    private @Nullable String slotRefusal(List<ResourceLocation> saved) {
        Optional<Registry<Glyph>> registry = registry();
        if (registry.isEmpty()) return null;
        VrilData data = data();
        String refusal = null;
        for (ResourceLocation id : saved) {
            Glyph g = registry.get().get(id);
            if (g == null || !data.glyphs().contains(id)) return "locked";
            if (g.path() != dev.agartha.vril.VrilPath.NONE && data.quieted(g.path())) return "sealed";
            if (!Spells.usable(data, g)) refusal = "locked";
        }
        return refusal;
    }

    /** Left edge of the saved-spell column: right of the wheel, or left of it on a narrow screen. */
    private int slotsX() {
        int right = width / 2 + extent() / 2 + 14;
        return right + ROW_WIDTH <= width - 4 ? right : Math.max(4, width / 2 - extent() / 2 - 14 - ROW_WIDTH);
    }

    private int slotsY() {
        return height / 2 - (VrilData.SPELL_SLOTS * (ROW_HEIGHT + ROW_GAP) - ROW_GAP) / 2;
    }

    private int slotAt(double mouseX, double mouseY) {
        int x = slotsX(), y = slotsY();
        if (mouseX < x || mouseX >= x + ROW_WIDTH) return -1;
        for (int i = 0; i < VrilData.SPELL_SLOTS; i++) {
            int ry = y + i * (ROW_HEIGHT + ROW_GAP);
            if (mouseY >= ry && mouseY < ry + ROW_HEIGHT) return i;
        }
        return -1;
    }

    private void drawSlots(GuiGraphics graphics, int mouseX, int mouseY) {
        Optional<Registry<Glyph>> registry = registry();
        VrilData data = data();
        int x = slotsX(), y = slotsY();
        int hovered = slotAt(mouseX, mouseY);
        graphics.drawCenteredString(font, Component.translatable("screen.agartha.glyph_wheel.slots_focus",
                Component.translatable(focus().nameKey())), x + ROW_WIDTH / 2,
                y - 12, 0xFFF3E7C4);
        for (int i = 0; i < VrilData.SPELL_SLOTS; i++) {
            List<ResourceLocation> saved = data.slot(focus(), i);
            int ry = y + i * (ROW_HEIGHT + ROW_GAP);
            ResourceLocation frame = saved.isEmpty() ? SLOT_ROW_EMPTY : i == hovered ? SLOT_ROW_HOVER : SLOT_ROW;
            graphics.blitSprite(frame, x, ry, ROW_WIDTH, ROW_HEIGHT);
            graphics.drawString(font, String.valueOf(i + 1), x + 6, ry + 5, saved.isEmpty() ? INK_MUTED : INK, false);
            if (saved.isEmpty()) {
                graphics.drawString(font, Component.translatable("screen.agartha.glyph_wheel.slot_empty"), x + 18, ry + 5,
                        INK_MUTED, false);
                continue;
            }
            int ix = x + 17;
            boolean usable = slotRefusal(saved) == null;
            for (ResourceLocation id : saved) {
                Glyph g = registry.map(r -> r.get(id)).orElse(null);
                if (g != null) {
                    graphics.blitSprite(g.icon(), ix, ry + 3, ROW_ICON, ROW_ICON);
                }
                ix += ROW_ICON + 2;
            }
        }
        graphics.drawCenteredString(font, Component.translatable("screen.agartha.glyph_wheel.slots_hint"), width / 2,
                height - 14, 0xFF9FB0AC);
        if (hovered >= 0) {
            List<Component> lines = new ArrayList<>();
            List<ResourceLocation> saved = data.slot(focus(), hovered);
            String key = String.valueOf(hovered + 1);
            if (!saved.isEmpty()) {
                lines.add(Spells.spellName(saved).copy().withStyle(ChatFormatting.GOLD));
                for (ResourceLocation id : saved) {
                    lines.add(Component.translatable(Spells.glyphKey(id) + ".desc").withStyle(ChatFormatting.GRAY));
                }
                String refusal = slotRefusal(saved);
                lines.add(refusal == null
                        ? Component.translatable("screen.agartha.glyph_wheel.slot.bind", key).withStyle(ChatFormatting.GRAY)
                        : Component.translatable("screen.agartha.glyph_wheel.slot." + refusal).withStyle(ChatFormatting.RED));
            }
            lines.add(Component.translatable("screen.agartha.glyph_wheel.slot.save_away").withStyle(ChatFormatting.DARK_GRAY));
            graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
        }
    }

    /** Sends a complete spell to the server; an incomplete one is dropped. */
    private void confirm() {
        if (drawn.size() >= 2) PacketDistributor.sendToServer(new PrepareSpellPayload(List.copyOf(drawn)));
        onClose();
    }

    // ---- Drawing ----

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int size = size();
        int extent = extent();
        float k = scale();
        int cx = width / 2, cy = height / 2;
        int x0 = cx - size / 2, y0 = cy - size / 2;
        if (twoRings) {
            GuiTextures.blit(graphics, RING_OUTER, cx - extent / 2, cy - extent / 2, extent, extent,
                    OUTER_TEXTURE, OUTER_TEXTURE);
        }
        GuiTextures.blit(graphics, RING, x0, y0, size, size, TEXTURE, TEXTURE);

        Option hover = hovered(mouseX, mouseY);
        if (hover != null && hover.ring() != COLUMN) {
            boolean outer = hover.ring() == RING_OUTSIDE;
            int wedge = outer ? extent : size;
            int tex = outer ? OUTER_TEXTURE : TEXTURE;
            graphics.pose().pushPose();
            graphics.pose().translate(cx, cy, 0.0);
            graphics.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(hover.segment() * (360F / SEGMENTS)));
            GuiTextures.blit(graphics, outer ? WEDGE_OUTER : WEDGE, -wedge / 2, -wedge / 2,
                    wedge, wedge, tex, tex);
            graphics.pose().popPose();
        }

        for (Option o : options) {
            if (o.ring() == COLUMN) continue;
            float slotRadius = (o.ring() == RING_OUTSIDE ? (OUTER_INNER + OUTER_OUTER) : (INNER + OUTER)) / 2F * k;
            double angle = Math.toRadians(o.segment() * (360.0 / SEGMENTS) - 90.0);
            int slotSize = Math.max(1, Math.round(SLOT_SIZE * k));
            int iconSize = Math.max(1, Math.round(slotSize * 16F / SLOT_SIZE));
            int sx = cx + (int) Math.round(Math.cos(angle) * slotRadius) - slotSize / 2;
            int sy = cy + (int) Math.round(Math.sin(angle) * slotRadius) - slotSize / 2;
            ResourceLocation frame = !o.binds() ? SLOT_LOCKED : o == hover ? SLOT_HOVER : SLOT;
            GuiTextures.blit(graphics, frame, sx, sy, slotSize, slotSize, SLOT_SIZE, SLOT_SIZE);
            int inset = (slotSize - iconSize) / 2;
            blitSpriteAlpha(graphics, o.glyph().icon(), sx + inset, sy + inset, iconSize, iconSize,
                    o.binds() ? 1F : 0.35F);
        }
        drawColumn(graphics, hover);

        int hub = Math.round(INNER * 2F * k * 0.95F);
        GuiTextures.blit(graphics, HUB, cx - hub / 2, cy - hub / 2, hub, hub, 64, 64);
        drawSequence(graphics, cx, cy);

        int top = cy - extent / 2;
        graphics.drawCenteredString(font, stepLabel(), cx, top - 14, 0xFFF3E7C4);
        if (drawn.size() >= 2) {
            graphics.drawCenteredString(font, Spells.spellName(drawn), cx, top + extent + 4, 0xFFFFE7A8);
            graphics.drawCenteredString(font, costLabel(),
                    cx, top + extent + 15, 0xFFB9D2DB);
        }
        if (options.isEmpty() && drawn.isEmpty()) {
            graphics.drawCenteredString(font, Component.translatable("screen.agartha.glyph_wheel.none"), cx, cy + hub / 2 + 6,
                    0xFFB2C7C1);
        }
        if (hover != null) graphics.renderComponentTooltip(font, tooltip(hover), mouseX, mouseY);
        drawSlots(graphics, mouseX, mouseY);
    }

    private void drawSequence(GuiGraphics graphics, int cx, int cy) {
        Optional<Registry<Glyph>> registry = registry();
        if (registry.isEmpty() || drawn.isEmpty()) return;
        int icon = 12, gap = 2;
        int total = drawn.size() * icon + (drawn.size() - 1) * gap;
        int x = cx - total / 2;
        for (ResourceLocation id : drawn) {
            Glyph g = registry.get().get(id);
            if (g != null) graphics.blitSprite(g.icon(), x, cy - icon / 2, icon, icon);
            x += icon + gap;
        }
    }

    private Component stepLabel() {
        return Component.translatable(switch (drawn.size()) {
            case 0 -> "screen.agartha.glyph_wheel.step.form";
            case 1 -> "screen.agartha.glyph_wheel.step.effect";
            default -> drawn.size() < dev.agartha.item.VrilFocusItem.maxLength(minecraft.player) && !options.isEmpty()
                    ? "screen.agartha.glyph_wheel.step.modifier" : "screen.agartha.glyph_wheel.step.bind";
        });
    }

    private List<Glyph> drawnGlyphs() {
        Optional<Registry<Glyph>> registry = registry();
        List<Glyph> spell = new ArrayList<>();
        if (registry.isEmpty()) return spell;
        for (ResourceLocation id : drawn) {
            Glyph g = registry.get().get(id);
            if (g != null) spell.add(g);
        }
        return spell;
    }

    /** The cost label: the cost here, and the field cost too when this spot makes it dearer. */
    private Component costLabel() {
        List<Glyph> spell = drawnGlyphs();
        int here = Math.round(SpellGrammar.cost(spell, dev.agartha.client.LeylineClearing.strength()));
        int inField = Math.round(SpellGrammar.cost(spell));
        return here == inField ? Component.translatable("screen.agartha.glyph_wheel.cost", here)
                : Component.translatable("screen.agartha.glyph_wheel.cost_weak", here, inField);
    }

    /** A glyph's description; for Invert, what it would turn the chosen Effect into. */
    private net.minecraft.network.chat.MutableComponent invertText(Option o) {
        if (o.id().getPath().equals("invert") && drawn.size() >= 2) {
            ResourceLocation effect = drawn.get(1);
            Component name = Component.translatable(Spells.glyphKey(effect));
            return dev.agartha.vril.GlyphEffects.INVERTIBLE.contains(effect.getPath())
                    ? Component.translatable("glyph.agartha.invert.as." + effect.getPath(), name)
                    : Component.translatable("screen.agartha.glyph_wheel.invert.none", name);
        }
        return Component.translatable(Spells.glyphKey(o.id()) + ".desc");
    }

    private List<Component> tooltip(Option o) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(Spells.glyphKey(o.id())).withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("glyph.agartha.kind." + o.glyph().kind().getSerializedName())
                .withStyle(ChatFormatting.GRAY));
        lines.add(invertText(o).withStyle(ChatFormatting.WHITE));
        if (!o.binds()) {
            lines.add(Component.translatable("screen.agartha.glyph_wheel.does_not_bind").withStyle(ChatFormatting.RED));
        }
        return lines;
    }

    private static void blitSpriteAlpha(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int width,
            int height, float alpha) {
        graphics.setColor(1.0F, 1.0F, 1.0F, alpha);
        graphics.blitSprite(sprite, x, y, width, height);
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
    }
}
