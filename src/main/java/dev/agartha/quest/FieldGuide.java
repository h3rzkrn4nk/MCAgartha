package dev.agartha.quest;

import com.mojang.serialization.Codec;
import dev.agartha.Agartha;
import dev.agartha.crossing.AgarthaAttachments;
import dev.agartha.entity.dinosaur.DinosaurKind;
import dev.agartha.entity.wildlife.WildlifeKind;
import dev.agartha.network.JournalPayload;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The journal's Biomes and Creatures tabs. A biome is written down once you have stood in it, a
 * creature once you have seen it close by. The page texts are {@code guide.agartha.biome.<id>} and
 * {@code guide.agartha.creature.<id>}, from {@code dev/generators/generate_wilds.py}.
 */
public final class FieldGuide {
    private static final int INTERVAL = 30;
    private static final double SIGHT = 28;
    /** Said above the hotbar for each new entry; players can turn it off in the client config. */
    public static final String FOUND_MESSAGE = "message.agartha.guide.found";
    /** Every biome of Agartha, in the journal's order, with the item that stands for it. */
    public static final Map<String, String> BIOMES;
    /** Every creature, in the journal's order, with its icon. */
    public static final Map<String, String> CREATURES;
    public static final Codec<List<String>> CODEC = Codec.STRING.listOf();

    static {
        var biomes = new LinkedHashMap<String, String>();
        for (String pair : """
                verdant_canopy=great_tree_leaves lush_forest=minecraft:oak_leaves woodland_edge=minecraft:oak_sapling
                mystic_grove=spirit_bloom mistwood=spiritwood_sapling ominous_woods=dusk_mushroom windward_steppe=minecraft:short_grass
                frost_heath=frostbell ember_basin=ash_flower volcano=volcanic_bomb sunscorch_scrub=minecraft:dead_bush
                crystal_highlands=minecraft:amethyst_cluster alpine_meadows=minecraft:cornflower frostspire_ranges=rimeshard
                tropics=coconut razor_cliffs=minecraft:pointed_dripstone foggy_hills=healing_herbs hot_springs=minecraft:lily_pad
                cloudbreak_highlands=minecraft:feather dreaming_expanse=dreamroot auroral_den=aurora_bloom canyon=minecraft:red_sandstone
                sadistic_swamp=mire_mushroom sadistic_swamp_hills=mire_roots jagged_peaks=minecraft:packed_ice
                inland_jagged_peaks=minecraft:stone plains=minecraft:dandelion forest=minecraft:poppy birch_forest=minecraft:birch_leaves
                savanna=minecraft:acacia_leaves sparse_jungle=minecraft:cocoa_beans taiga=minecraft:spruce_leaves
                old_growth_spruce_taiga=minecraft:podzol snowy_taiga=minecraft:snowball grove=minecraft:powder_snow_bucket
                windswept_hills=minecraft:gravel mangrove_swamp=minecraft:mangrove_propagule
                wooded_badlands=minecraft:terracotta ocean_shelf=minecraft:cod deep_ocean=minecraft:prismarine warm_ocean=minecraft:tropical_fish
                icy_seas=minecraft:ice kelp_forest=minecraft:kelp coral_reef=minecraft:brain_coral dreaming_ocean=dreamcap_cap
                sunlit_shallows=minecraft:sea_pickle reefstrand=minecraft:sand tropics_beach=coconut_half tropics_cliffs=minecraft:sandstone
                volcanic_beach=minecraft:basalt volcanic_cliffs=minecraft:blackstone stony_shore=minecraft:cobblestone cliffs=minecraft:andesite
                snowy_beach=minecraft:snow_block snowy_cliffs=minecraft:blue_ice azure_caverns=azurecap_cap understory=glow_fungi
                dreaming_deep=pearlcap_cap""".split("\\s+")) {
            String[] parts = pair.split("=");
            biomes.put(parts[0], parts[1].contains(":") ? parts[1] : "agartha:" + parts[1]);
        }
        BIOMES = Collections.unmodifiableMap(biomes);
        var creatures = new LinkedHashMap<String, String>();
        for (WildlifeKind kind : WildlifeKind.values()) creatures.put(kind.id(), "agartha:" + kind.id() + "_spawn_egg");
        creatures.put("spirit_deer", "agartha:spirit_deer_spawn_egg");
        creatures.put("sky_whale", "agartha:aether_silk");
        for (DinosaurKind kind : DinosaurKind.values()) creatures.put(kind.id(), "agartha:" + kind.id() + "_spawn_egg");
        for (String hollowed : new String[] {"hollowed", "hollowed_archer", "hollowed_caster", "hollowed_creeper", "hollowed_drowned"}) {
            creatures.put(hollowed, "agartha:hollowbone_shard");
        }
        creatures.put("drowned_warden", "minecraft:trident");
        creatures.put("crystal_colossus", "agartha:colossus_core");
        CREATURES = Collections.unmodifiableMap(creatures);
    }

    private FieldGuide() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(FieldGuide::onPlayerTick);
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()
                || (player.tickCount + player.getId()) % INTERVAL != 0) return;
        List<String> known = player.getData(AgarthaAttachments.FIELD_GUIDE.get());
        List<String> found = new ArrayList<>();
        if (player.level().dimension().equals(Agartha.AGARTHA_LEVEL)) {
            player.level().getBiome(player.blockPosition()).unwrapKey().map(key -> key.location())
                    .filter(id -> id.getNamespace().equals(Agartha.MOD_ID) && BIOMES.containsKey(id.getPath()))
                    .map(id -> "biome." + id.getPath()).filter(entry -> !known.contains(entry)).ifPresent(found::add);
        }
        for (LivingEntity near : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(SIGHT))) {
            ResourceLocation id = EntityType.getKey(near.getType());
            String entry = "creature." + id.getPath();
            if (id.getNamespace().equals(Agartha.MOD_ID) && CREATURES.containsKey(id.getPath()) && !known.contains(entry)
                    && !found.contains(entry) && player.hasLineOfSight(near)) found.add(entry);
        }
        if (found.isEmpty()) return;
        List<String> all = new ArrayList<>(known);
        all.addAll(found);
        player.setData(AgarthaAttachments.FIELD_GUIDE.get(), List.copyOf(all));
        player.displayClientMessage(Component.translatable(FOUND_MESSAGE, title(found.getLast())), true);
    }

    private static Component title(String entry) {
        return entry.startsWith("biome.") ? Component.translatable("biome.agartha." + entry.substring(6))
                : Component.translatable("entity.agartha." + entry.substring(9));
    }

    /** The two tabs' entries for {@code player}. */
    static void entries(ServerPlayer player, List<JournalPayload.Entry> entries) {
        List<String> known = player.getData(AgarthaAttachments.FIELD_GUIDE.get());
        add(entries, known, "biome.", BIOMES, JournalPayload.Entry.BIOME);
        add(entries, known, "creature.", CREATURES, JournalPayload.Entry.CREATURE);
    }

    private static void add(List<JournalPayload.Entry> entries, List<String> known, String prefix, Map<String, String> all, int state) {
        long count = all.keySet().stream().filter(id -> known.contains(prefix + id)).count();
        all.forEach((id, icon) -> {
            if (!known.contains(prefix + id)) return;
            entries.add(new JournalPayload.Entry(title(prefix + id), Component.translatable("guide.agartha." + prefix + id),
                    Component.empty(), Component.translatable("screen.agartha.journal.progress.guide", count, all.size()),
                    ResourceLocation.parse(icon), state));
        });
    }
}
