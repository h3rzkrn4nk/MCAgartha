package dev.agartha.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.agartha.registry.AgarthaFlora;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/**
 * Agartha's chest items, drawn as their block entity with their family's sprite (26.1: the
 * minecraft:chest special item model). 1.21.1's item renderer only knows vanilla chests.
 * Their models/item files take minecraft:item/chest as parent, a builtin/entity model.
 */
public final class AgarthaChestItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static AgarthaChestItemRenderer instance;
    private final Map<Block, ChestBlockEntity> chests = new HashMap<>();

    private AgarthaChestItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    public static void register(RegisterClientExtensionsEvent event) {
        IClientItemExtensions extensions = new IClientItemExtensions() {
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (instance == null) instance = new AgarthaChestItemRenderer();
                return instance;
            }
        };
        BuiltInRegistries.BLOCK.stream()
                .filter(block -> block instanceof AgarthaFlora.SingleChest)
                .map(Block::asItem)
                .filter(item -> item instanceof BlockItem)
                .forEach(item -> event.registerItem(extensions, item));
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers,
                             int light, int overlay) {
        if (!(stack.getItem() instanceof BlockItem blockItem)) return;
        ChestBlockEntity chest = chests.computeIfAbsent(blockItem.getBlock(),
                block -> new ChestBlockEntity(BlockPos.ZERO, block.defaultBlockState()));
        Minecraft.getInstance().getBlockEntityRenderDispatcher().renderItem(chest, pose, buffers, light, overlay);
    }
}
