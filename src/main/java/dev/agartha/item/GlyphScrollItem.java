package dev.agartha.item;

import dev.agartha.vril.Spells;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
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
 */
public final class GlyphScrollItem extends Item {
    public GlyphScrollItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResultHolder.success(stack);
        if (Spells.learnFromScroll(serverPlayer) == null) return InteractionResultHolder.fail(stack);
        level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 0.8F);
        stack.consume(1, player);
        return InteractionResultHolder.success(stack);
    }
}
