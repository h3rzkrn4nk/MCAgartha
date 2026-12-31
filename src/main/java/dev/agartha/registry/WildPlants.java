package dev.agartha.registry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Small wild plants that also stand on the ground of their own biome: sand, snow, bare rock, ash or the dreaming lands' stone. */
final class WildPlants {
    enum Ground {
        SOIL, DRY, FROST, ROCK, ASH, DREAM,
        /** Any full upper face, for plants of the caves. */
        SURFACE;

        private final TagKey<Block> tag = TagKey.create(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath("agartha", "plant_ground/" + name().toLowerCase(java.util.Locale.ROOT)));

        private boolean holds(BlockState state, BlockGetter level, BlockPos pos) {
            return switch (this) {
                case SOIL -> false;
                case SURFACE -> state.isFaceSturdy(level, pos, Direction.UP);
                default -> state.is(tag);
            };
        }
    }

    static final class Single extends FloraFireBlocks.Plant {
        private final Ground ground;

        Single(Ground ground, Properties properties) {
            super(properties);
            this.ground = ground;
        }

        @Override
        protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
            return super.mayPlaceOn(state, level, pos) || ground.holds(state, level, pos);
        }
    }

    static final class Tall extends DoublePlantBlock implements FloraFireBlocks.FireValues {
        private final Ground ground;

        Tall(Ground ground, Properties properties) {
            super(properties);
            this.ground = ground;
        }

        @Override
        protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
            return super.mayPlaceOn(state, level, pos) || ground.holds(state, level, pos);
        }

        @Override
        public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction face) {
            return 100;
        }

        @Override
        public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction face) {
            return 60;
        }
    }

    private WildPlants() {}
}
