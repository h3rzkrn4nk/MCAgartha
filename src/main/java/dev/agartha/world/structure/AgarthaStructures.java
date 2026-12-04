package dev.agartha.world.structure;

import dev.agartha.Agartha;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Agartha's structure types. */
public final class AgarthaStructures {
    private static final DeferredRegister<StructureType<?>> TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, Agartha.MOD_ID);
    public static final DeferredHolder<StructureType<?>, StructureType<VaelSiteStructure>> VAEL_SITE =
            TYPES.register("vael_site", () -> () -> VaelSiteStructure.CODEC);

    private AgarthaStructures() {
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
    }
}
