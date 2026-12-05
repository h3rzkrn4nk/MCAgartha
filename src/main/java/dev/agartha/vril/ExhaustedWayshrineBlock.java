package dev.agartha.vril;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A Wayshrine that has borne all its Kindlings: grey, cracked and cold for good. A Wayshrine
 * turns into one when it goes dormant with no Kindlings left ({@link Wayshrines}). It answers no
 * ritual and opens no dialog; it drops as itself, so it can be kept as a marker or decoration.
 */
public final class ExhaustedWayshrineBlock extends Block {
    public ExhaustedWayshrineBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.displayClientMessage(Component.translatable("message.agartha.wayshrine.exhausted"), true);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.SUCCESS;
    }
}
