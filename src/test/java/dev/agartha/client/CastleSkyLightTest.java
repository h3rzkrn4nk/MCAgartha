package dev.agartha.client;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.junit.jupiter.api.Test;

class CastleSkyLightTest {
    private static BlockGetter column(Map<Integer, BlockState> states) {
        return new BlockGetter() {
            @Override public BlockState getBlockState(BlockPos pos) {
                return states.getOrDefault(pos.getY(), Blocks.AIR.defaultBlockState());
            }
            @Override public BlockEntity getBlockEntity(BlockPos pos) { return null; }
            @Override public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
            @Override public int getHeight() { return 768; }
            @Override public int getMinBuildHeight() { return -64; }
        };
    }

    @Test void distantCastleLeavesLightShadeButGroundAndCavesStayDark() {
        var scanned = CastleSkyLight.scan(column(Map.of(
                300, Blocks.STONE.defaultBlockState(), 64, Blocks.STONE.defaultBlockState())), 0, 0, 300);
        assertEquals(12, scanned.at(65));
        assertEquals(12, scanned.at(299));
        assertEquals(0, scanned.at(64));
        assertEquals(0, scanned.at(40));
        assertEquals(0, scanned.at(300), "Castle interiors use their original lighting");
    }

    @Test void localRoofsAndSlabsStillBlockTheDiffuseLight() {
        for (var roof : new BlockState[] {Blocks.STONE.defaultBlockState(), Blocks.OAK_SLAB.defaultBlockState()}) {
            var scanned = CastleSkyLight.scan(column(Map.of(90, roof)), 0, 0, 300);
            assertEquals(12, scanned.at(91));
            assertEquals(0, scanned.at(89));
        }
    }

    @Test void foliageFiltersTheDiffuseLightAndRoofChangesCanBeRescanned() {
        var leaves = Blocks.OAK_LEAVES.defaultBlockState();
        var scanned = CastleSkyLight.scan(column(Map.of(90, leaves, 89, leaves)), 0, 0, 300);
        assertEquals(12, scanned.at(91));
        assertEquals(10, scanned.at(88));
        assertEquals(12, CastleSkyLight.scan(column(Map.of()), 0, 0, 300).at(88));
    }
}
