package dev.agartha.npc;

import dev.agartha.Agartha;
import java.util.Optional;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;

/** Datapack registries for NPCs: profiles, dialogue trees, trades and homes, all server only. */
public final class NpcRegistries {
    public static final ResourceKey<Registry<NpcProfile>> PROFILE =
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "npc"));
    public static final ResourceKey<Registry<Dialogue>> DIALOGUE =
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "dialogue"));

    public static final ResourceKey<Registry<NpcTrades>> TRADES =
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "npc_trades"));
    public static final ResourceKey<Registry<NpcResidents>> RESIDENTS =
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "npc_residents"));

    public static final ResourceKey<Registry<dev.agartha.quest.QuestDef>> QUEST =
            ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "quest"));

    private NpcRegistries() {
    }

    public static void register(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(PROFILE, NpcProfile.CODEC);
        event.dataPackRegistry(DIALOGUE, Dialogue.CODEC);
        event.dataPackRegistry(TRADES, NpcTrades.CODEC);
        event.dataPackRegistry(RESIDENTS, NpcResidents.CODEC);
        event.dataPackRegistry(QUEST, dev.agartha.quest.QuestDef.CODEC);
    }

    public static Optional<NpcProfile> profile(ServerLevel level, Identifier id) {
        return level.registryAccess().lookup(PROFILE).flatMap(r -> r.getOptional(id));
    }

    public static Optional<NpcTrades> trades(ServerLevel level, Identifier id) {
        return level.registryAccess().lookup(TRADES).flatMap(r -> r.getOptional(id));
    }

    public static Optional<Dialogue> dialogue(ServerLevel level, Identifier id) {
        return level.registryAccess().lookup(DIALOGUE).flatMap(r -> r.getOptional(id));
    }
}
