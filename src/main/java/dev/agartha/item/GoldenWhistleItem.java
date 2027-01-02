package dev.agartha.item;

import dev.agartha.entity.WhaleBond;
import dev.agartha.registry.AgarthaItems;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** Takes the blower to their sky whale. */
public final class GoldenWhistleItem extends Item {
    private static final int COOLDOWN = 100;

    public GoldenWhistleItem(Properties properties) {
        super(properties);
    }

    public static boolean heldBy(Player player) {
        var whistle = AgarthaItems.GOLDEN_WHISTLE.get();
        return player.getMainHandItem().is(whistle) || player.getOffhandItem().is(whistle);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
            Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.translatable("item.agartha.golden_whistle.tooltip", Component.keybind("key.agartha.action"))
                .withStyle(ChatFormatting.GRAY));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer server) {
            ItemStack whistle = player.getItemInHand(hand);
            boolean boarded = WhaleBond.call(server) != null;
            player.getCooldowns().addCooldown(whistle, COOLDOWN);
            if (boarded) whistle.hurtAndBreak(1, server, hand);
        }
        return InteractionResult.SUCCESS;
    }
}
