package dev.agartha.client.entity;

import com.google.common.reflect.TypeToken;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.agartha.Agartha;
import dev.agartha.entity.CorruptedCreatures;
import dev.agartha.entity.CorruptedCreatures.Marking;
import java.util.List;
import net.minecraft.client.model.monster.illager.IllagerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.IllagerRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.IllagerRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.illager.AbstractIllager;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Adds the fissures over the illager's own clothing, preserving equipment and spell poses. */
final class CorruptedIllagerLayer<S extends IllagerRenderState> extends RenderLayer<S, IllagerModel<S>> {
    private static final ContextKey<Marking> CORRUPTED = new ContextKey<>(Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "corrupted"));
    private final Identifier primary, alternate;

    static void register(IEventBus modBus) {
        modBus.addListener(RegisterRenderStateModifiersEvent.class, event ->
                event.registerEntityModifier(new TypeToken<IllagerRenderer<AbstractIllager, IllagerRenderState>>() {},
                        (entity, state) -> state.setRenderData(CORRUPTED, CorruptedCreatures.marking(entity))));
        modBus.addListener(EntityRenderersEvent.AddLayers.class, event -> {
            for (var type : List.of(EntityType.PILLAGER, EntityType.VINDICATOR, EntityType.EVOKER))
                if (event.getRenderer(type) instanceof IllagerRenderer<?, ?> renderer)
                    add(renderer, EntityType.getKey(type).getPath());
        });
        NeoForge.EVENT_BUS.addListener(EntityTickEvent.Post.class, event -> {
            if (event.getEntity() instanceof AbstractIllager mob && mob.level().isClientSide()) CorruptedCreatures.motes(mob);
        });
    }

    private static <S extends IllagerRenderState> void add(IllagerRenderer<?, S> renderer, String role) {
        renderer.addLayer(new CorruptedIllagerLayer<>(renderer, role));
    }

    private CorruptedIllagerLayer(IllagerRenderer<?, S> renderer, String role) {
        super(renderer);
        String base = "textures/entity/creature/" + role + "_corrupted";
        primary = Identifier.fromNamespaceAndPath(Agartha.MOD_ID, base + ".png");
        alternate = Identifier.fromNamespaceAndPath(Agartha.MOD_ID, base + "_alt.png");
    }

    @Override
    public void submit(PoseStack stack, SubmitNodeCollector collector, int light, S state, float yaw, float pitch) {
        Marking mark = state.getRenderDataOrDefault(CORRUPTED, Marking.NONE);
        if (state.isInvisible || mark == Marking.NONE) return;
        Identifier mask = mark == Marking.ALTERNATE ? alternate : primary;
        collector.order(1).submitModel(getParentModel(), state, stack, RenderTypes.entityTranslucentEmissive(mask),
                0xF000F0, LivingEntityRenderer.getOverlayCoords(state, 0F), -1, null, state.outlineColor, null);
    }
}
