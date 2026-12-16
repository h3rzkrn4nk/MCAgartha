package dev.agartha.vril;

import dev.agartha.Agartha;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;

/** Datapack registries for Vril magic: glyphs and rituals, synced to the client for their in-game guides. */
public final class VrilRegistries {
    public static final ResourceKey<Registry<Glyph>> GLYPH =
            ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "glyph"));
    public static final ResourceKey<Registry<Ritual>> RITUAL =
            ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "ritual"));

    private VrilRegistries() {
    }

    public static void register(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(GLYPH, Glyph.CODEC, Glyph.CODEC);
        event.dataPackRegistry(RITUAL, Ritual.CODEC, Ritual.CODEC);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, path);
    }
}
