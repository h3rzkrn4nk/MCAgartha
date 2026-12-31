package dev.agartha.client.compat;

import dev.agartha.world.fruit.FruitCrownBlock;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.PinkPetalsBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.WaterlilyBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Reuse the active pack's vanilla plant materials; never assume numeric IDs.
 * Runs on material-map rebuild, including pack reloads, not during rendering.
 */
public final class IrisFoliageMaterials {
    private static final Set<String> STATIONARY_BUSHES = Set.of("coconut_cluster", "glow_fungi",
            "azurecap_shelf", "dreamcap_shelf", "cloudcedar_mist_moss", "pearlcap_small", "dusk_mushroom", "mire_mushroom", "hot_spring_toadstool",
            // Fruit on its stem, and plants that lie on the ground or are made of stone.
            "mango_fruit", "banana_bunch", "papaya_fruit", "dragonfruit_cactus", "passionfruit_vine", "crystal_sprout");

    public static void addAliases(Object2IntMap<BlockState> original, Object2IntMap<BlockState> result) {
        for (Block block : BuiltInRegistries.BLOCK) {
            var id = BuiltInRegistries.BLOCK.getKey(block);
            if (!id.getNamespace().equals("agartha")) continue;
            Block analogue = analogue(block, id.getPath());
            if (analogue == null) continue;
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                // A shader pack's own state-specific Agartha support takes precedence.
                if (original.containsKey(state)) continue;
                BlockState vanilla = analogue.withPropertiesOf(state);
                if (!original.containsKey(vanilla)) continue;
                int material = original.getInt(vanilla);
                if (material >= 0) result.put(state, material);
            }
        }
    }

    private static Block analogue(Block block, String name) {
        // Includes grove, Lanternfruit and crystal-laced leaves. Copying matching
        // properties preserves waterlogging, persistence, distance and plant halves.
        if (block instanceof LeavesBlock || block instanceof FruitCrownBlock) return Blocks.OAK_LEAVES;
        if (block instanceof SaplingBlock) return Blocks.OAK_SAPLING;
        if (block instanceof DoublePlantBlock) return Blocks.TALL_GRASS;
        if (block instanceof CropBlock) return block.defaultBlockState().hasProperty(BlockStateProperties.AGE_3)
                ? Blocks.BEETROOTS : Blocks.WHEAT;
        if (block instanceof VineBlock) return Blocks.VINE;
        if (block instanceof WaterlilyBlock) return Blocks.LILY_PAD;
        if (block instanceof PinkPetalsBlock) return Blocks.PINK_PETALS;
        if (block instanceof BushBlock && !STATIONARY_BUSHES.contains(name)) return Blocks.DANDELION;
        return null;
    }

    private IrisFoliageMaterials() {}
}
