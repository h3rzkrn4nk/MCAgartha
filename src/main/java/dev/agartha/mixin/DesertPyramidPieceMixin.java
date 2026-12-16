package dev.agartha.mixin;

import dev.agartha.world.structure.MagmaPyramid;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.structures.DesertPyramidPiece;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Marks a desert pyramid piece as a Magma Monument, and keeps the mark through saving. */
@Mixin(DesertPyramidPiece.class)
public abstract class DesertPyramidPieceMixin implements MagmaPyramid {
    @Unique private boolean agartha$magma;

    @Override public boolean agartha$isMagma() { return agartha$magma; }

    @Override public void agartha$setMagma(boolean magma) { agartha$magma = magma; }

    @Inject(method = "<init>(Lnet/minecraft/nbt/CompoundTag;)V", at = @At("TAIL"))
    private void agartha$loadMagma(CompoundTag tag, CallbackInfo ci) {
        agartha$magma = tag.getBooleanOr("agartha_magma", false);
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void agartha$saveMagma(StructurePieceSerializationContext context, CompoundTag tag, CallbackInfo ci) {
        if (agartha$magma) tag.putBoolean("agartha_magma", true);
    }
}
