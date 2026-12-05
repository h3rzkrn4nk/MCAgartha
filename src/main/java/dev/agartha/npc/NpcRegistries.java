package dev.agartha.npc;

import dev.agartha.Agartha;
import java.util.Optional;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;

/** Datapack registries for NPCs: profiles and dialogue trees, both server only. */
public final class NpcRegistries {
    public static final ResourceKey<Registry<NpcProfile>> PROFILE =
            ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "npc"));
    public static final ResourceKey<Registry<Dialogue>> DIALOGUE =
            ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "dialogue"));

    private NpcRegistries() {
    }

    public static void register(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(PROFILE, NpcProfile.CODEC);
        event.dataPackRegistry(DIALOGUE, Dialogue.CODEC);
    }

    public static Optional<NpcProfile> profile(ServerLevel level, ResourceLocation id) {
        return level.registryAccess().registry(PROFILE).flatMap(r -> r.getOptional(id));
    }

    public static Optional<Dialogue> dialogue(ServerLevel level, ResourceLocation id) {
        return level.registryAccess().registry(DIALOGUE).flatMap(r -> r.getOptional(id));
    }
}
