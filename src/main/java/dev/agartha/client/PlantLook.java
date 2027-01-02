package dev.agartha.client;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.agartha.Agartha;
import dev.agartha.config.AgarthaConfig;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterBlockStateModels;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;

/**
 * A small plant with depth, or as flat pictures that cross: the client setting {@code plants_3d} picks. Its blockstate file names
 * both, and two simpler models with depth for plants further off ({@link PlantDetail}), from {@code dev/generators/plant_detail.py}.
 * All are loaded, so that a change only builds the chunks in view anew.
 */
record PlantLook(BlockStateModel deep, BlockStateModel middle, BlockStateModel far, BlockStateModel flat) implements BlockStateModel {
    /** The look in use. It changes between ticks only, together with the chunks. */
    private static volatile boolean depth = true;

    static void register(RegisterBlockStateModels event) {
        event.registerModel(Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "plant"), Unbaked.CODEC);
    }

    /** Takes in the setting, however it was changed: in the menu or in the file. */
    static void tick(ClientTickEvent.Post event) {
        if (!AgarthaConfig.SPEC.isLoaded()) return;
        Minecraft client = Minecraft.getInstance();
        boolean enabled = AgarthaConfig.PLANTS_3D.get();
        if (enabled != depth) {
            depth = enabled;
            if (client.level != null) client.levelRenderer.allChanged();
        }
        PlantDetail.tick(client, enabled);
    }

    static boolean inUse() {
        return depth;
    }

    private BlockStateModel look() {
        return depth ? deep : flat;
    }

    private BlockStateModel look(BlockPos pos) {
        var level = Minecraft.getInstance().level;
        if (!depth || level == null || level.dimension() != Agartha.AGARTHA_LEVEL) return look();
        return switch (PlantDetail.at(pos)) {
            case PlantDetail.NEAR -> deep;
            case PlantDetail.MIDDLE -> middle;
            default -> far;
        };
    }

    @Override
    public void collectParts(RandomSource random, List<BlockStateModelPart> parts) {
        look().collectParts(random, parts);
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
        look(pos).collectParts(level, pos, state, random, parts);
    }

    @Override
    public Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        return look(pos).createGeometryKey(level, pos, state, random);
    }

    @Override
    public Material.Baked particleMaterial() {
        return look().particleMaterial();
    }

    @Override
    public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        return look(pos).particleMaterial(level, pos, state);
    }

    @Override
    public int materialFlags() {
        return look().materialFlags();
    }

    @Override
    public int materialFlags(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        return look(pos).materialFlags(level, pos, state);
    }

    /** {@code {"type": "agartha:plant", "3d": ..., "mid": ..., "far": ..., "2d": ...}}, each look written as any block's variant. */
    record Unbaked(BlockStateModel.Unbaked deep, BlockStateModel.Unbaked middle, BlockStateModel.Unbaked far, BlockStateModel.Unbaked flat) implements CustomUnbakedBlockStateModel {
        static final MapCodec<Unbaked> CODEC = RecordCodecBuilder.mapCodec(fields -> fields.group(
                BlockStateModel.Unbaked.CODEC.fieldOf("3d").forGetter(Unbaked::deep),
                BlockStateModel.Unbaked.CODEC.fieldOf("mid").forGetter(Unbaked::middle),
                BlockStateModel.Unbaked.CODEC.fieldOf("far").forGetter(Unbaked::far),
                BlockStateModel.Unbaked.CODEC.fieldOf("2d").forGetter(Unbaked::flat)).apply(fields, Unbaked::new));

        @Override
        public BlockStateModel bake(ModelBaker baker) {
            return new PlantLook(deep.bake(baker), middle.bake(baker), far.bake(baker), flat.bake(baker));
        }

        @Override
        public void resolveDependencies(Resolver resolver) {
            deep.resolveDependencies(resolver);
            middle.resolveDependencies(resolver);
            far.resolveDependencies(resolver);
            flat.resolveDependencies(resolver);
        }

        @Override
        public MapCodec<Unbaked> codec() {
            return CODEC;
        }
    }
}
