package dev.agartha.item;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** One half of the Sun-Lens: joined with the other half on the High Archive's Star Lens. */
public final class SunLensHalfItem extends Item {
    public SunLensHalfItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display,
                                Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable("item.agartha.sun_lens_half.desc").withStyle(ChatFormatting.GRAY));
    }
}
