package dev.agartha.world.cairn;

import dev.agartha.registry.AgarthaMagic;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Remembers who has taken this cairn's Rimeshard: one per player per cairn. */
public final class WhisperingCairnBlockEntity extends BlockEntity {
    private final Set<UUID> given = new HashSet<>();

    public WhisperingCairnBlockEntity(BlockPos pos, BlockState state) {
        super(AgarthaMagic.WHISPERING_CAIRN_ENTITY.get(), pos, state);
    }

    /** Records the gift; false if this player already had their shard from here. */
    public boolean give(UUID player) {
        if (!given.add(player)) return false;
        setChanged();
        return true;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!given.isEmpty()) output.store("given", UUIDUtil.CODEC.listOf(), List.copyOf(given));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        given.clear();
        input.read("given", UUIDUtil.CODEC.listOf()).ifPresent(given::addAll);
    }
}
