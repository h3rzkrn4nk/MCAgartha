package dev.agartha.climbing;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** The Climbing Clip: worn on the belt, it clips the climber into rope ({@link RopeClip}). */
public class ClimbingClipItem extends Item {
    public ClimbingClipItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display,
                                Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable("item.agartha.climbing_clip.desc").withStyle(ChatFormatting.GRAY));
    }
}
