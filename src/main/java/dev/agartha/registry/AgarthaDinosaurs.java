package dev.agartha.registry;

import dev.agartha.Agartha;
import dev.agartha.entity.dinosaur.Dinosaur;
import dev.agartha.entity.dinosaur.DinosaurKind;
import dev.agartha.entity.dinosaur.DinosaurSpawning;
import dev.agartha.entity.dinosaur.MarineReptile;
import dev.agartha.entity.dinosaur.ShoreDinosaur;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The dinosaurs: an entity type and a spawn egg for each {@link DinosaurKind}, and the voices of each. */
public final class AgarthaDinosaurs {
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, Agartha.MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, Agartha.MOD_ID);

    public static final Map<DinosaurKind, DeferredHolder<EntityType<?>, EntityType<Dinosaur>>> TYPES;
    public static final Map<DinosaurKind, DeferredItem<SpawnEggItem>> SPAWN_EGGS;
    public static final DeferredHolder<SoundEvent, SoundEvent> STEP =
            SOUNDS.register("entity.dinosaur.step", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> EAT =
            SOUNDS.register("entity.dinosaur.eat", SoundEvent::createVariableRangeEvent);
    /** By "kind.sound", for instance "triceratops.call". */
    private static final Map<String, DeferredHolder<SoundEvent, SoundEvent>> VOICES = new HashMap<>();

    static {
        var types = new EnumMap<DinosaurKind, DeferredHolder<EntityType<?>, EntityType<Dinosaur>>>(DinosaurKind.class);
        var eggs = new EnumMap<DinosaurKind, DeferredItem<SpawnEggItem>>(DinosaurKind.class);
        for (DinosaurKind kind : DinosaurKind.values()) {
            var type = ENTITIES.<EntityType<Dinosaur>>register(kind.id(), id -> {
                EntityType.EntityFactory<Dinosaur> factory = switch (kind.realm) {
                    case LAND -> Dinosaur::new;
                    case SHORE -> (made, level) -> new ShoreDinosaur(cast(made), level);
                    case WATER -> (made, level) -> new MarineReptile(cast(made), level);
                };
                return EntityType.Builder.of(factory,
                                kind.realm == DinosaurKind.Realm.WATER ? MobCategory.WATER_CREATURE : MobCategory.CREATURE)
                        .sized(kind.body.width(), kind.body.height()).eyeHeight(kind.body.height() * 0.85F)
                        .clientTrackingRange(kind.size >= 4 ? 12 : 8)
                        .build(ResourceKey.create(Registries.ENTITY_TYPE, id));
            });
            types.put(kind, type);
            eggs.put(kind, AgarthaItems.ITEMS.registerItem(kind.id() + "_spawn_egg",
                    properties -> new SpawnEggItem(properties.spawnEgg(type.get()))));
        }
        TYPES = Collections.unmodifiableMap(types);
        SPAWN_EGGS = Collections.unmodifiableMap(eggs);
        for (DinosaurKind kind : DinosaurKind.values()) {
            for (String sound : new String[] {"ambient", "hurt", "death", "call"}) {
                String name = kind.id() + "." + sound;
                VOICES.put(name, SOUNDS.register("entity." + name, SoundEvent::createVariableRangeEvent));
            }
        }
    }

    private AgarthaDinosaurs() {
    }

    @SuppressWarnings("unchecked")
    private static <T extends Dinosaur> EntityType<T> cast(EntityType<?> type) {
        return (EntityType<T>) type;
    }

    public static EntityType<Dinosaur> type(DinosaurKind kind) {
        return TYPES.get(kind).get();
    }

    public static SoundEvent sound(DinosaurKind kind, String sound) {
        return VOICES.get(kind.id() + "." + sound).get();
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        SOUNDS.register(modBus);
        modBus.addListener(AgarthaDinosaurs::attributes);
        modBus.addListener(AgarthaDinosaurs::spawnPlacements);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        TYPES.forEach((kind, type) -> event.put(type.get(), Dinosaur.createAttributes(kind).build()));
    }

    private static void spawnPlacements(RegisterSpawnPlacementsEvent event) {
        TYPES.forEach((kind, type) -> {
            boolean water = kind.realm == DinosaurKind.Realm.WATER;
            event.register(type.get(), water ? SpawnPlacementTypes.IN_WATER : SpawnPlacementTypes.ON_GROUND,
                    water ? Heightmap.Types.OCEAN_FLOOR : Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    DinosaurSpawning::check, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        });
    }
}
