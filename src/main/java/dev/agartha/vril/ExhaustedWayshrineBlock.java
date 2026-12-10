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
 * A shrine that has borne all its wakings: grey, cracked and cold for good. A shrine turns into its
 * used-up form when it goes dormant with none left ({@link Wayshrines}): an Exhausted Wayshrine, a
 * Sated Altar, a Fallen Waystone or a Clouded Lens. It answers no ritual (but the Rekindling, on
 * an Exhausted Wayshrine) and opens no dialog; it drops as itself, as a marker or decoration.
 */
public final class ExhaustedWayshrineBlock extends Block {
    private final ShrineType type;

    public ExhaustedWayshrineBlock(Properties properties) {
        this(properties, ShrineType.WAYSHRINE);
    }

    public ExhaustedWayshrineBlock(Properties properties, ShrineType type) {
        super(properties);
        this.type = type;
    }

    /** The kind of shrine this was. */
    public ShrineType shrineType() {
        return type;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.displayClientMessage(Component.translatable(type == ShrineType.WAYSHRINE
                    ? "message.agartha.wayshrine.exhausted" : type.key() + ".used_up"), true);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.SUCCESS;
    }
}
