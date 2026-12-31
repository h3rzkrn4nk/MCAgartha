package dev.agartha.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import dev.agartha.Agartha;
import dev.agartha.config.AgarthaConfig;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;
import org.jetbrains.annotations.Nullable;

/**
 * A small plant with two looks: with depth, and as flat pictures that cross. A model with {@code "loader": "agartha:plant"} names both,
 * and the client setting {@code plants_3d} picks one. Both are loaded, so that a change only builds the chunks in view anew.
 */
record PlantLook(BakedModel deep, BakedModel flat) implements IDynamicBakedModel {
    /** The look in use. It changes between ticks only, together with the chunks. */
    private static volatile boolean depth = true;

    static void register(ModelEvent.RegisterGeometryLoaders event) {
        event.register(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "plant"), (IGeometryLoader<Unbaked>) Unbaked::read);
        event.register(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "free_parts"), FreeParts.LOADER);
    }

    /** Takes in the setting, however it was changed: in the menu or in the file. */
    static void tick(ClientTickEvent.Post event) {
        if (!AgarthaConfig.SPEC.isLoaded() || depth == AgarthaConfig.PLANTS_3D.get()) return;
        depth = !depth;
        if (Minecraft.getInstance().level != null) Minecraft.getInstance().levelRenderer.allChanged();
    }

    private BakedModel look() {
        return depth ? deep : flat;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType layer) {
        return look().getQuads(state, side, random, data, layer);
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        return look().getRenderTypes(state, random, data);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        return look().getModelData(level, pos, state, data);
    }

    @Override
    public boolean useAmbientOcclusion() {
        return look().useAmbientOcclusion();
    }

    @Override
    public boolean isGui3d() {
        return look().isGui3d();
    }

    @Override
    public boolean usesBlockLight() {
        return look().usesBlockLight();
    }

    @Override
    public boolean isCustomRenderer() {
        return false;
    }

    @Override
    @SuppressWarnings("deprecation")
    public TextureAtlasSprite getParticleIcon() {
        return look().getParticleIcon();
    }

    @Override
    public TextureAtlasSprite getParticleIcon(ModelData data) {
        return look().getParticleIcon(data);
    }

    @Override
    @SuppressWarnings("deprecation")
    public ItemTransforms getTransforms() {
        return look().getTransforms();
    }

    @Override
    public ItemOverrides getOverrides() {
        return ItemOverrides.EMPTY;
    }

    /** {@code {"loader": "agartha:plant", "3d": "<model>", "2d": "<model>"}}. */
    record Unbaked(BlockModel deep, BlockModel flat) implements IUnbakedGeometry<Unbaked> {
        static Unbaked read(JsonObject json, JsonDeserializationContext context) {
            return new Unbaked(model(json, "3d", context), model(json, "2d", context));
        }

        private static BlockModel model(JsonObject json, String look, JsonDeserializationContext context) {
            var child = new JsonObject();
            child.addProperty("parent", GsonHelper.getAsString(json, look));
            return context.deserialize(child, BlockModel.class);
        }

        @Override
        public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state,
                ItemOverrides overrides) {
            return new PlantLook(deep.bake(baker, deep, sprites, state, true), flat.bake(baker, flat, sprites, state, true));
        }

        @Override
        public void resolveParents(Function<ResourceLocation, UnbakedModel> models, IGeometryBakingContext context) {
            deep.resolveParents(models);
            flat.resolveParents(models);
        }
    }
}
