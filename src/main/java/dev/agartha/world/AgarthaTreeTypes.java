package dev.agartha.world;

import dev.agartha.Agartha;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.levelgen.feature.trunkplacers.TrunkPlacerType;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecoratorType;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class AgarthaTreeTypes {
    public static final DeferredRegister<TrunkPlacerType<?>> TRUNKS = DeferredRegister.create(BuiltInRegistries.TRUNK_PLACER_TYPE, Agartha.MOD_ID);
    public static final DeferredRegister<TreeDecoratorType<?>> DECORATORS = DeferredRegister.create(BuiltInRegistries.TREE_DECORATOR_TYPE, Agartha.MOD_ID);
    public static final java.util.function.Supplier<TrunkPlacerType<LeaningTrunkPlacer>> LEANING = TRUNKS.register("leaning_trunk", () -> new TrunkPlacerType<>(LeaningTrunkPlacer.CODEC));
    public static final java.util.function.Supplier<TreeDecoratorType<CurtainDecorator>> CURTAIN = DECORATORS.register("curtain", () -> new TreeDecoratorType<>(CurtainDecorator.CODEC));
    private AgarthaTreeTypes() {}
}
