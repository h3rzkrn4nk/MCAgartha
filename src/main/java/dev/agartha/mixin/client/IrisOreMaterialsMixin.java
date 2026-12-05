package dev.agartha.mixin.client;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Optional Iris 1.11.4+mc26.1.2 hook for ore and foliage materials. Prefer Complementary's documented generic ore
 * material when its ID layout is recognized; otherwise reuse vanilla IDs.
 * Explicit shader-pack Agartha mappings always win.
 */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings", remap = false)
public abstract class IrisOreMaterialsMixin {
    @ModifyVariable(method = "setBlockStateIds(Lit/unimi/dsi/fastutil/objects/Object2IntMap;)V",
            at = @At("HEAD"), argsOnly = true, require = 0, remap = false)
    private Object2IntMap<BlockState> agartha$materialAliases(Object2IntMap<BlockState> original) {
        if (original == null) return null;
        var result = new Object2IntOpenHashMap<BlockState>(original);
        result.defaultReturnValue(original.defaultReturnValue());
        dev.agartha.client.compat.IrisFoliageMaterials.addAliases(original, result);
        // Verified against Complementary Reimagined r5.10. Its generic ore path
        // detects ore pixels against the host texture, including blue-grey stone.
        // Check the ID layout before using that pack-specific material number.
        boolean complementary = original.getInt(Blocks.DIAMOND_ORE.defaultBlockState()) == 10320
                && original.getInt(Blocks.EMERALD_ORE.defaultBlockState()) == 10340
                && original.getInt(Blocks.REDSTONE_ORE.defaultBlockState()) == 10612;
        String[] hosts = {"vael_stone", "agartha_stone_grey", "agartha_stone_blue_grey",
                "agartha_cobble_grey", "agartha_cobble_blue_grey"};
        String[] ores = {"coal_ore", "copper_ore", "iron_ore", "gold_ore", "redstone_ore", "lapis_ore",
                "diamond_ore", "emerald_ore", "nether_quartz_ore", "nether_gold_ore", "ancient_debris", "vael_ore"};
        for (String ore : ores) {
            var vanilla = ore.equals("vael_ore") ? Blocks.DIAMOND_ORE
                    : BuiltInRegistries.BLOCK.get(ResourceLocation.withDefaultNamespace(ore));
            if (vanilla == null || !original.containsKey(vanilla.defaultBlockState())) continue;
            // Complementary's generic bright-ore material turns coal pixels white in darkness.
            // Coal must retain the shader pack's own dark vanilla-coal material mapping.
            int material = complementary && !ore.equals("coal_ore")
                    ? 10024 : original.getInt(vanilla.defaultBlockState());
            if (material < 0) continue;
            for (String host : hosts) {
                var id = ResourceLocation.fromNamespaceAndPath("agartha", host + "_" + ore);
                if (!BuiltInRegistries.BLOCK.containsKey(id)) continue;
                for (BlockState state : BuiltInRegistries.BLOCK.get(id).getStateDefinition().getPossibleStates()) {
                    if (!original.containsKey(state)) result.put(state, material);
                }
            }
        }
        return result;
    }
}
