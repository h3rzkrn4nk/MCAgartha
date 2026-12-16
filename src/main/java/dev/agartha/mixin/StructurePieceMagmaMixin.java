package dev.agartha.mixin;

import dev.agartha.world.structure.MagmaPyramid;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** A Magma Monument places the desert pyramid's blocks in volcanic stone and fills its chests from its own table. */
@Mixin(StructurePiece.class)
public abstract class StructurePieceMagmaMixin {
    private boolean agartha$magma() {
        return (Object) this instanceof MagmaPyramid pyramid && pyramid.agartha$isMagma();
    }

    @ModifyVariable(method = "placeBlock", at = @At("HEAD"), argsOnly = true)
    private BlockState agartha$magmaBlock(BlockState state) {
        return agartha$magma() ? MagmaPyramid.remap(state) : state;
    }

    @ModifyVariable(method = "fillColumnDown", at = @At("HEAD"), argsOnly = true)
    private BlockState agartha$magmaColumn(BlockState state) {
        return agartha$magma() ? MagmaPyramid.remap(state) : state;
    }

    @ModifyVariable(method = "createChest(Lnet/minecraft/world/level/WorldGenLevel;Lnet/minecraft/world/level/levelgen/structure/BoundingBox;Lnet/minecraft/util/RandomSource;IIILnet/minecraft/resources/ResourceKey;)Z",
            at = @At("HEAD"), argsOnly = true)
    private ResourceKey<LootTable> agartha$magmaLoot(ResourceKey<LootTable> table) {
        return agartha$magma() ? MagmaPyramid.LOOT : table;
    }
}
