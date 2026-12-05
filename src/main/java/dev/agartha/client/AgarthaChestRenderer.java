package dev.agartha.client;

import dev.agartha.registry.AgarthaFlora;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.ChestRenderer;
import net.minecraft.client.resources.model.Material;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;

/** Agartha's single chests take their family's sprite from the chest atlas; vanilla chests keep theirs. */
public final class AgarthaChestRenderer extends ChestRenderer<ChestBlockEntity> {
    public AgarthaChestRenderer(BlockEntityRendererProvider.Context context) { super(context); }

    @Override
    protected Material getMaterial(ChestBlockEntity entity, ChestType type) {
        if (entity.getBlockState().getBlock() instanceof AgarthaFlora.SingleChest chest) {
            return new Material(Sheets.CHEST_SHEET, ResourceLocation.fromNamespaceAndPath("agartha", "entity/chest/" + chest.family));
        }
        return super.getMaterial(entity, type);
    }
}
