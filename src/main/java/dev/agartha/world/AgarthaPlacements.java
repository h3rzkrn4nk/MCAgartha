package dev.agartha.world;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Agartha's custom placement modifiers. */
public final class AgarthaPlacements {
    public static final DeferredRegister<PlacementModifierType<?>> MODIFIERS =
            DeferredRegister.create(Registries.PLACEMENT_MODIFIER_TYPE, "agartha");

    public static final DeferredHolder<PlacementModifierType<?>, PlacementModifierType<VegetationGround.OpenCanopyFilter>> OPEN_CANOPY =
            MODIFIERS.register("open_canopy", () -> () -> VegetationGround.OpenCanopyFilter.CODEC);
    public static final DeferredHolder<PlacementModifierType<?>, PlacementModifierType<PolarMawLocator.MawChunkFilter>> POLAR_MAW_CHUNK =
            MODIFIERS.register("polar_maw_chunk", () -> () -> PolarMawLocator.MawChunkFilter.CODEC);

    private AgarthaPlacements() {}
}
