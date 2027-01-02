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
import java.util.stream.Stream;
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

    /** Dead Vael Roots, as the Feeding's circle counts them. */
    public static final TagKey<net.minecraft.world.level.block.Block> DEAD_VAEL_ROOTS_TAG = TagKey.create(Registries.BLOCK,
            Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "dead_vael_roots"));
    /** Items that act as a Vril focus (cast spells, begin rituals). */
    public static final TagKey<Item> VRIL_FOCUS =
            TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "vril_focus"));
    /** The focus enchantment (data/agartha/enchantment): stronger spells. Only chests and the Wandering Mystic have it. */
    public static final net.minecraft.resources.ResourceKey<net.minecraft.world.item.enchantment.Enchantment> RESONANCE =
            net.minecraft.resources.ResourceKey.create(Registries.ENCHANTMENT,
                    Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "resonance"));

    // ---- Blocks ----

    public static final DeferredBlock<WayshrineBlock> WAYSHRINE = AgarthaBlocks.BLOCKS.registerBlock(
            "wayshrine",
            WayshrineBlock::new,
            properties -> properties.strength(3.0F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()
                    .lightLevel(state -> state.getValue(WayshrineBlock.LIT) ? 14 : 4));
    /** A Wayshrine with no Kindlings left, once it has gone dormant. */
    public static final DeferredBlock<dev.agartha.vril.ExhaustedWayshrineBlock> EXHAUSTED_WAYSHRINE =
            AgarthaBlocks.BLOCKS.registerBlock("exhausted_wayshrine", dev.agartha.vril.ExhaustedWayshrineBlock::new,
                    properties -> properties.strength(3.0F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<OfferingBowlBlock> OFFERING_BOWL = AgarthaBlocks.BLOCKS.registerBlock(
            "offering_bowl",
            OfferingBowlBlock::new,
            properties -> properties.strength(1.0F).sound(SoundType.WOOD).noOcclusion());
    /** Creative-only Wayshrine with unlimited Kindlings, for testing. Unbreakable in survival, no drops. */
    public static final DeferredBlock<dev.agartha.vril.DebugWayshrineBlock> DEBUG_WAYSHRINE =
            AgarthaBlocks.BLOCKS.registerBlock("debug_wayshrine", dev.agartha.vril.DebugWayshrineBlock::new,
                    properties -> properties.strength(-1.0F, 3_600_000.0F).sound(SoundType.STONE).noLootTable()
                            .lightLevel(state -> state.getValue(WayshrineBlock.LIT) ? 14 : 4));
    /** The three faction shrines (Shrines.md), sharing the Wayshrine's states, limits and dialog. */
    public static final DeferredBlock<dev.agartha.vril.HollowAltarBlock> HOLLOW_ALTAR = AgarthaBlocks.BLOCKS.registerBlock(
            "hollow_altar", dev.agartha.vril.HollowAltarBlock::new,
            properties -> properties.strength(2.5F, 6.0F).sound(SoundType.BONE_BLOCK).requiresCorrectToolForDrops()
                    .noOcclusion().lightLevel(state -> state.getValue(WayshrineBlock.LIT) ? 9 : 4));
    public static final DeferredBlock<dev.agartha.vril.WaystoneBlock> WAYSTONE = AgarthaBlocks.BLOCKS.registerBlock(
            "waystone", dev.agartha.vril.WaystoneBlock::new,
            properties -> properties.strength(3.0F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()
                    .lightLevel(state -> state.getValue(WayshrineBlock.LIT) ? 12 : 4));
    public static final DeferredBlock<dev.agartha.vril.StarLensBlock> STAR_LENS = AgarthaBlocks.BLOCKS.registerBlock(
            "star_lens", dev.agartha.vril.StarLensBlock::new,
            properties -> properties.strength(3.0F, 6.0F).sound(SoundType.COPPER).requiresCorrectToolForDrops()
                    .noOcclusion().lightLevel(state -> state.getValue(WayshrineBlock.LIT) ? 15 : 4));
    /** The optical instrument mounted on a ritual crystal near a Star Lens shrine. */
    public static final DeferredBlock<dev.agartha.vril.StarTelescopeBlock> STAR_TELESCOPE = AgarthaBlocks.BLOCKS.registerBlock(
            "star_telescope", dev.agartha.vril.StarTelescopeBlock::new,
            properties -> properties.strength(3.0F, 6.0F).sound(SoundType.COPPER).noOcclusion());
    public static final DeferredBlock<dev.agartha.vril.ExhaustedWayshrineBlock> SATED_ALTAR = usedUp("sated_altar",
            dev.agartha.vril.ShrineType.HOLLOW_ALTAR, SoundType.BONE_BLOCK);
    public static final DeferredBlock<dev.agartha.vril.ExhaustedWayshrineBlock> FALLEN_WAYSTONE = usedUp("fallen_waystone",
            dev.agartha.vril.ShrineType.WAYSTONE, SoundType.STONE);
    public static final DeferredBlock<dev.agartha.vril.ExhaustedWayshrineBlock> CLOUDED_LENS = usedUp("clouded_lens",
            dev.agartha.vril.ShrineType.STAR_LENS, SoundType.COPPER);

    private static DeferredBlock<dev.agartha.vril.ExhaustedWayshrineBlock> usedUp(String name,
            dev.agartha.vril.ShrineType type, SoundType sound) {
        return AgarthaBlocks.BLOCKS.registerBlock(name, p -> new dev.agartha.vril.ExhaustedWayshrineBlock(p, type),
                properties -> properties.strength(3.0F, 6.0F).sound(sound).requiresCorrectToolForDrops().noOcclusion());
    }

    /** The used-up form of a shrine of {@code type}. */
    public static net.minecraft.world.level.block.Block usedUp(dev.agartha.vril.ShrineType type) {
        return switch (type) {
            case WAYSHRINE -> EXHAUSTED_WAYSHRINE.get();
            case HOLLOW_ALTAR -> SATED_ALTAR.get();
            case WAYSTONE -> FALLEN_WAYSTONE.get();
            case STAR_LENS -> CLOUDED_LENS.get();
        };
    }

    public static final DeferredItem<BlockItem> WAYSHRINE_ITEM =
            AgarthaBlocks.ITEMS.registerSimpleBlockItem("wayshrine", WAYSHRINE);
    public static final DeferredItem<BlockItem> HOLLOW_ALTAR_ITEM =
            AgarthaBlocks.ITEMS.registerSimpleBlockItem("hollow_altar", HOLLOW_ALTAR);
    public static final DeferredItem<BlockItem> WAYSTONE_ITEM =
            AgarthaBlocks.ITEMS.registerSimpleBlockItem("waystone", WAYSTONE);
    public static final DeferredItem<BlockItem> STAR_TELESCOPE_ITEM =
            AgarthaBlocks.ITEMS.registerSimpleBlockItem("star_telescope", STAR_TELESCOPE);
    public static final DeferredItem<BlockItem> STAR_LENS_ITEM =
            AgarthaBlocks.ITEMS.registerSimpleBlockItem("star_lens", STAR_LENS);
    public static final DeferredItem<BlockItem> SATED_ALTAR_ITEM =
            AgarthaBlocks.ITEMS.registerSimpleBlockItem("sated_altar", SATED_ALTAR);
    public static final DeferredItem<BlockItem> FALLEN_WAYSTONE_ITEM =
            AgarthaBlocks.ITEMS.registerSimpleBlockItem("fallen_waystone", FALLEN_WAYSTONE);
    public static final DeferredItem<BlockItem> CLOUDED_LENS_ITEM =
            AgarthaBlocks.ITEMS.registerSimpleBlockItem("clouded_lens", CLOUDED_LENS);
    public static final DeferredItem<BlockItem> EXHAUSTED_WAYSHRINE_ITEM =
            AgarthaBlocks.ITEMS.registerSimpleBlockItem("exhausted_wayshrine", EXHAUSTED_WAYSHRINE);
    public static final DeferredItem<BlockItem> DEBUG_WAYSHRINE_ITEM =
            AgarthaBlocks.ITEMS.registerSimpleBlockItem("debug_wayshrine", DEBUG_WAYSHRINE);
    public static final DeferredItem<BlockItem> OFFERING_BOWL_ITEM =
            AgarthaBlocks.ITEMS.registerSimpleBlockItem("offering_bowl", OFFERING_BOWL);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<OfferingBowlBlockEntity>> OFFERING_BOWL_ENTITY =
            BLOCK_ENTITIES.register("offering_bowl",
                    () -> new BlockEntityType<>(OfferingBowlBlockEntity::new, OFFERING_BOWL.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<dev.agartha.world.cairn.WhisperingCairnBlockEntity>> WHISPERING_CAIRN_ENTITY =
            BLOCK_ENTITIES.register("whispering_cairn",
                    () -> new BlockEntityType<>(dev.agartha.world.cairn.WhisperingCairnBlockEntity::new,
                            dev.agartha.registry.AgarthaBlocks.WHISPERING_CAIRN.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<dev.agartha.world.structure.MillWheelBlock.Axle>> MILL_WHEEL_ENTITY =
            BLOCK_ENTITIES.register("mill_wheel", () -> new BlockEntityType<>(
                    dev.agartha.world.structure.MillWheelBlock.Axle::new, AgarthaBlocks.MILL_WHEEL.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<dev.agartha.world.structure.PendulumBlock.Pivot>> PENDULUM_ENTITY =
            BLOCK_ENTITIES.register("pendulum", () -> new BlockEntityType<>(
                    dev.agartha.world.structure.PendulumBlock.Pivot::new, AgarthaBlocks.PENDULUM.get()));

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

    /** A Relic Tablet: reading it teaches a relic glyph the reader doesn't know yet. */
    public static final DeferredItem<dev.agartha.vril.RelicTabletItem> RELIC_TABLET = AgarthaItems.ITEMS.registerItem(
            "relic_tablet",
            properties -> new dev.agartha.vril.RelicTabletItem(properties.rarity(Rarity.RARE).stacksTo(16)));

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

    public static final DeferredHolder<EntityType<?>, EntityType<dev.agartha.entity.SpellRune>> SPELL_RUNE =
            ENTITIES.register("spell_rune", id -> EntityType.Builder.<dev.agartha.entity.SpellRune>of(
                    dev.agartha.entity.SpellRune::new, MobCategory.MISC).sized(0.6F, 0.1F).clientTrackingRange(6)
                    .updateInterval(20).fireImmune().build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    public static final DeferredHolder<EntityType<?>, EntityType<dev.agartha.entity.SpellZone>> SPELL_ZONE =
            ENTITIES.register("spell_zone", id -> EntityType.Builder.<dev.agartha.entity.SpellZone>of(
                    dev.agartha.entity.SpellZone::new, MobCategory.MISC).sized(0.5F, 0.5F).clientTrackingRange(6)
                    .updateInterval(20).fireImmune().build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    public static final DeferredHolder<EntityType<?>, EntityType<dev.agartha.entity.SpellBarrier>> SPELL_BARRIER =
            ENTITIES.register("spell_barrier", id -> EntityType.Builder.<dev.agartha.entity.SpellBarrier>of(
                    dev.agartha.entity.SpellBarrier::new, MobCategory.MISC).sized(1.0F, 3.0F).clientTrackingRange(8)
                    .updateInterval(20).fireImmune().build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    public static final DeferredHolder<EntityType<?>, EntityType<dev.agartha.entity.SpellGate>> SPELL_GATE =
            ENTITIES.register("spell_gate", id -> EntityType.Builder.<dev.agartha.entity.SpellGate>of(
                    dev.agartha.entity.SpellGate::new, MobCategory.MISC).sized(1.2F, 2.2F).clientTrackingRange(8)
                    .updateInterval(20).fireImmune().build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    /** The Return ritual's Dream Door. */
    public static final DeferredHolder<EntityType<?>, EntityType<dev.agartha.entity.DreamDoor>> DREAM_DOOR =
            ENTITIES.register("dream_door", id -> EntityType.Builder.<dev.agartha.entity.DreamDoor>of(
                    dev.agartha.entity.DreamDoor::new, MobCategory.MISC).sized(1.0F, 2.2F).clientTrackingRange(8)
                    .updateInterval(20).fireImmune().build(ResourceKey.create(Registries.ENTITY_TYPE, id)));
    public static final DeferredHolder<EntityType<?>, EntityType<dev.agartha.entity.SpellEye>> SPELL_EYE =
            ENTITIES.register("spell_eye", id -> EntityType.Builder.<dev.agartha.entity.SpellEye>of(
                    dev.agartha.entity.SpellEye::new, MobCategory.MISC).sized(0.2F, 0.2F).clientTrackingRange(16)
                    .updateInterval(2).fireImmune().build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    // ---- Effects and sounds ----

    /** Phase 6 spell effects. Most are markers that events act on (see dev.agartha.vril.GlyphEvents). */
    public static final DeferredHolder<MobEffect, net.minecraft.world.effect.MobEffect> STRIDE = EFFECTS.register("stride",
            () -> new VrilEffects.Marker(MobEffectCategory.BENEFICIAL, 0xC8F0A0)
                    .addAttributeModifier(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED,
                            Identifier.fromNamespaceAndPath(dev.agartha.Agartha.MOD_ID, "effect.stride.speed"), 0.2,
                            net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE)
                    .addAttributeModifier(net.minecraft.world.entity.ai.attributes.Attributes.STEP_HEIGHT,
                            Identifier.fromNamespaceAndPath(dev.agartha.Agartha.MOD_ID, "effect.stride.step"), 0.5,
                            net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
    /** Shadowstep: untouchable while it lasts (GlyphEvents), 25% faster per level. */
    public static final DeferredHolder<MobEffect, net.minecraft.world.effect.MobEffect> SHADOWSTEP = EFFECTS.register(
            "shadowstep", () -> new VrilEffects.Marker(MobEffectCategory.BENEFICIAL, 0x2A1838)
                    .addAttributeModifier(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED,
                            Identifier.fromNamespaceAndPath(dev.agartha.Agartha.MOD_ID, "effect.shadowstep.speed"), 0.25,
                            net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    /** Shadowsight: sight in the dark; its amplifier is the caster's spell level − 1, and the client
     *  lightens the world by that much (see mixin.client.ShadowsightLightmapMixin). */
    public static final DeferredHolder<MobEffect, VrilEffects.Marker> SHADOWSIGHT = marker("shadowsight", MobEffectCategory.BENEFICIAL, 0x6A5A9A);
    public static final DeferredHolder<MobEffect, VrilEffects.Marker> BLESSING = marker("blessing", MobEffectCategory.BENEFICIAL, 0xFFF0A0);
    public static final DeferredHolder<MobEffect, VrilEffects.Marker> HOLLOW_OMEN = marker("hollow_omen", MobEffectCategory.HARMFUL, 0x9C53CC);
    public static final DeferredHolder<MobEffect, VrilEffects.Marker> BANE = marker("bane", MobEffectCategory.HARMFUL, 0x7A3050);
    public static final DeferredHolder<MobEffect, VrilEffects.Marker> FEAR = marker("fear", MobEffectCategory.HARMFUL, 0x502060);
    public static final DeferredHolder<MobEffect, VrilEffects.Marker> LURE = marker("lure", MobEffectCategory.HARMFUL, 0x9050A0);
    public static final DeferredHolder<MobEffect, VrilEffects.Marker> SLUMBER = marker("slumber", MobEffectCategory.HARMFUL, 0x6070C0);
    public static final DeferredHolder<MobEffect, VrilEffects.Marker> SILENCE = marker("silence", MobEffectCategory.HARMFUL, 0x404050);
    public static final DeferredHolder<MobEffect, VrilEffects.Marker> LAST_LIGHT = marker("last_light", MobEffectCategory.BENEFICIAL, 0xFFD060);
    public static final DeferredHolder<MobEffect, VrilEffects.Marker> HOVER = marker("hover", MobEffectCategory.BENEFICIAL, 0xBFE6FF);
    public static final DeferredHolder<MobEffect, VrilEffects.Marker> WATERSTRIDE = marker("waterstride", MobEffectCategory.BENEFICIAL, 0x60B0F0);
    public static final DeferredHolder<MobEffect, VrilEffects.Marker> VEIL = marker("veil", MobEffectCategory.BENEFICIAL, 0x708090);
    public static final DeferredHolder<MobEffect, VrilEffects.Marker> MARKED = marker("marked", MobEffectCategory.HARMFUL, 0xF0E060);
    public static final DeferredHolder<MobEffect, VrilEffects.Marker> EDGE = marker("edge", MobEffectCategory.BENEFICIAL, 0xE0E0F0);
    public static final DeferredHolder<MobEffect, VrilEffects.Marker> TRUESIGHT = marker("truesight", MobEffectCategory.BENEFICIAL, 0xA0F0F0);

    private static DeferredHolder<MobEffect, VrilEffects.Marker> marker(String name, MobEffectCategory category, int color) {
        return EFFECTS.register(name, () -> new VrilEffects.Marker(category, color));
    }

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
            () -> new PoiType(Stream.concat(
                            WAYSHRINE.get().getStateDefinition().getPossibleStates().stream(),
                            Stream.concat(DEBUG_WAYSHRINE.get().getStateDefinition().getPossibleStates().stream(),
                                    STAR_LENS.get().getStateDefinition().getPossibleStates().stream()))
                    .filter(state -> state.getValue(WayshrineBlock.LIT))
                    .collect(Collectors.toUnmodifiableSet()), 0, 1));
    /** A marked Waystone: +0.9 Vril/s for everyone within 16 blocks, but no Vril field. */
    public static final DeferredHolder<PoiType, PoiType> MARKED_WAYSTONE_POI = POI_TYPES.register(
            "marked_waystone", () -> new PoiType(litStates(WAYSTONE.get()), 0, 1));
    /** A fed Hollow Altar: a corruption field, and regeneration for Hollow casters only. */
    public static final DeferredHolder<PoiType, PoiType> FED_ALTAR_POI = POI_TYPES.register(
            "fed_altar", () -> new PoiType(litStates(HOLLOW_ALTAR.get()), 0, 1));

    private static java.util.Set<net.minecraft.world.level.block.state.BlockState> litStates(
            net.minecraft.world.level.block.Block block) {
        return block.getStateDefinition().getPossibleStates().stream()
                .filter(state -> state.getValue(WayshrineBlock.LIT)).collect(Collectors.toUnmodifiableSet());
    }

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
        AgarthaVrilItems.register(modBus);
        VrilEffects.register();
        dev.agartha.vril.SpellLevels.register();
        dev.agartha.vril.SpellScheduler.register();
        dev.agartha.vril.Highlights.register();
        dev.agartha.vril.ShrineMarker.register();
        dev.agartha.vril.GlyphEvents.register();
        dev.agartha.vril.Thralls.register();
        dev.agartha.vril.BeamChannels.register();
        dev.agartha.vril.Insight.register();
        dev.agartha.vril.VrilItemEvents.register();
        dev.agartha.vril.PathPassives.register();
    }
}
