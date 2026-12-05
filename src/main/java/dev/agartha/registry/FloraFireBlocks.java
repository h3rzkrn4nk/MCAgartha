package dev.agartha.registry;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.neoforged.neoforge.common.extensions.IBlockExtension;

/** Vanilla fire odds are identity maps, not copied block properties. */
public final class FloraFireBlocks {
    public interface FireValues extends IBlockExtension {
        @Override default int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction face) {
            return this instanceof LeavesBlock ? 60 : this instanceof RotatedPillarBlock ? 5 : 20;
        }
        @Override default int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction face) {
            return this instanceof LeavesBlock ? 30 : 5;
        }
    }
    public static class Wood extends Block implements FireValues { public Wood(Properties p) { super(p); } }
    public static class Pillar extends RotatedPillarBlock implements FireValues { public Pillar(Properties p) { super(p); } }
    public static class Leaves extends LeavesBlock implements FireValues { public Leaves(Properties p) { super(p); } }
    public static class Slab extends SlabBlock implements FireValues { Slab(Properties p) { super(p); } }
    public static class Stairs extends StairBlock implements FireValues { Stairs(BlockState s,Properties p) { super(s,p); } }
    public static class Fence extends FenceBlock implements FireValues { Fence(Properties p) { super(p); } }
    public static class Gate extends FenceGateBlock implements FireValues { Gate(Properties p) { super(WoodType.OAK,p); } }
    public static class Door extends DoorBlock implements FireValues { Door(Properties p) { super(BlockSetType.OAK,p); } }
    public static class Trapdoor extends TrapDoorBlock implements FireValues { Trapdoor(Properties p) { super(BlockSetType.OAK,p); } }
    public static class Button extends ButtonBlock implements FireValues { Button(Properties p) { super(BlockSetType.OAK,30,p); } }
    public static class Plate extends PressurePlateBlock implements FireValues { Plate(Properties p) { super(BlockSetType.OAK,p); } }
    public static class Ladder extends LadderBlock implements FireValues { Ladder(Properties p) { super(p); } }
    public static class Barrel extends BarrelBlock implements FireValues { Barrel(Properties p) { super(p); } }
    public static class Plant extends BushBlock implements FireValues {
        private static final MapCodec<Plant> CODEC = simpleCodec(Plant::new);

        Plant(Properties p) { super(p); }
        @Override protected MapCodec<? extends BushBlock> codec() { return CODEC; }
        @Override public int getFlammability(BlockState state,BlockGetter level,BlockPos pos,Direction face) { return 100; }
        @Override public int getFireSpreadSpeed(BlockState state,BlockGetter level,BlockPos pos,Direction face) { return 60; }
    }
    public static class Vine extends VineBlock implements FireValues {
        Vine(Properties p) { super(p); }
        @Override public int getFlammability(BlockState state,BlockGetter level,BlockPos pos,Direction face) { return 100; }
        @Override public int getFireSpreadSpeed(BlockState state,BlockGetter level,BlockPos pos,Direction face) { return 15; }
    }
    private FloraFireBlocks() {}
}
