package dev.agartha.client;

import dev.agartha.registry.AgarthaFlora;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.ChestRenderer;
import net.minecraft.client.renderer.blockentity.state.ChestRenderState;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/** Use the verified NeoForge custom-sprite hook; vanilla chests retain their renderer. */
public final class AgarthaChestRenderer extends ChestRenderer<ChestBlockEntity> {
    public AgarthaChestRenderer(BlockEntityRendererProvider.Context context) { super(context); }
    @Override protected SpriteId getCustomSprite(ChestBlockEntity entity,ChestRenderState state) {
        return entity.getBlockState().getBlock() instanceof AgarthaFlora.SingleChest chest
                ? Sheets.CHEST_MAPPER.apply(Identifier.fromNamespaceAndPath("agartha",chest.family)) : null;
    }
}
