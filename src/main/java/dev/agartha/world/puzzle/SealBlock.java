package dev.agartha.world.puzzle;

import dev.agartha.quest.Quests;
import dev.agartha.registry.AgarthaItems;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A Vael seal: unbreakable stone that closes a door in a temple until its puzzle is solved
 * ({@link PuzzleDoors}). {@link #PUZZLE} says which kind of puzzle opens it and {@link #HINT}
 * which inscription it shows when touched ({@code message.agartha.seal.<puzzle>.<hint>}).
 */
public final class SealBlock extends Block {
    public enum Puzzle implements StringRepresentable {
        /** Floor levers: each must be up or down as its hidden key says. */
        LEVERS,
        /** Campfires: exactly the keyed ones must burn. */
        FIRES,
        /** A beam from an end rod, turned by lightning-rod mirrors, must strike the seal. */
        LIGHT,
        /** Offering Bowls: each must hold the item its hidden key names. */
        OFFERING,
        /** Opened by code when a trial is won (the Sun Temple dome). */
        TRIAL,
        /** Opened by code when the Castle in the Sky's sighting markers point right (SkyArchive). */
        SIGHTS;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final EnumProperty<Puzzle> PUZZLE = EnumProperty.create("puzzle", Puzzle.class);
    public static final IntegerProperty HINT = IntegerProperty.create("hint", 0, 7);

    public SealBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PUZZLE, Puzzle.LEVERS).setValue(HINT, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PUZZLE, HINT);
    }

    /** The fragment goes into the lock. Whoever has already reported the Astral road needs none. */
    private static boolean openObservatory(ServerPlayer player, BlockPos pos) {
        var held = player.getMainHandItem();
        boolean fragment = held.is(AgarthaItems.THRESHOLD_FRAGMENT.get());
        if (!fragment && !Quests.log(player).done.containsKey(ResourceLocation.fromNamespaceAndPath("agartha", "beyond_the_threshold"))) {
            return false;
        }
        var level = player.serverLevel();
        // Every tile of the 3 by 3 panel is within two blocks of the one touched.
        var panel = PuzzleDoors.sealsNear(level, pos, 2, Puzzle.TRIAL).stream()
                .filter(p -> p.getZ() == pos.getZ() && level.getBlockState(p).getValue(HINT) == 5).toList();
        PuzzleDoors.open(level, panel, pos);
        if (fragment) held.consume(1, player);
        // The observatory charts the Astral road: everyone who saw it open may now dream toward the Guardian.
        for (ServerPlayer near : level.players()) {
            if (near.blockPosition().closerThan(pos, 16)) dev.agartha.boss.DreamEncounterManager.unlock(near);
        }
        return true;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        if (player instanceof ServerPlayer serverPlayer) {
            boolean observatory = state.getValue(PUZZLE) == Puzzle.TRIAL && state.getValue(HINT) == 5;
            if (observatory && openObservatory(serverPlayer, pos)) return InteractionResult.CONSUME;
            serverPlayer.sendSystemMessage(Component.translatable("message.agartha.seal."
                    + state.getValue(PUZZLE).getSerializedName() + "." + state.getValue(HINT)));
            if (observatory) {
                serverPlayer.sendSystemMessage(Component.translatable("message.agartha.warden.shell"));
            }
            PuzzleDoors.check(serverPlayer.serverLevel(), pos);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.SUCCESS;
    }
}
