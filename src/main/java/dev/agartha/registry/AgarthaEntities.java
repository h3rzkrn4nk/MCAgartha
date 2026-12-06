package dev.agartha.registry;

import dev.agartha.Agartha;
import dev.agartha.entity.Hollowed;
import dev.agartha.entity.SpiritDeer;
import dev.agartha.entity.SpiritSkiff;
import dev.agartha.entity.VrilSteed;
import dev.agartha.item.SpiritSkiffItem;
import dev.agartha.npc.VaelNpc;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Phase 5 content: the creatures (spirit deer, the Hollowed), the mounts (Vril Steed, Spirit
 * Skiff), Vael NPCs, their sounds and items. Items go in {@link AgarthaItems#ITEMS}, so they show in the
 * Agartha tab.
 */
public final class AgarthaEntities {
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, Agartha.MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, Agartha.MOD_ID);

    // ---- Entities ----

    public static final DeferredHolder<EntityType<?>, EntityType<SpiritDeer>> SPIRIT_DEER = ENTITIES.register(
            "spirit_deer",
            id -> EntityType.Builder.<SpiritDeer>of(SpiritDeer::new, MobCategory.CREATURE)
                    .sized(0.9F, 1.4F).eyeHeight(1.25F).clientTrackingRange(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    public static final DeferredHolder<EntityType<?>, EntityType<Hollowed>> HOLLOWED = ENTITIES.register(
            "hollowed",
            id -> EntityType.Builder.<Hollowed>of(Hollowed::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).eyeHeight(1.74F).clientTrackingRange(8)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    /** Never saved: the player saves the vehicle they ride, and a steed must not outlive its spell. */
    public static final DeferredHolder<EntityType<?>, EntityType<VrilSteed>> VRIL_STEED = ENTITIES.register(
            "vril_steed",
            id -> EntityType.Builder.<VrilSteed>of(VrilSteed::new, MobCategory.MISC)
                    .sized(1.2F, 1.6F).eyeHeight(1.45F).clientTrackingRange(10).noSummon()
                    .noLootTable()
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    public static final DeferredHolder<EntityType<?>, EntityType<SpiritSkiff>> SPIRIT_SKIFF = ENTITIES.register(
            "spirit_skiff",
            id -> EntityType.Builder.<SpiritSkiff>of(SpiritSkiff::new, MobCategory.MISC)
                    .sized(1.375F, 0.5625F).eyeHeight(0.5625F).clientTrackingRange(10).noLootTable()
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    /** Vael NPCs (Elder Ilsa and later guides); who they are comes from their profile. */
    public static final DeferredHolder<EntityType<?>, EntityType<VaelNpc>> VAEL_NPC = ENTITIES.register(
            "vael_npc",
            id -> EntityType.Builder.<VaelNpc>of(VaelNpc::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F).eyeHeight(1.62F).clientTrackingRange(10).noLootTable()
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    // ---- Sounds (sounds.json points them at vanilla sounds for now) ----

    public static final DeferredHolder<SoundEvent, SoundEvent> SPIRIT_DEER_AMBIENT =
            SOUNDS.register("entity.spirit_deer.ambient", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> SPIRIT_DEER_HURT =
            SOUNDS.register("entity.spirit_deer.hurt", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> SPIRIT_DEER_DEATH =
            SOUNDS.register("entity.spirit_deer.death", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> HOLLOWED_AMBIENT =
            SOUNDS.register("entity.hollowed.ambient", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> HOLLOWED_HURT =
            SOUNDS.register("entity.hollowed.hurt", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> HOLLOWED_DEATH =
            SOUNDS.register("entity.hollowed.death", SoundEvent::createVariableRangeEvent);

    // ---- Items ----

    public static final DeferredItem<SpawnEggItem> SPIRIT_DEER_SPAWN_EGG = AgarthaItems.ITEMS.registerItem(
            "spirit_deer_spawn_egg", properties -> new SpawnEggItem(properties.spawnEgg(SPIRIT_DEER.get())));
    public static final DeferredItem<SpawnEggItem> HOLLOWED_SPAWN_EGG = AgarthaItems.ITEMS.registerItem(
            "hollowed_spawn_egg", properties -> new SpawnEggItem(properties.spawnEgg(HOLLOWED.get())));
    /** Soft pale hide from spirit deer. */
    public static final DeferredItem<Item> SPIRIT_HIDE = AgarthaItems.ITEMS.registerSimpleItem("spirit_hide");
    /** Ilsa's reward for chapter 3: calls the owner's Spirit Skiff onto water. Never used up. */
    public static final DeferredItem<SpiritSkiffItem> SPIRIT_SKIFF_ITEM = AgarthaItems.ITEMS.registerItem(
            "spirit_skiff", properties -> new SpiritSkiffItem(properties.stacksTo(1).rarity(Rarity.RARE)));

    /** Teaches one glyph when read (Wayshrine site caches, Elder Ilsa). */
    public static final DeferredItem<dev.agartha.item.GlyphScrollItem> GLYPH_SCROLL = AgarthaItems.ITEMS.registerItem(
            "glyph_scroll", properties -> new dev.agartha.item.GlyphScrollItem(properties.rarity(Rarity.UNCOMMON)));

    private AgarthaEntities() {
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        SOUNDS.register(modBus);
        modBus.addListener(AgarthaEntities::attributes);
        modBus.addListener(AgarthaEntities::spawnPlacements);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(SPIRIT_DEER.get(), SpiritDeer.createAttributes().build());
        event.put(HOLLOWED.get(), Hollowed.createAttributes().build());
        event.put(VRIL_STEED.get(), VrilSteed.createAttributes().build());
        event.put(VAEL_NPC.get(), VaelNpc.createAttributes().build());
    }

    private static void spawnPlacements(RegisterSpawnPlacementsEvent event) {
        event.register(SPIRIT_DEER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                SpiritDeer::checkSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(HOLLOWED.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }
}
