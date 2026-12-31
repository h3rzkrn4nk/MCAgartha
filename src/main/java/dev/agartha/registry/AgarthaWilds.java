package dev.agartha.registry;

import dev.agartha.Agartha;
import dev.agartha.entity.CrystalColossus;
import dev.agartha.item.PathfinderCompassItem;
import dev.agartha.world.feature.LandmarkFeature;
import dev.agartha.world.CaveEntranceCarver;
import dev.agartha.world.feature.CaveLakeFeature;
import dev.agartha.world.feature.CrystalCavernFeature;
import dev.agartha.world.weather.VolcanicBombBlock;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.levelgen.carver.WorldCarver;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * What the wilds between the great sites hold: volcanic bombs, crystal caverns and their Colossus,
 * underground lakes, landmarks, and the compasses that lead on to the megabuilds. Their data and
 * looks come from {@code dev/generators/generate_wilds.py}.
 */
public final class AgarthaWilds {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Agartha.MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, Agartha.MOD_ID);
    private static final DeferredRegister<WorldCarver<?>> CARVERS = DeferredRegister.create(Registries.CARVER, Agartha.MOD_ID);
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, Agartha.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> VOLCANO_RUMBLES = sound("event.volcano.rumble");
    public static final DeferredHolder<SoundEvent, SoundEvent> VOLCANO_ERUPTS = sound("event.volcano.erupt");
    public static final DeferredHolder<SoundEvent, SoundEvent> COLOSSUS_AMBIENT = sound("entity.crystal_colossus.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> COLOSSUS_HURT = sound("entity.crystal_colossus.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> COLOSSUS_DEATH = sound("entity.crystal_colossus.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> COLOSSUS_SLAM = sound("entity.crystal_colossus.slam");

    /** Thrown out by an eruption; holds rare ore. */
    public static final DeferredBlock<VolcanicBombBlock> VOLCANIC_BOMB = AgarthaBlocks.BLOCKS.registerBlock("volcanic_bomb",
            VolcanicBombBlock::new, p -> p.strength(4.0F, 1200.0F).sound(SoundType.BASALT).requiresCorrectToolForDrops()
                    .lightLevel(state -> 7).randomTicks());
    public static final DeferredItem<BlockItem> VOLCANIC_BOMB_ITEM = AgarthaItems.ITEMS.registerItem("volcanic_bomb",
            p -> new BlockItem(VOLCANIC_BOMB.get(), p.useBlockDescriptionPrefix()));

    public static final DeferredHolder<EntityType<?>, EntityType<CrystalColossus>> CRYSTAL_COLOSSUS = ENTITIES.register("crystal_colossus",
            id -> EntityType.Builder.<CrystalColossus>of(CrystalColossus::new, MobCategory.MONSTER).sized(1.9F, 3.4F)
                    .clientTrackingRange(10).fireImmune().build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    public static final DeferredItem<SpawnEggItem> CRYSTAL_COLOSSUS_SPAWN_EGG = AgarthaItems.ITEMS.registerItem("crystal_colossus_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(CRYSTAL_COLOSSUS.get())));
    /** What a Colossus leaves behind; every pathfinder's compass is built round one. */
    public static final DeferredItem<Item> COLOSSUS_CORE = AgarthaItems.ITEMS.registerItem("colossus_core",
            p -> new Item(p.rarity(Rarity.RARE).fireResistant()));

    /** The compass to each megabuild, by the megabuild's name. */
    public static final Map<String, DeferredItem<PathfinderCompassItem>> COMPASSES;

    static {
        var compasses = new LinkedHashMap<String, DeferredItem<PathfinderCompassItem>>();
        compass(compasses, "atlantis", "atlantis");
        compass(compasses, "sun_temple", "sun_temple_canopy", "sun_temple_ember");
        compass(compasses, "castle_in_the_sky", "castle_in_the_sky");
        compass(compasses, "heart_of_the_sun", "heart_of_the_sun");
        compass(compasses, "hollowed_warren", "hollowed_warren");
        COMPASSES = Collections.unmodifiableMap(compasses);
        CARVERS.register("cave_entrance", CaveEntranceCarver::new);
        FEATURES.register("crystal_cavern", CrystalCavernFeature::new);
        FEATURES.register("cave_lake", CaveLakeFeature::new);
        FEATURES.register("tropical_lake", dev.agartha.world.feature.TropicalLakeFeature::new);
        for (LandmarkFeature.Kind kind : LandmarkFeature.Kind.values()) {
            FEATURES.register("landmark_" + kind.id(), () -> new LandmarkFeature(kind));
        }
    }

    private AgarthaWilds() {
    }

    private static void compass(Map<String, DeferredItem<PathfinderCompassItem>> all, String goal, String... structures) {
        all.put(goal, AgarthaItems.ITEMS.registerItem(goal + "_compass",
                p -> new PathfinderCompassItem(p.stacksTo(1).rarity(Rarity.RARE).fireResistant(), goal, List.of(structures))));
    }

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, SoundEvent::createVariableRangeEvent);
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        SOUNDS.register(modBus);
        CARVERS.register(modBus);
        FEATURES.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent event) ->
                event.put(CRYSTAL_COLOSSUS.get(), CrystalColossus.createAttributes().build()));
    }
}
