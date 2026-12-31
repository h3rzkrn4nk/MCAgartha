package dev.agartha.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.agartha.Agartha;
import dev.agartha.entity.CorruptedCreatures;
import dev.agartha.entity.CorruptedCreatures.Marking;
import java.util.List;
import net.minecraft.client.model.IllagerModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.IllagerRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Adds the fissures over the illager's own clothing, preserving equipment and spell poses. */
final class CorruptedIllagerLayer<T extends AbstractIllager> extends RenderLayer<T, IllagerModel<T>> {
    private final ResourceLocation primary, alternate;

    static void register(IEventBus modBus) {
        modBus.addListener(EntityRenderersEvent.AddLayers.class, event -> {
            for (var type : List.of(EntityType.PILLAGER, EntityType.VINDICATOR, EntityType.EVOKER))
                if (event.getRenderer(type) instanceof IllagerRenderer<?> renderer)
                    add(renderer, EntityType.getKey(type).getPath());
        });
        NeoForge.EVENT_BUS.addListener(EntityTickEvent.Post.class, event -> {
            if (event.getEntity() instanceof AbstractIllager mob && mob.level().isClientSide()) CorruptedCreatures.motes(mob);
        });
    }

    private static <T extends AbstractIllager> void add(IllagerRenderer<T> renderer, String role) {
        renderer.addLayer(new CorruptedIllagerLayer<>(renderer, role));
    }

    private CorruptedIllagerLayer(IllagerRenderer<T> renderer, String role) {
        super(renderer);
        String base = "textures/entity/creature/" + role + "_corrupted";
        primary = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, base + ".png");
        alternate = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, base + "_alt.png");
    }

    @Override
    public void render(PoseStack stack, MultiBufferSource buffers, int light, T mob, float limbSwing, float limbSwingAmount,
            float partialTick, float age, float yaw, float pitch) {
        Marking mark = CorruptedCreatures.marking(mob);
        if (mob.isInvisible() || mark == Marking.NONE) return;
        ResourceLocation mask = mark == Marking.ALTERNATE ? alternate : primary;
        getParentModel().renderToBuffer(stack, buffers.getBuffer(RenderType.entityTranslucentEmissive(mask)),
                LightTexture.FULL_BRIGHT, LivingEntityRenderer.getOverlayCoords(mob, 0F));
    }
}
