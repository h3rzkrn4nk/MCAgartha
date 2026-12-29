package dev.agartha.item;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.vril.RitualKnowledge;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * A Rite Scroll: read it to learn one ritual (its {@code ritual} custom data entry, e.g.
 * {@code "agartha:rain"}), so the journal writes the rite out in full. Sold by faction elders and
 * found in chests; performing a rite teaches it just the same.
 */
public final class RiteScrollItem extends Item {
    public RiteScrollItem(Properties properties) {
        super(properties);
    }

    public static ItemStack of(Item item, ResourceLocation ritual) {
        ItemStack stack = new ItemStack(item);
        CompoundTag tag = new CompoundTag();
        tag.putString("ritual", ritual.toString());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    public static @Nullable ResourceLocation ritual(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return null;
        String id = data.copyTag().getString("ritual");
        return id.isEmpty() ? null : ResourceLocation.tryParse(id);
    }

    @Override
    public Component getName(ItemStack stack) {
        ResourceLocation ritual = ritual(stack);
        return ritual == null ? super.getName(stack)
                : Component.translatable("item.agartha.rite_scroll.of", RitualKnowledge.name(ritual));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<Component> tooltip,
            TooltipFlag flag) {
        tooltip.add(Component.translatable("item.agartha.rite_scroll.tooltip").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer serverPlayer)) return net.minecraft.world.InteractionResultHolder.success(stack);
        ResourceLocation ritual = ritual(stack);
        if (ritual == null || serverPlayer.level().registryAccess().lookupOrThrow(dev.agartha.vril.VrilRegistries.RITUAL)
                .get(net.minecraft.resources.ResourceKey.create(dev.agartha.vril.VrilRegistries.RITUAL, ritual)).isEmpty()) {
            serverPlayer.displayClientMessage(Component.translatable("message.agartha.ritual.scroll_blank"), true);
            return net.minecraft.world.InteractionResultHolder.fail(stack);
        }
        if (!RitualKnowledge.learn(serverPlayer, ritual)) {
            serverPlayer.displayClientMessage(Component.translatable("message.agartha.ritual.already_known", RitualKnowledge.name(ritual)), true);
            return net.minecraft.world.InteractionResultHolder.fail(stack);
        }
        level.playSound(null, player.blockPosition(), AgarthaSounds.cue("item.scroll.read"), SoundSource.PLAYERS, 1.0F, 1F);
        stack.consume(1, player);
        dev.agartha.quest.Journal.send(serverPlayer);
        return net.minecraft.world.InteractionResultHolder.success(stack);
    }
}
