package dev.agartha.client.vril;

import dev.agartha.Agartha;
import dev.agartha.client.gui.GuiTextures;
import dev.agartha.crossing.AgarthaAttachments;
import dev.agartha.network.PrepareSpellPayload;
import dev.agartha.vril.Glyph;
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
 * bind. Right-click takes back the last glyph; Escape cancels. Only learned glyphs appear;
 * effects that do not bind with the chosen Form show locked.
 *
 * <p>Beside the wheel sit {@link VrilData#SPELL_SLOTS} saved spells: 1-5 (or a click) binds one
 * at once, anywhere. Spells are saved to the slots in a kindled Wayshrine's dialog
 * ({@link WayshrineScreen}).
 */
final class GlyphWheelScreen extends Screen {
    private static final ResourceLocation RING = tex("ring");
    private static final ResourceLocation HUB = tex("hub");
    private static final ResourceLocation WEDGE = tex("wedge_highlight");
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

    private record Option(ResourceLocation id, Glyph glyph, boolean binds, int segment) {}

    private final List<ResourceLocation> drawn = new ArrayList<>();
    private List<Option> options = List.of();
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
        if (registry.isEmpty()) {
            options = List.of();
            return;
        }
        VrilData data = data();
        Glyph.Kind kind = drawn.isEmpty() ? Glyph.Kind.FORM
                : drawn.size() == 1 ? Glyph.Kind.EFFECT : Glyph.Kind.MODIFIER;
        List<Option> found = new ArrayList<>();
        if (drawn.size() < SpellGrammar.MAX_LENGTH) {
            for (Holder.Reference<Glyph> holder : registry.get().holders().toList()) {
                ResourceLocation id = holder.key().location();
                Glyph g = holder.value();
                if (g.kind() != kind || !data.glyphs().contains(id) || drawn.contains(id)) continue;
                boolean binds = kind != Glyph.Kind.EFFECT || g.forms().isEmpty() || g.forms().contains(drawn.get(0));
                found.add(new Option(id, g, binds, 0));
            }
        }
        found.sort((a, b) -> a.id().compareTo(b.id()));
        List<Option> placed = new ArrayList<>(found.size());
        int n = Math.min(found.size(), SEGMENTS);
        for (int i = 0; i < n; i++) {
            Option o = found.get(i);
            placed.add(new Option(o.id(), o.glyph(), o.binds(), Math.round((float) i * SEGMENTS / n) % SEGMENTS));
        }
        options = placed;
    }

    private int size() {
        return Math.min(200, height - 48);
    }

    private float scale() {
        return (float) size() / TEXTURE;
    }

    private @Nullable Option hovered(double mouseX, double mouseY) {
        double dx = mouseX - width / 2.0, dy = mouseY - height / 2.0;
        double distance = Math.sqrt(dx * dx + dy * dy);
        float k = scale();
        if (distance < INNER * k * 0.8 || distance > OUTER * k * 1.15) return null;
        double degrees = Math.toDegrees(Math.atan2(dy, dx)) + 90.0;
        int segment = Math.floorMod((int) Math.round(degrees / (360.0 / SEGMENTS)), SEGMENTS);
        for (Option o : options) if (o.segment() == segment) return o;
        return null;
    }

    private boolean overHub(double mouseX, double mouseY) {
        double dx = mouseX - width / 2.0, dy = mouseY - height / 2.0;
        return dx * dx + dy * dy < Math.pow(INNER * scale() * 0.8, 2);
    }

    @Override
    public void tick() {
        heldTicks++;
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

    // ---- Saved spells ----

    /** Binds the spell saved in {@code slot} and closes the wheel. */
    private void bindSlot(int slot) {
        List<ResourceLocation> saved = data().slot(slot);
        if (saved.size() < 2) return;
        PacketDistributor.sendToServer(new PrepareSpellPayload(List.copyOf(saved)));
        onClose();
    }

    /** Left edge of the saved-spell column: right of the wheel, or left of it on a narrow screen. */
    private int slotsX() {
        int right = width / 2 + size() / 2 + 14;
        return right + ROW_WIDTH <= width - 4 ? right : Math.max(4, width / 2 - size() / 2 - 14 - ROW_WIDTH);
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
        graphics.drawCenteredString(font, Component.translatable("screen.agartha.glyph_wheel.slots"), x + ROW_WIDTH / 2,
                y - 12, 0xFFF3E7C4);
        for (int i = 0; i < VrilData.SPELL_SLOTS; i++) {
            List<ResourceLocation> saved = data.slot(i);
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
            for (ResourceLocation id : saved) {
                Glyph g = registry.map(r -> r.get(id)).orElse(null);
                if (g != null) {
                    blitSpriteAlpha(graphics, g.icon(), ix, ry + 3, ROW_ICON, ROW_ICON,
                        data.glyphs().contains(id) ? 1F : 0.35F);
                }
                ix += ROW_ICON + 2;
            }
        }
        graphics.drawCenteredString(font, Component.translatable("screen.agartha.glyph_wheel.slots_hint"), width / 2,
                height - 14, 0xFF9FB0AC);
        if (hovered >= 0) {
            List<Component> lines = new ArrayList<>();
            List<ResourceLocation> saved = data.slot(hovered);
            String key = String.valueOf(hovered + 1);
            if (!saved.isEmpty()) {
                lines.add(Spells.spellName(saved).copy().withStyle(ChatFormatting.GOLD));
                lines.add(Component.translatable("screen.agartha.glyph_wheel.slot.bind", key).withStyle(ChatFormatting.GRAY));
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
        float k = scale();
        int cx = width / 2, cy = height / 2;
        int x0 = cx - size / 2, y0 = cy - size / 2;
        GuiTextures.blit(graphics, RING, x0, y0, size, size, TEXTURE, TEXTURE);

        Option hover = hovered(mouseX, mouseY);
        if (hover != null) {
            graphics.pose().pushPose();
            graphics.pose().translate(cx, cy, 0.0F);
            graphics.pose().mulPose(Axis.ZP.rotation((float) Math.toRadians(hover.segment() * (360.0 / SEGMENTS))));
            GuiTextures.blit(graphics, WEDGE, -size / 2, -size / 2, size, size, TEXTURE, TEXTURE);
            graphics.pose().popPose();
        }

        float slotRadius = (INNER + OUTER) / 2F * k;
        for (Option o : options) {
            double angle = Math.toRadians(o.segment() * (360.0 / SEGMENTS) - 90.0);
            int sx = cx + (int) Math.round(Math.cos(angle) * slotRadius) - SLOT_SIZE / 2;
            int sy = cy + (int) Math.round(Math.sin(angle) * slotRadius) - SLOT_SIZE / 2;
            ResourceLocation frame = !o.binds() ? SLOT_LOCKED : o == hover ? SLOT_HOVER : SLOT;
            GuiTextures.blit(graphics, frame, sx, sy, SLOT_SIZE, SLOT_SIZE, SLOT_SIZE, SLOT_SIZE);
            blitSpriteAlpha(graphics, o.glyph().icon(), sx + 5, sy + 5, 16, 16,
                    o.binds() ? 1F : 0.35F);
        }

        int hub = Math.round(INNER * 2F * k * 0.95F);
        GuiTextures.blit(graphics, HUB, cx - hub / 2, cy - hub / 2, hub, hub, 64, 64);
        drawSequence(graphics, cx, cy);

        graphics.drawCenteredString(font, stepLabel(), cx, y0 - 14, 0xFFF3E7C4);
        if (drawn.size() >= 2) {
            graphics.drawCenteredString(font, Spells.spellName(drawn), cx, y0 + size + 4, 0xFFFFE7A8);
            graphics.drawCenteredString(font, costLabel(),
                    cx, y0 + size + 15, 0xFFB9D2DB);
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
            default -> drawn.size() < SpellGrammar.MAX_LENGTH && !options.isEmpty()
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

    private List<Component> tooltip(Option o) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(Spells.glyphKey(o.id())).withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("glyph.agartha.kind." + o.glyph().kind().getSerializedName())
                .withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(Spells.glyphKey(o.id()) + ".desc").withStyle(ChatFormatting.WHITE));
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
