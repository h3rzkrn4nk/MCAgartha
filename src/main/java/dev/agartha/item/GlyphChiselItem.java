package dev.agartha.item;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.registry.AgarthaEntities;
import dev.agartha.vril.Glyph;
import dev.agartha.vril.RelicTabletItem;
import dev.agartha.vril.Spells;
import dev.agartha.vril.VrilBalance;
import dev.agartha.vril.VrilData;
import dev.agartha.vril.VrilField;
import dev.agartha.vril.VrilRegistries;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * The Glyph Chisel (Focuses and Items.md, "Glyph items"): copies a glyph you know onto paper as
 * a fixed Glyph Scroll, at a lit shrine of any kind. Crouch-use picks the next glyph that will
 * hold to paper; use, with paper in the off hand, carves it, for 5 attunement, a Vril crystal and
 * 10 of the chisel's durability. Only shrine-taught glyphs of tiers 1 and 2 (and the shrines'
 * Forms and Modifiers) copy; faction glyphs, Leyline and relics never do.
 */
public final class GlyphChiselItem extends Item {
    /** Faction glyphs, never copied: they come from their faction alone. */
    private static final Set<String> FACTION_GLYPHS = Set.of("invert", "hollow_step", "hover", "gate");
    private static final double SHRINE_REACH = 8;

    public GlyphChiselItem(Properties properties) {
        super(properties);
    }

    /** Whether {@code glyph} will hold to paper. */
    public static boolean copyable(Identifier id, Glyph glyph) {
        return glyph.learnedFrom() == Glyph.Source.SHRINE && glyph.tier() <= 2 && !FACTION_GLYPHS.contains(id.getPath())
                && !Glyph.NO_SHRINE.equals(glyph.shrine());
    }

    /** The glyphs {@code data} could copy, sorted. */
    public static List<Identifier> copyable(Map<Identifier, Glyph> glyphs, VrilData data) {
        return data.glyphs().stream().filter(id -> glyphs.get(id) != null && copyable(id, glyphs.get(id)))
                .sorted().toList();
    }

    @Override
    public Component getName(ItemStack stack) {
        Identifier glyph = RelicTabletItem.glyph(stack);
        return glyph == null ? super.getName(stack)
                : Component.translatable("item.agartha.glyph_chisel.set", Component.translatable(Spells.glyphKey(glyph)));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        ItemStack chisel = player.getItemInHand(hand);
        Registry<Glyph> registry = sp.level().registryAccess().lookupOrThrow(VrilRegistries.GLYPH);
        Map<Identifier, Glyph> glyphs = new java.util.HashMap<>();
        registry.listElements().forEach(h -> glyphs.put(h.key().identifier(), h.value()));
        VrilData data = Spells.data(sp);
        List<Identifier> options = copyable(glyphs, data);
        if (player.isShiftKeyDown()) {
            if (options.isEmpty()) {
                sp.sendOverlayMessage(Component.translatable("message.agartha.chisel.nothing"));
                return InteractionResult.FAIL;
            }
            Identifier now = RelicTabletItem.glyph(chisel);
            int next = (options.indexOf(now) + 1) % options.size();
            ItemStack set = RelicTabletItem.of(chisel.getItem(), options.get(next));
            chisel.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                    set.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA));
            sp.sendOverlayMessage(Component.translatable("message.agartha.chisel.chosen",
                    Component.translatable(Spells.glyphKey(options.get(next)))));
            return InteractionResult.SUCCESS_SERVER;
        }
        Identifier glyph = RelicTabletItem.glyph(chisel);
        if (glyph == null || !data.glyphs().contains(glyph)) {
            sp.sendOverlayMessage(Component.translatable("message.agartha.chisel.choose"));
            return InteractionResult.FAIL;
        }
        if (glyphs.get(glyph) == null || !copyable(glyph, glyphs.get(glyph))) {
            sp.sendOverlayMessage(Component.translatable("message.agartha.chisel.wont_hold"));
            return InteractionResult.FAIL;
        }
        ItemStack paper = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (!paper.is(Items.PAPER)) {
            sp.sendOverlayMessage(Component.translatable("message.agartha.chisel.needs_paper"));
            return InteractionResult.FAIL;
        }
        if (!VrilField.nearLitShrine(sp.level(), sp.blockPosition(), (int) SHRINE_REACH)) {
            sp.sendOverlayMessage(Component.translatable("message.agartha.chisel.needs_shrine"));
            return InteractionResult.FAIL;
        }
        boolean free = player.getAbilities().instabuild;
        int crystal = findCrystal(player);
        if (!free && crystal < 0) {
            sp.sendOverlayMessage(Component.translatable("message.agartha.chisel.needs_crystal"));
            return InteractionResult.FAIL;
        }
        if (!free && !data.spendAttunement(VrilBalance.CHISEL_ATTUNEMENT)) {
            sp.sendOverlayMessage(Component.translatable("message.agartha.chisel.needs_attunement", VrilBalance.CHISEL_ATTUNEMENT));
            return InteractionResult.FAIL;
        }
        if (!free) {
            player.getInventory().getItem(crystal).shrink(1);
            paper.shrink(1);
            chisel.hurtAndBreak(VrilBalance.CHISEL_WEAR, sp, hand);
        }
        ItemStack scroll = GlyphScrollItem.of(AgarthaEntities.GLYPH_SCROLL.get(), glyph);
        if (!player.addItem(scroll)) player.drop(scroll, false);
        Spells.sync(sp);
        level.playSound(null, player.blockPosition(), AgarthaSounds.cue("item.glyph_chisel.carve"), SoundSource.PLAYERS, 1F, 1F);
        sp.sendOverlayMessage(Component.translatable("message.agartha.chisel.carved",
                Component.translatable(Spells.glyphKey(glyph))));
        return InteractionResult.SUCCESS_SERVER;
    }

    private static int findCrystal(Player player) {
        Item crystal = AgarthaBlocks.VRIL_CRYSTAL.get().asItem();
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).is(crystal)) return i;
        }
        return -1;
    }
}
