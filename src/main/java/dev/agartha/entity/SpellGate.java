package dev.agartha.entity;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.vril.Spells;
import dev.agartha.vril.WayshrineBlock;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import dev.agartha.compat.ValueInput;
import dev.agartha.compat.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Gate: one end of a passage between two lit shrines. Anyone stepping in comes out at the other
 * end. It closes when its time ends or either shrine goes dormant.
 */
public final class SpellGate extends SpellConstruct {
    private BlockPos shrine = BlockPos.ZERO, otherShrine = BlockPos.ZERO;
    private Vec3 exit = Vec3.ZERO;
    private static final String COOLDOWN = "agartha.gate_cooldown";

    public SpellGate(EntityType<? extends SpellGate> type, Level level) {
        super(type, level);
    }

    public void link(BlockPos shrine, BlockPos otherShrine, Vec3 exit) {
        this.shrine = shrine;
        this.otherShrine = otherShrine;
        this.exit = exit;
    }

    @Override
    protected void serverTick(ServerLevel level) {
        if (tickCount % 20 == 0 && (!lit(level, shrine) || (level.isLoaded(otherShrine) && !lit(level, otherShrine)))) {
            fade();
            return;
        }
        long now = level.getGameTime();
        for (Entity e : level.getEntities(this, getBoundingBox(), e -> e.isAlive() && !(e instanceof SpellConstruct)
                && !e.isPassenger())) {
            if ((e.getPersistentData().contains(COOLDOWN, net.minecraft.nbt.Tag.TAG_ANY_NUMERIC) ? e.getPersistentData().getLong(COOLDOWN) : 0L) > now) continue;
            e.getPersistentData().putLong(COOLDOWN, now + 60);
            e.teleportTo(level, exit.x, exit.y, exit.z, Set.of(), e.getYRot(), e.getXRot());
            level.playSound(null, BlockPos.containing(exit), AgarthaSounds.cue("spell.blink"),
                    net.minecraft.sounds.SoundSource.PLAYERS, 0.6F, 1F);
        }
    }

    private static boolean lit(ServerLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return state.getBlock() instanceof WayshrineBlock && state.hasProperty(WayshrineBlock.LIT)
                && state.getValue(WayshrineBlock.LIT);
    }

    @Override
    protected void clientTick() {
        for (int i = 0; i < 3; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            level().addParticle(Spells.particleFor("ward"), getX() + Math.cos(a) * 0.6, getY() + random.nextDouble() * 2.2,
                    getZ() + Math.sin(a) * 0.6, 0, 0, 0);
        }
    }

    @Override
    protected void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        ValueOutput output = new ValueOutput(tag, registryAccess());
        super.addAdditionalSaveData(tag);
        output.store("shrine", BlockPos.CODEC, shrine);
        output.store("other_shrine", BlockPos.CODEC, otherShrine);
        output.store("exit", Vec3.CODEC, exit);
    }

    @Override
    protected void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        ValueInput input = new ValueInput(tag, registryAccess());
        super.readAdditionalSaveData(tag);
        shrine = input.read("shrine", BlockPos.CODEC).orElse(BlockPos.ZERO);
        otherShrine = input.read("other_shrine", BlockPos.CODEC).orElse(BlockPos.ZERO);
        exit = input.read("exit", Vec3.CODEC).orElse(Vec3.ZERO);
    }
}
