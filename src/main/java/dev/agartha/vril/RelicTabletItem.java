package dev.agartha.vril;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import javax.annotation.Nullable;

/**
 * A Relic Tablet, found in Vael ruins: reading it teaches one relic glyph the reader doesn't know.
 * A tablet can also name one glyph (custom data {@code glyph}); the creative menu holds one for
 * every glyph no shrine teaches, so each can be learned on demand.
 */
public final class RelicTabletItem extends Item {
    private static final String GLYPH = "glyph";

    public RelicTabletItem(Properties properties) {
        super(properties);
    }

    /** A tablet that teaches {@code glyph}. */
    public static ItemStack of(Item item, ResourceLocation glyph) {
        ItemStack stack = new ItemStack(item);
        CompoundTag tag = new CompoundTag();
        tag.putString(GLYPH, glyph.toString());
        CustomData.set(DataComponents.CUSTOM_DATA, stack, tag);
        return stack;
    }

    /** The glyph this tablet names, or null for an ordinary (random relic) tablet. */
    public static @Nullable ResourceLocation glyph(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || data.isEmpty()) return null;
        String id = (data.copyTag().contains(GLYPH, net.minecraft.nbt.Tag.TAG_STRING) ? data.copyTag().getString(GLYPH) : "");
        return id.isEmpty() ? null : ResourceLocation.tryParse(id);
    }

    @Override
    public Component getName(ItemStack stack) {
        ResourceLocation glyph = glyph(stack);
        return glyph == null ? super.getName(stack)
                : Component.translatable("item.agartha.relic_tablet.of", Component.translatable(Spells.glyphKey(glyph)));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResultHolder.success(stack);
        ResourceLocation glyph = glyph(stack);
        if ((glyph == null ? Spells.learnRelic(serverPlayer) : Spells.learnFromTablet(serverPlayer, glyph)) == null) {
            return InteractionResultHolder.fail(stack);
        }
        if (!player.getAbilities().instabuild) stack.shrink(1);
        return InteractionResultHolder.success(stack);
    }
}
