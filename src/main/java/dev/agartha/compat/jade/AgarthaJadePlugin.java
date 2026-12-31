package dev.agartha.compat.jade;

import dev.agartha.Agartha;
import dev.agartha.entity.wildlife.LandWildlife;
import dev.agartha.vril.VrilCrystalBlock;
import dev.agartha.vril.WayshrineBlock;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/**
 * Jade tooltips for shrines, Vril crystals and wildlife. Only Jade loads this class, so nothing else may refer to it.
 * The lines themselves are in {@link JadeLines}, which a server never loads. Jade shows how ripe a Blastpod is by itself.
 */
@WailaPlugin
public final class AgarthaJadePlugin implements IWailaPlugin {
    static final ResourceLocation SHRINE = id("shrine"), CRYSTAL = id("crystal"), HARVEST = id("harvest");
    static final String REGROW = "agartha_regrow";

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, path);
    }

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerEntityDataProvider(HarvestData.INSTANCE, LandWildlife.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(JadeLines.Shrine.INSTANCE, WayshrineBlock.class);
        registration.registerBlockComponent(JadeLines.Crystal.INSTANCE, VrilCrystalBlock.class);
        registration.registerEntityComponent(JadeLines.Harvest.INSTANCE, LandWildlife.class);
    }

    /** The client doesn't know how long a harvest takes to grow back. */
    enum HarvestData implements IServerDataProvider<EntityAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, EntityAccessor accessor) {
            if (accessor.getEntity() instanceof LandWildlife animal) data.putInt(REGROW, animal.regrowTicks());
        }

        @Override
        public ResourceLocation getUid() {
            return HARVEST;
        }
    }
}
