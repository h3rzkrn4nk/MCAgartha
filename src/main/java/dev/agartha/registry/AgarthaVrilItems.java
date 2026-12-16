package dev.agartha.registry;

import dev.agartha.Agartha;
import dev.agartha.effect.VrilEffects;
import dev.agartha.item.VrilFocusItem;
import dev.agartha.item.VrilGauntletItem;
import dev.agartha.vril.VrilBalance;
import dev.agartha.vril.VrilBrewEffect;
import dev.agartha.vril.VrilLanternBlock;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.SoundType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Phase 6 focuses, materials, glyph items, Vril stores, Hollow items, brews and foods
 * (docs/magic/Focuses and Items.md). Items go through {@link AgarthaItems#ITEMS}, so the creative
 * tab lists them.
 */
public final class AgarthaVrilItems {
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, Agartha.MOD_ID);
    private static final DeferredRegister<Potion> POTIONS = DeferredRegister.create(Registries.POTION, Agartha.MOD_ID);

    private AgarthaVrilItems() {
    }

    private static TagKey<Item> itemTag(String path) {
        return TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Agartha.MOD_ID, path));
    }

    // ---- Materials ----

    public static final DeferredItem<Item> MOONGLASS = AgarthaItems.ITEMS.registerSimpleItem("moonglass");
    public static final DeferredItem<Item> MOONGLASS_DUST = AgarthaItems.ITEMS.registerSimpleItem("moonglass_dust");
    public static final DeferredItem<Item> SUNSHARD = AgarthaItems.ITEMS.registerItem("sunshard",
            p -> new Item(p.rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> RIMESHARD = AgarthaItems.ITEMS.registerSimpleItem("rimeshard");

    // ---- Focuses ----

    public static final TagKey<Item> REPAIRS_ROD = itemTag("repairs/vril_rod");
    public static final TagKey<Item> REPAIRS_MOONGLASS = itemTag("repairs/moonglass_staff");
    public static final TagKey<Item> REPAIRS_GAUNTLET = itemTag("repairs/vril_gauntlet");
    public static final TagKey<Item> REPAIRS_BONE_FOCUS = itemTag("repairs/bone_focus");

    public static final DeferredItem<VrilFocusItem> VRIL_ROD = AgarthaItems.ITEMS.registerItem("vril_rod",
            p -> new VrilFocusItem(p.durability(VrilBalance.ROD_DURABILITY).repairable(REPAIRS_ROD).enchantable(15),
                    VrilFocusItem.Kind.ROD));
    public static final DeferredItem<VrilFocusItem> MOONGLASS_STAFF = AgarthaItems.ITEMS.registerItem("moonglass_staff",
            p -> new VrilFocusItem(p.durability(VrilBalance.MOONGLASS_DURABILITY).repairable(REPAIRS_MOONGLASS)
                    .enchantable(18).rarity(Rarity.UNCOMMON), VrilFocusItem.Kind.MOONGLASS));
    public static final DeferredItem<VrilFocusItem> BONE_FOCUS = AgarthaItems.ITEMS.registerItem("bone_focus",
            p -> new VrilFocusItem(p.durability(VrilBalance.BONE_FOCUS_DURABILITY).repairable(REPAIRS_BONE_FOCUS)
                    .enchantable(12).rarity(Rarity.UNCOMMON), VrilFocusItem.Kind.BONE));
    public static final DeferredItem<VrilGauntletItem> VRIL_GAUNTLET = AgarthaItems.ITEMS.registerItem("vril_gauntlet",
            p -> new VrilGauntletItem(p.durability(VrilBalance.GAUNTLET_DURABILITY).repairable(REPAIRS_GAUNTLET)
                    .enchantable(15).rarity(Rarity.RARE)));

    // ---- Glyph items ----

    public static final DeferredItem<dev.agartha.item.GlyphChiselItem> GLYPH_CHISEL = AgarthaItems.ITEMS.registerItem(
            "glyph_chisel", p -> new dev.agartha.item.GlyphChiselItem(p.durability(VrilBalance.CHISEL_DURABILITY)));
    public static final DeferredItem<Item> GLYPH_FRAGMENT = AgarthaItems.ITEMS.registerItem("glyph_fragment",
            p -> new Item(p.rarity(Rarity.UNCOMMON)));

    // ---- The Sun-Lens (Seekers' quest) ----

    public static final DeferredItem<Item> SUN_LENS_HALF_KEEPER = AgarthaItems.ITEMS.registerItem("sun_lens_half_keeper",
            p -> new dev.agartha.item.SunLensHalfItem(p.rarity(Rarity.EPIC).stacksTo(1).fireResistant()));
    public static final DeferredItem<Item> SUN_LENS_HALF_TEMPLE = AgarthaItems.ITEMS.registerItem("sun_lens_half_temple",
            p -> new dev.agartha.item.SunLensHalfItem(p.rarity(Rarity.EPIC).stacksTo(1).fireResistant()));
    /** The assembled lens: a quest key held as an advancement; this item is only its icon. */
    public static final DeferredItem<Item> SUN_LENS_GLYPH = AgarthaItems.ITEMS.registerItem("sun_lens_glyph",
            p -> new Item(p.rarity(Rarity.EPIC).stacksTo(1)));

    // ---- Vril stores ----

    public static final DeferredBlock<VrilLanternBlock> VRIL_LANTERN = AgarthaBlocks.BLOCKS.registerBlock("vril_lantern",
            p -> new VrilLanternBlock(p, false),
            p -> p.strength(3.5F).sound(SoundType.LANTERN).noOcclusion().lightLevel(s -> 15));
    public static final DeferredBlock<VrilLanternBlock> HOLLOWBONE_LANTERN = AgarthaBlocks.BLOCKS.registerBlock(
            "hollowbone_lantern", p -> new VrilLanternBlock(p, true),
            p -> p.strength(3.5F).sound(SoundType.BONE_BLOCK).noOcclusion().lightLevel(s -> 11));
    public static final DeferredItem<BlockItem> VRIL_LANTERN_ITEM = AgarthaItems.ITEMS.registerItem("vril_lantern",
            p -> new BlockItem(VRIL_LANTERN.get(), p.useBlockDescriptionPrefix()));
    public static final DeferredItem<BlockItem> HOLLOWBONE_LANTERN_ITEM = AgarthaItems.ITEMS.registerItem(
            "hollowbone_lantern", p -> new BlockItem(HOLLOWBONE_LANTERN.get(), p.useBlockDescriptionPrefix().rarity(Rarity.UNCOMMON)));

    // ---- Hollow items ----

    public static final DeferredItem<Item> HOLLOWBONE_CHARM = AgarthaItems.ITEMS.registerItem("hollowbone_charm",
            p -> new Item(p.stacksTo(1).rarity(Rarity.UNCOMMON)));

    // ---- Foods ----

    public static final DeferredItem<Item> DRIED_LANTERNFRUIT = AgarthaItems.ITEMS.registerItem("dried_lanternfruit",
            p -> new Item(p.food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.4F).build())));
    public static final DeferredItem<Item> CHOIR_BREAD = AgarthaItems.ITEMS.registerItem("choir_bread",
            p -> new Item(p.food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.7F).build())));

    // ---- Brew effects and potions ----

    /** Mist tea: −1% corruption every 30 s while it lasts, below 75%. */
    public static final DeferredHolder<MobEffect, VrilEffects.Marker> MIST_TEA = EFFECTS.register("mist_tea",
            () -> new VrilEffects.Marker(MobEffectCategory.BENEFICIAL, 0xB8C8C0));
    /** Seeker's salve: fog lifts (the client renders fog three times as far). */
    public static final DeferredHolder<MobEffect, VrilEffects.Marker> CLEAR_SIGHT = EFFECTS.register("clear_sight",
            () -> new VrilEffects.Marker(MobEffectCategory.BENEFICIAL, 0xD8E8FF));
    /** Dreamroot tonic: the nearest unexplored structure within 1,000 blocks becomes a waypoint. */
    public static final DeferredHolder<MobEffect, VrilBrewEffect> DREAM_SIGHT = EFFECTS.register("dream_sight",
            () -> new VrilBrewEffect(VrilBrewEffect.Kind.DREAM_SIGHT, 0x9A7AD0));
    /** Vril tonic: +20 Vril at once, on the Vril-food cooldown. */
    public static final DeferredHolder<MobEffect, VrilBrewEffect> VRIL_SURGE = EFFECTS.register("vril_surge",
            () -> new VrilBrewEffect(VrilBrewEffect.Kind.VRIL_SURGE, 0x7FE9FF));

    public static final DeferredHolder<Potion, Potion> KEEPERS_DRAUGHT = POTIONS.register("keepers_draught",
            () -> new Potion("keepers_draught", new MobEffectInstance(AgarthaMagic.MENDING, 60),
                    new MobEffectInstance(AgarthaMagic.WARD, 300)));
    public static final DeferredHolder<Potion, Potion> MIST_TEA_POTION = POTIONS.register("mist_tea",
            () -> new Potion("mist_tea", new MobEffectInstance(MIST_TEA, 6000)));
    public static final DeferredHolder<Potion, Potion> SEEKERS_SALVE = POTIONS.register("seekers_salve",
            () -> new Potion("seekers_salve", new MobEffectInstance(CLEAR_SIGHT, 3600)));
    public static final DeferredHolder<Potion, Potion> DREAMROOT_TONIC = POTIONS.register("dreamroot_tonic",
            () -> new Potion("dreamroot_tonic", new MobEffectInstance(DREAM_SIGHT, 1)));
    public static final DeferredHolder<Potion, Potion> VRIL_TONIC = POTIONS.register("vril_tonic",
            () -> new Potion("vril_tonic", new MobEffectInstance(VRIL_SURGE, 1)));

    public static void register(IEventBus modBus) {
        EFFECTS.register(modBus);
        POTIONS.register(modBus);
        NeoForge.EVENT_BUS.addListener(AgarthaVrilItems::brewing);
    }

    private static Item item(String path) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(Agartha.MOD_ID, path));
    }

    private static void brewing(RegisterBrewingRecipesEvent event) {
        var b = event.getBuilder();
        b.addMix(Potions.AWKWARD, item("lanternfruit"), KEEPERS_DRAUGHT);
        b.addMix(Potions.AWKWARD, item("pale_hanging_moss"), MIST_TEA_POTION);
        b.addMix(Potions.AWKWARD, MOONGLASS_DUST.get(), SEEKERS_SALVE);
        b.addMix(Potions.AWKWARD, item("dreamroot"), DREAMROOT_TONIC);
        b.addMix(Potions.AWKWARD, AgarthaBlocks.VRIL_CRYSTAL.get().asItem(), VRIL_TONIC);
    }
}
