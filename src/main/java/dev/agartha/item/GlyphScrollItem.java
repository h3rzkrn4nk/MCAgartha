package dev.agartha.item;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.vril.RelicTabletItem;
import dev.agartha.vril.Spells;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * A Vael glyph scroll: read it to learn one glyph, as at a kindled Wayshrine but without the
 * attunement or putting a shrine to sleep ({@link Spells#learnFromScroll}). Found at Wayshrine
 * sites and given by Elder Ilsa (design §6: glyphs from ruins, NPCs and quests).
 *
 * <p>A <em>fixed</em> scroll carries one glyph (a {@code glyph} entry in its custom data, the same
 * as a named Relic Tablet's): carved with the Glyph Chisel, made from Glyph Fragments, or handed
 * out by a structure. It teaches that glyph, sealed until its Path is active.
 */
public final class GlyphScrollItem extends Item {
    public GlyphScrollItem(Properties properties) {
        super(properties);
    }

    /** A fixed scroll of {@code glyph}. */
    public static ItemStack of(Item item, ResourceLocation glyph) {
        return RelicTabletItem.of(item, glyph);
    }

    /** Whether this scroll was pieced together from Glyph Fragments. */
    public static boolean fromFragments(ItemStack stack) {
        var data = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        return data != null && (data.copyTag().contains("from_fragments", net.minecraft.nbt.Tag.TAG_ANY_NUMERIC) ? data.copyTag().getBoolean("from_fragments") : false);
    }

    @Override
    public Component getName(ItemStack stack) {
        ResourceLocation glyph = RelicTabletItem.glyph(stack);
        return glyph == null ? super.getName(stack)
                : Component.translatable("item.agartha.glyph_scroll.of", Component.translatable(Spells.glyphKey(glyph)));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResultHolder.success(stack);
        ResourceLocation glyph = RelicTabletItem.glyph(stack);
        // A scroll pieced from Glyph Fragments is Invert; once Invert is known, it is any lesson.
        if (glyph != null && fromFragments(stack) && Spells.data(serverPlayer).glyphs().contains(glyph)) glyph = null;
        if ((glyph == null ? Spells.learnFromScroll(serverPlayer) : Spells.learnFromTablet(serverPlayer, glyph)) == null) {
            return InteractionResultHolder.fail(stack);
        }
        level.playSound(null, player.blockPosition(), AgarthaSounds.cue("item.scroll.read"), SoundSource.PLAYERS, 1.0F, 1F);
        stack.consume(1, player);
        return InteractionResultHolder.success(stack);
    }
}
