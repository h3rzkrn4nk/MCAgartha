package dev.agartha.registry;

import dev.agartha.Agartha;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class AgarthaItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Agartha.MOD_ID);

    private static final TagKey<Item> VAEL_REPAIR_INGREDIENTS = TagKey.create(
            BuiltInRegistries.ITEM.key(),
            Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "repairs/vael")
    );

    public static final ToolMaterial VAEL_TOOL_MATERIAL =
            new ToolMaterial(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 3200, 12.0F, 5.0F, 20, VAEL_REPAIR_INGREDIENTS);
    public static final ResourceKey<EquipmentAsset> VAEL_EQUIPMENT_ASSET = ResourceKey.create(
            EquipmentAssets.ROOT_ID,
            Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "vael")
    );
    /** Vael robes with Vael wings: the winged chestplate's worn look. */
    public static final ResourceKey<EquipmentAsset> VAEL_WINGED_EQUIPMENT_ASSET = ResourceKey.create(
            EquipmentAssets.ROOT_ID,
            Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "vael_winged")
    );
    public static final ArmorMaterial VAEL_ARMOR_MATERIAL = new ArmorMaterial(
            48,
            Map.of(
                    ArmorType.BOOTS, 4,
                    ArmorType.LEGGINGS, 7,
                    ArmorType.CHESTPLATE, 9,
                    ArmorType.HELMET, 4,
                    ArmorType.BODY, 8
            ),
            20,
            SoundEvents.ARMOR_EQUIP_NETHERITE,
            4.5F,
            0.2F,
            VAEL_REPAIR_INGREDIENTS,
            VAEL_EQUIPMENT_ASSET
    );

    public static final DeferredItem<Item> RAW_VAEL = ITEMS.registerSimpleItem("raw_vael");
    /** Placeholder icon; permanent quest entitlement lives on DreamProgress, not this item. */
    public static final DeferredItem<Item> ASTRAL_CORE = ITEMS.registerSimpleItem("astral_core", p -> p.stacksTo(1));
    public static final DeferredItem<Item> VAEL_INGOT = ITEMS.registerSimpleItem("vael_ingot");
    public static final DeferredItem<Item> COCONUT = ITEMS.registerSimpleItem("coconut");
    /** The empty shell of an eaten half. Fruit salad and smoothies are served in it. */
    public static final DeferredItem<Item> COCONUT_BOWL = ITEMS.registerSimpleItem("coconut_bowl");
    /** Split coconut: the edible half. Two come from one coconut. */
    public static final DeferredItem<Item> COCONUT_HALF = ITEMS.registerItem(
            "coconut_half",
            properties -> new Item(properties.food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.6F).build())
                    .usingConvertsTo(COCONUT_BOWL.get()))
    );
    /** Harvested deepwheat; three bake into deep bread. */
    public static final DeferredItem<Item> DEEPWHEAT = ITEMS.registerSimpleItem("deepwheat");
    public static final DeferredItem<Item> DEEP_BREAD = ITEMS.registerSimpleItem(
            "deep_bread",
            properties -> properties.food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.7F).build())
    );
    public static final DeferredItem<dev.agartha.item.PolarCompassItem> POLAR_COMPASS = ITEMS.registerItem(
            "polar_compass",
            properties -> new dev.agartha.item.PolarCompassItem(properties.stacksTo(1))
    );

    /** The expedition's sounding line: depth readings and the bell's echo lead toward a Polar Maw. */
    public static final DeferredItem<dev.agartha.item.SoundingLineItem> SOUNDING_LINE = ITEMS.registerItem(
            "sounding_line", properties -> new dev.agartha.item.SoundingLineItem(properties.durability(64)));
    /** Climbing gear (see dev.agartha.climbing.Climbing). The rope and piton are block items in AgarthaBlocks. */
    public static final DeferredItem<Item> ICE_AXE = ITEMS.registerItem("ice_axe",
            properties -> new Item(properties.pickaxe(ToolMaterial.IRON, 1.0F, -2.8F)));
    /** Two Ice Axes bound together so one held stack fills both virtual climbing hands. */
    public static final DeferredItem<Item> PAIRED_ICE_AXES = ITEMS.registerItem("paired_ice_axes",
            properties -> new Item(properties.pickaxe(ToolMaterial.IRON, 1.0F, -2.8F).durability(500).stacksTo(1)));
    /** Worn on the belt (a Curios belt slot; without Curios, carried): clips into rope. See RopeClip. */
    public static final DeferredItem<Item> CLIMBING_CLIP = ITEMS.registerItem("climbing_clip",
            properties -> new dev.agartha.climbing.ClimbingClipItem(properties.stacksTo(1)));

    /** Held in either hand: locks onto the rope so a climber can let go and rest. See Climbing. */
    public static final DeferredItem<Item> ROPE_BRAKE = ITEMS.registerItem("rope_brake",
            properties -> new Item(properties.stacksTo(1)));

    /** Quest goods of the sky whale, the gale carpet and the Astral trail. */
    public static final DeferredItem<Item> AETHER_SILK = ITEMS.registerItem("aether_silk", Item::new);
    /** The three parts of the Windcaller Chime, one in each of the Castle in the Sky's sealed chests. */
    public static final DeferredItem<Item> STORMGLASS_BELL = ITEMS.registerItem("stormglass_bell",
            properties -> new Item(properties.stacksTo(1)));
    public static final DeferredItem<Item> CLOUDSILK_CORD = ITEMS.registerItem("cloudsilk_cord",
            properties -> new Item(properties.stacksTo(1)));
    public static final DeferredItem<Item> SKYIRON_CLAPPER = ITEMS.registerItem("skyiron_clapper",
            properties -> new Item(properties.stacksTo(1)));
    /** Crafted from the three parts; hung in the chime frame on the Broken Ring, it calls the Unsung Gale. */
    public static final DeferredItem<Item> WINDCALLER_CHIME = ITEMS.registerItem("windcaller_chime",
            properties -> new Item(properties.stacksTo(1).rarity(net.minecraft.world.item.Rarity.RARE)));
    public static final DeferredItem<Item> THRESHOLD_FRAGMENT = ITEMS.registerItem("threshold_fragment",
            properties -> new Item(properties.stacksTo(16)));
    public static final DeferredItem<Item> WHALE_HARNESS = ITEMS.registerItem("whale_harness",
            properties -> new Item(properties.stacksTo(1)));
    public static final DeferredItem<dev.agartha.item.GoldenWhistleItem> GOLDEN_WHISTLE = ITEMS.registerItem("golden_whistle",
            properties -> new dev.agartha.item.GoldenWhistleItem(properties.durability(64)));
    public static final DeferredItem<dev.agartha.item.GaleCarpetItem> GALE_CARPET = ITEMS.registerItem("gale_carpet",
            properties -> new dev.agartha.item.GaleCarpetItem(properties.stacksTo(1)));

    public static final DeferredItem<Item> VAEL_PICKAXE = ITEMS.registerItem(
            "vael_pickaxe",
            properties -> new Item(properties.pickaxe(VAEL_TOOL_MATERIAL, 1.0F, -2.8F))
    );
    public static final DeferredItem<Item> VAEL_AXE = ITEMS.registerItem(
            "vael_axe",
            properties -> new AxeItem(VAEL_TOOL_MATERIAL, 5.0F, -3.1F, properties)
    );
    public static final DeferredItem<Item> VAEL_SHOVEL = ITEMS.registerItem(
            "vael_shovel",
            properties -> new ShovelItem(VAEL_TOOL_MATERIAL, 1.5F, -3.0F, properties)
    );
    public static final DeferredItem<Item> VAEL_HOE = ITEMS.registerItem(
            "vael_hoe",
            properties -> new HoeItem(VAEL_TOOL_MATERIAL, 0.0F, -3.0F, properties)
    );
    /** The Sun-Song's four verses, one from each keeper; all four wake the Avatar. See dev.agartha.boss.BossRewards. */
    public static final DeferredItem<Item> EMBER_VERSE = verse("ember_verse");
    public static final DeferredItem<Item> THRESHOLD_VERSE = verse("threshold_verse");
    public static final DeferredItem<Item> HOLLOW_VERSE = verse("hollow_verse");
    public static final DeferredItem<Item> SKY_VERSE = verse("sky_verse");
    /** Boss relics, worn in a Curios slot (carried without Curios). See dev.agartha.boss.RelicEffects. */
    public static final DeferredItem<Item> SUNWARDEN_SIGNET = relic("sunwarden_signet");
    public static final DeferredItem<Item> THRESHOLD_WARD = relic("threshold_ward");
    public static final DeferredItem<Item> HOLLOW_COURT_BRACELET = relic("hollow_court_bracelet");
    public static final DeferredItem<Item> GALEFEATHER_CLOAK = relic("galefeather_cloak");
    public static final DeferredItem<Item> CORONA_CHARM = relic("corona_charm");

    private static DeferredItem<Item> verse(String id) {
        return ITEMS.registerItem(id, properties -> new dev.agartha.item.BossRelicItem(properties.stacksTo(1)
                .rarity(net.minecraft.world.item.Rarity.RARE).fireResistant()
                .component(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true), false));
    }

    private static DeferredItem<Item> relic(String id) {
        return ITEMS.registerItem(id, properties -> new dev.agartha.item.BossRelicItem(properties.stacksTo(1)
                .rarity(net.minecraft.world.item.Rarity.EPIC).fireResistant(), true));
    }

    public static final DeferredItem<Item> HOLLOW_CROWN = ITEMS.registerItem("hollow_crown",
            properties -> new Item(properties.stacksTo(1).equippable(net.minecraft.world.entity.EquipmentSlot.HEAD)
                    .rarity(net.minecraft.world.item.Rarity.EPIC)));
    public static final DeferredItem<Item> KINGS_EXECUTIONER = ITEMS.registerItem("kings_executioner",
            properties -> new dev.agartha.item.AbilityWeaponItem(properties.sword(VAEL_TOOL_MATERIAL, 15F, -3F)
                    .rarity(net.minecraft.world.item.Rarity.EPIC)
                    .component(net.minecraft.core.component.DataComponents.SWING_ANIMATION,
                            new net.minecraft.world.item.component.SwingAnimation(net.minecraft.world.item.SwingAnimationType.WHACK, 16))
                    .component(net.minecraft.core.component.DataComponents.ATTACK_RANGE,
                            new net.minecraft.world.item.component.AttackRange(0, 5, 0, 6, 0, 1)),
                    dev.agartha.item.AbilityWeaponItem.Ability.SENTENCE));

    public static final DeferredItem<Item> VAEL_SWORD = ITEMS.registerItem(
            "vael_sword",
            properties -> new Item(properties.sword(VAEL_TOOL_MATERIAL, 3.0F, -2.4F))
    );

    public static final DeferredItem<Item> SUNBLADE = ITEMS.registerItem(
            "sunblade",
            // Two-handed (ExecutionerHands): a point more than the Vael Sword it is forged from.
            properties -> new dev.agartha.item.AbilityWeaponItem(properties.sword(VAEL_TOOL_MATERIAL, 5.0F, -2.4F)
                    .rarity(net.minecraft.world.item.Rarity.RARE).fireResistant(),
                    dev.agartha.item.AbilityWeaponItem.Ability.SUNBURST)
    );

    /** Rare materials of two Vael sets ({@link dev.agartha.item.VaelSet}); found, never made or sold. The ember
     *  lies in volcanic bombs and the great sun sites, the pearl with the drowned Hollowed, in Atlantis's
     *  observatory and now and then in a Seeker camp. */
    public static final DeferredItem<Item> SUNHEART_EMBER = ITEMS.registerItem("sunheart_ember",
            properties -> new Item(properties.rarity(net.minecraft.world.item.Rarity.RARE).fireResistant()));
    public static final DeferredItem<Item> MOONPEARL = ITEMS.registerItem("moonpearl",
            properties -> new Item(properties.rarity(net.minecraft.world.item.Rarity.RARE)));

    public static final DeferredItem<Item> VAEL_HELMET = ITEMS.registerItem(
            "vael_helmet",
            properties -> new Item(properties.humanoidArmor(VAEL_ARMOR_MATERIAL, ArmorType.HELMET))
    );
    public static final DeferredItem<Item> VAEL_CHESTPLATE = ITEMS.registerItem(
            "vael_chestplate",
            properties -> new Item(properties.humanoidArmor(VAEL_ARMOR_MATERIAL, ArmorType.CHESTPLATE))
    );
    /** A Vael chestplate that is also an elytra: full chestplate armour, and it glides. Made
     *  from a Vael chestplate and an elytra (crafting_transmute keeps the chestplate's
     *  enchantments, damage and name). Gliding wears it as an elytra wears, and like one it
     *  stops gliding one use before breaking. */
    public static final DeferredItem<Item> VAEL_WINGED_CHESTPLATE = ITEMS.registerItem(
            "vael_winged_chestplate",
            properties -> new Item(properties.humanoidArmor(VAEL_ARMOR_MATERIAL, ArmorType.CHESTPLATE)
                    .rarity(net.minecraft.world.item.Rarity.EPIC)
                    .component(net.minecraft.core.component.DataComponents.GLIDER, net.minecraft.util.Unit.INSTANCE)
                    .component(net.minecraft.core.component.DataComponents.EQUIPPABLE,
                            net.minecraft.world.item.equipment.Equippable.builder(net.minecraft.world.entity.EquipmentSlot.CHEST)
                                    .setEquipSound(SoundEvents.ARMOR_EQUIP_NETHERITE)
                                    .setAsset(VAEL_WINGED_EQUIPMENT_ASSET)
                                    .build()))
    );
    public static final DeferredItem<Item> VAEL_LEGGINGS = ITEMS.registerItem(
            "vael_leggings",
            properties -> new Item(properties.humanoidArmor(VAEL_ARMOR_MATERIAL, ArmorType.LEGGINGS))
    );
    public static final DeferredItem<Item> VAEL_BOOTS = ITEMS.registerItem(
            "vael_boots",
            properties -> new Item(properties.humanoidArmor(VAEL_ARMOR_MATERIAL, ArmorType.BOOTS))
    );

    private AgarthaItems() {
    }
}
