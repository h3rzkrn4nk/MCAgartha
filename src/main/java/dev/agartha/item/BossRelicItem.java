package dev.agartha.item;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** A boss's verse or relic ({@link dev.agartha.boss.BossRewards}): its description from {@code item.agartha.<id>.desc}. */
public class BossRelicItem extends Item {
    private final boolean curio;

    public BossRelicItem(Properties properties, boolean curio) {
        super(properties);
        this.curio = curio;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context,
                                java.util.List<Component> builder, TooltipFlag flag) {
        builder.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
        builder.add(Component.translatable(curio ? "item.agartha.relic.worn" : "item.agartha.verse.hint")
                .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
    }
}
