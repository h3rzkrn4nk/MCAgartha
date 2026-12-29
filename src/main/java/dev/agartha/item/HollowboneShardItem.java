package dev.agartha.item;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.vril.Spells;
import dev.agartha.vril.VrilBalance;
import dev.agartha.vril.VrilData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Hollowbone (design §7, "late, risky"): the Hollowed's raw Vril. Breaking a shard releases
 * Vril and corruption. (The Hollow Path itself is awakened at a kindled Wayshrine.)
 */
public final class HollowboneShardItem extends Item {
    private static final int COOLDOWN = 40;

    public HollowboneShardItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResultHolder.success(stack);
        VrilData data = Spells.data(serverPlayer);
        data.setVril(data.vril() + VrilBalance.HOLLOWBONE_VRIL);
        if (!player.getAbilities().instabuild) {
            data.addCorruption(VrilBalance.HOLLOWBONE_CORRUPTION);
            stack.shrink(1);
        }
        player.getCooldowns().addCooldown(this, COOLDOWN);
        serverPlayer.level().playSound(null, player.blockPosition(), AgarthaSounds.cue("item.hollowbone.call"),
                SoundSource.PLAYERS, 0.5F, 1F);
        serverPlayer.displayClientMessage(Component.translatable("message.agartha.hollowbone.used"), true);
        Spells.sync(serverPlayer);
        return InteractionResultHolder.success(stack);
    }
}
