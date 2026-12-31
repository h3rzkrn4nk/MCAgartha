package dev.agartha.registry;

import dev.agartha.Agartha;
import dev.agartha.entity.dinosaur.DinosaurSpawning;
import dev.agartha.entity.wildlife.LandWildlife;
import dev.agartha.entity.wildlife.SeaWildlife;
import dev.agartha.entity.wildlife.SmallWildlife;
import dev.agartha.entity.wildlife.WildlifeKind;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The gentler wildlife: an entity type, a spawn egg and sounds for each {@link WildlifeKind}, and what they give. */
public final class AgarthaWildlife {
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, Agartha.MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, Agartha.MOD_ID);

    public static final Map<WildlifeKind, DeferredHolder<EntityType<?>, EntityType<? extends Mob>>> TYPES;
    public static final Map<WildlifeKind, DeferredItem<SpawnEggItem>> SPAWN_EGGS;
    private static final Map<String, DeferredHolder<SoundEvent, SoundEvent>> VOICES = new HashMap<>();

    static {
        var types = new EnumMap<WildlifeKind, DeferredHolder<EntityType<?>, EntityType<? extends Mob>>>(WildlifeKind.class);
        var eggs = new EnumMap<WildlifeKind, DeferredItem<SpawnEggItem>>(WildlifeKind.class);
        for (WildlifeKind kind : WildlifeKind.values()) {
            DeferredHolder<EntityType<?>, EntityType<? extends Mob>> type = ENTITIES.register(kind.id(), id -> {
                var key = ResourceKey.create(Registries.ENTITY_TYPE, id);
                if (kind.small()) return EntityType.Builder.<SmallWildlife>of(SmallWildlife::new, kind.category)
                        .sized(kind.width, kind.height).clientTrackingRange(6).build(key);
                return kind.home == WildlifeKind.Home.SEA
                        ? EntityType.Builder.<SeaWildlife>of(SeaWildlife::new, kind.category)
                                .sized(kind.width, kind.height).clientTrackingRange(8).build(key)
                        : EntityType.Builder.<LandWildlife>of(LandWildlife::new, kind.category)
                                .sized(kind.width, kind.height).clientTrackingRange(8).build(key);
            });
            types.put(kind, type);
            eggs.put(kind, AgarthaItems.ITEMS.registerItem(kind.id() + "_spawn_egg",
                    properties -> new SpawnEggItem(properties.spawnEgg(type.get()))));
            for (String sound : new String[] {"ambient", "hurt", "death"}) {
                VOICES.put(kind.id() + "." + sound,
                        SOUNDS.register("entity." + kind.id() + "." + sound, SoundEvent::createVariableRangeEvent));
            }
        }
        TYPES = Collections.unmodifiableMap(types);
        SPAWN_EGGS = Collections.unmodifiableMap(eggs);
    }

    /** Light in a skin: makes glow ink. */
    public static final DeferredItem<Item> GLOW_SAC = AgarthaItems.ITEMS.registerSimpleItem("glow_sac");
    /** A river beast's hide: works as leather. */
    public static final DeferredItem<Item> MOSS_HIDE = AgarthaItems.ITEMS.registerSimpleItem("moss_hide");
    /** A canopy bird's tail feather; compass makers want them. */
    public static final DeferredItem<Item> BRIGHT_FEATHER = AgarthaItems.ITEMS.registerSimpleItem("bright_feather");

    private AgarthaWildlife() {
    }

    public static EntityType<? extends Mob> type(WildlifeKind kind) {
        return TYPES.get(kind).get();
    }

    public static SoundEvent sound(WildlifeKind kind, String sound) {
        return VOICES.get(kind.id() + "." + sound).get();
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        SOUNDS.register(modBus);
        modBus.addListener(AgarthaWildlife::createAttributes);
        modBus.addListener(AgarthaWildlife::spawnPlacements);
    }

    private static void createAttributes(EntityAttributeCreationEvent event) {
        for (WildlifeKind kind : WildlifeKind.values()) event.put(type(kind), attributes(kind).build());
    }

    private static AttributeSupplier.Builder attributes(WildlifeKind kind) {
        // A penguin is slow on land and quick in the water.
        if (kind == WildlifeKind.FROST_PENGUIN) return base(kind).add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1.0);
        return base(kind);
    }

    private static AttributeSupplier.Builder base(WildlifeKind kind) {
        return Animal.createAnimalAttributes()
                .add(Attributes.MAX_HEALTH, kind.health)
                .add(Attributes.ATTACK_DAMAGE, kind.damage)
                .add(Attributes.FLYING_SPEED, 0.45)
                .add(Attributes.MOVEMENT_SPEED, kind.speed)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    private static void spawnPlacements(RegisterSpawnPlacementsEvent event) {
        for (WildlifeKind kind : WildlifeKind.values()) {
            boolean sea = kind.home == WildlifeKind.Home.SEA;
            // On leaves only parrots count as standing on the ground: the small ones look for themselves.
            event.register(type(kind), sea ? SpawnPlacementTypes.IN_WATER : kind.small() ? SpawnPlacementTypes.NO_RESTRICTIONS : SpawnPlacementTypes.ON_GROUND,
                    kind.home == WildlifeKind.Home.CANOPY || kind.small() ? Heightmap.Types.MOTION_BLOCKING
                            : sea ? Heightmap.Types.OCEAN_FLOOR : Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    AgarthaWildlife::maySpawn, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        }
    }

    /** Whether the spot suits the kind; the biome modifiers named {@code wildlife_*} say which biomes. */
    public static boolean maySpawn(EntityType<? extends Mob> type, ServerLevelAccessor level, EntitySpawnReason reason,
            BlockPos pos, RandomSource random) {
        if (reason != EntitySpawnReason.NATURAL && reason != EntitySpawnReason.CHUNK_GENERATION) return true;
        return switch (WildlifeKind.of(type).home) {
            case SEA -> level.getFluidState(pos.below()).is(FluidTags.WATER) && level.getFluidState(pos.above()).is(FluidTags.WATER)
                    && level.getFluidState(pos.above(2)).is(FluidTags.WATER);
            case CANOPY -> level.getBlockState(pos.below()).is(BlockTags.PARROTS_SPAWNABLE_ON) && level.getRawBrightness(pos, 0) > 8;
            case SHORE -> DinosaurSpawning.onSurface(level, pos) && DinosaurSpawning.nearWater(level, pos);
            case LAND -> DinosaurSpawning.onSurface(level, pos);
            case SMALL -> {
                var ground = level.getBlockState(pos.below());
                yield (ground.is(BlockTags.LEAVES) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) <= pos.getY()
                        : ground.isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP) && DinosaurSpawning.onSurface(level, pos))
                        && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getFluidState(pos).isEmpty();
            }
            case CAVE -> pos.getY() < level.getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ()) - 8;
        };
    }
}
