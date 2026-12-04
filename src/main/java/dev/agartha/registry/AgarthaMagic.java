package dev.agartha.registry;

import dev.agartha.vril.VrilBalance;

import dev.agartha.Agartha;
import dev.agartha.effect.VrilEffects;
import dev.agartha.entity.SpellBolt;
import dev.agartha.entity.VrilLight;
import dev.agartha.item.HollowboneShardItem;
import dev.agartha.item.VrilFocusItem;
import dev.agartha.vril.OfferingBowlBlock;
import dev.agartha.vril.OfferingBowlBlockEntity;
import dev.agartha.vril.WayshrineBlock;
import java.util.stream.Collectors;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Vril magic content (roadmap phase 4, magic prototype): Wayshrine and Offering Bowl, the
 * Spiritwood Staff focus and Hollowbone, spell entities, effects, sounds, particles and the
 * kindled-Wayshrine point of interest. Blocks and items go through the shared registers so the
 * creative tab lists them.
 */
public final class AgarthaMagic {
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Agartha.MOD_ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, Agartha.MOD_ID);
    private static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(Registries.MOB_EFFECT, Agartha.MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, Agartha.MOD_ID);
    private static final DeferredRegister<PoiType> POI_TYPES =
            DeferredRegister.create(Registries.POINT_OF_INTEREST_TYPE, Agartha.MOD_ID);
    private static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(BuiltInRegistries.PARTICLE_TYPE, Agartha.MOD_ID);
    private static final DeferredRegister<net.minecraft.world.inventory.MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, Agartha.MOD_ID);

    /** Items that act as a Vril focus (cast spells, begin rituals). */
    public static final TagKey<Item> VRIL_FOCUS =
            TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "vril_focus"));

    // ---- Blocks ----

    public static final DeferredBlock<WayshrineBlock> WAYSHRINE = AgarthaBlocks.BLOCKS.registerBlock(
            "wayshrine",
            WayshrineBlock::new,
            properties -> properties.strength(3.0F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()
                    .lightLevel(state -> state.getValue(WayshrineBlock.LIT) ? 14 : 0));
    /** A Wayshrine with no Kindlings left, once it has gone dormant. */
    public static final DeferredBlock<dev.agartha.vril.ExhaustedWayshrineBlock> EXHAUSTED_WAYSHRINE =
            AgarthaBlocks.BLOCKS.registerBlock("exhausted_wayshrine", dev.agartha.vril.ExhaustedWayshrineBlock::new,
                    properties -> properties.strength(3.0F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<OfferingBowlBlock> OFFERING_BOWL = AgarthaBlocks.BLOCKS.registerBlock(
            "offering_bowl",
            OfferingBowlBlock::new,
            properties -> properties.strength(1.0F).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> WAYSHRINE_ITEM =
            AgarthaBlocks.ITEMS.registerSimpleBlockItem("wayshrine", WAYSHRINE);
    public static final DeferredItem<BlockItem> EXHAUSTED_WAYSHRINE_ITEM =
            AgarthaBlocks.ITEMS.registerSimpleBlockItem("exhausted_wayshrine", EXHAUSTED_WAYSHRINE);
    public static final DeferredItem<BlockItem> OFFERING_BOWL_ITEM =
            AgarthaBlocks.ITEMS.registerSimpleBlockItem("offering_bowl", OFFERING_BOWL);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<OfferingBowlBlockEntity>> OFFERING_BOWL_ENTITY =
            BLOCK_ENTITIES.register("offering_bowl",
                    () -> new BlockEntityType<>(OfferingBowlBlockEntity::new, OFFERING_BOWL.get()));

    // ---- Items ----

    /** Items that repair a Spiritwood Staff in an anvil: Vril crystal. */
    public static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> REPAIRS_SPIRITWOOD_STAFF =
            net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,
                    net.minecraft.resources.Identifier.fromNamespaceAndPath(dev.agartha.Agartha.MOD_ID, "repairs/spiritwood_staff"));

    public static final DeferredItem<VrilFocusItem> SPIRITWOOD_STAFF = AgarthaItems.ITEMS.registerItem(
            "spiritwood_staff",
            properties -> new VrilFocusItem(properties.durability(VrilBalance.STAFF_DURABILITY)
                    .repairable(REPAIRS_SPIRITWOOD_STAFF).enchantable(15)));
    public static final DeferredItem<HollowboneShardItem> HOLLOWBONE_SHARD = AgarthaItems.ITEMS.registerItem(
            "hollowbone_shard",
            properties -> new HollowboneShardItem(properties.rarity(Rarity.UNCOMMON)));

    // ---- Entities ----

    public static final DeferredHolder<EntityType<?>, EntityType<SpellBolt>> SPELL_BOLT = ENTITIES.register(
            "spell_bolt",
            id -> EntityType.Builder.<SpellBolt>of(SpellBolt::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F).clientTrackingRange(4).updateInterval(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    public static final DeferredHolder<EntityType<?>, EntityType<VrilLight>> VRIL_LIGHT = ENTITIES.register(
            "vril_light",
            id -> EntityType.Builder.<VrilLight>of(VrilLight::new, MobCategory.MISC)
                    .sized(0.3F, 0.3F).clientTrackingRange(8).updateInterval(2).fireImmune()
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    // ---- Effects and sounds ----

    public static final DeferredHolder<MobEffect, VrilEffects.Marker> WARD =
            EFFECTS.register("ward", () -> new VrilEffects.Marker(MobEffectCategory.BENEFICIAL, 0x7FE9FF));
    /** Shown while a self-cast Light follows the player; the light itself is a {@link VrilLight}. */
    public static final DeferredHolder<MobEffect, VrilEffects.Marker> LANTERN_GLOW =
            EFFECTS.register("lantern_glow", () -> new VrilEffects.Marker(MobEffectCategory.BENEFICIAL, 0xFFE7A8));
    /** The Heal spell: mends 1 health every {@link VrilEffects.Mending#INTERVAL} ticks. */
    public static final DeferredHolder<MobEffect, VrilEffects.Mending> MENDING =
            EFFECTS.register("mending", () -> new VrilEffects.Mending(MobEffectCategory.BENEFICIAL, 0x9FF0B4));
    /** The Glide spell (Wayfarer): falls slowly and drifts where the glider looks ({@link VrilEffects#tickGlide}). */
    public static final DeferredHolder<MobEffect, VrilEffects.Marker> GLIDE =
            EFFECTS.register("glide", () -> new VrilEffects.Marker(MobEffectCategory.BENEFICIAL, 0xBFE6FF));
    public static final DeferredHolder<MobEffect, VrilEffects.Marker> CORRUPTION_TOUCHED =
            EFFECTS.register("corruption_touched", () -> new VrilEffects.Marker(MobEffectCategory.HARMFUL, 0x8E7BA8));
    public static final DeferredHolder<SoundEvent, SoundEvent> CORRUPTION_WHISPER =
            SOUNDS.register("corruption.whisper", SoundEvent::createVariableRangeEvent);

    // ---- Point of interest: kindled Wayshrines, for the Vril pocket lookup ----

    public static final DeferredHolder<PoiType, PoiType> KINDLED_WAYSHRINE_POI = POI_TYPES.register(
            "kindled_wayshrine",
            () -> new PoiType(WAYSHRINE.get().getStateDefinition().getPossibleStates().stream()
                    .filter(state -> state.getValue(WayshrineBlock.LIT))
                    .collect(Collectors.toUnmodifiableSet()), 0, 1));

    // ---- Spell particles (textures and definitions under assets/agartha/particles) ----

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SPELL_LIGHT =
            PARTICLES.register("spell_light", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SPELL_HEAL =
            PARTICLES.register("spell_heal", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SPELL_WARD =
            PARTICLES.register("spell_ward", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SPELL_SHADOW =
            PARTICLES.register("spell_shadow", () -> new SimpleParticleType(false));

    // ---- Menus ----

    /** The Wayfarer's Satchel (one to three rows, sent with the opening packet). */
    public static final DeferredHolder<net.minecraft.world.inventory.MenuType<?>,
            net.minecraft.world.inventory.MenuType<dev.agartha.vril.SatchelMenu>> SATCHEL_MENU = MENUS.register(
            "satchel", () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(
                    dev.agartha.vril.SatchelMenu::client));

    private AgarthaMagic() {
    }

    public static void register(IEventBus modBus) {
        BLOCK_ENTITIES.register(modBus);
        ENTITIES.register(modBus);
        EFFECTS.register(modBus);
        SOUNDS.register(modBus);
        POI_TYPES.register(modBus);
        PARTICLES.register(modBus);
        MENUS.register(modBus);
        VrilEffects.register();
    }
}
