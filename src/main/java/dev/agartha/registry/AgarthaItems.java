package dev.agartha.registry;

import dev.agartha.Agartha;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.food.FoodProperties;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class AgarthaItems {
    public static final dev.agartha.compat.Registrations.Items ITEMS = new dev.agartha.compat.Registrations.Items(Agartha.MOD_ID);

    private static final TagKey<Item> VAEL_REPAIR_INGREDIENTS = TagKey.create(
            BuiltInRegistries.ITEM.key(),
            ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "repairs/vael")
    );

    public static final net.minecraft.world.item.Tier VAEL_TOOL_MATERIAL = new net.minecraft.world.item.Tier() {
        public int getUses() { return 3200; }
        public float getSpeed() { return 12.0F; }
        public float getAttackDamageBonus() { return 5.0F; }
        public net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> getIncorrectBlocksForDrops() { return BlockTags.INCORRECT_FOR_NETHERITE_TOOL; }
        public int getEnchantmentValue() { return 20; }
        public net.minecraft.world.item.crafting.Ingredient getRepairIngredient() { return net.minecraft.world.item.crafting.Ingredient.of(VAEL_REPAIR_INGREDIENTS); }
    };
    private static final DeferredRegister<net.minecraft.world.item.ArmorMaterial> ARMOR_MATERIALS =
            DeferredRegister.create(net.minecraft.core.registries.Registries.ARMOR_MATERIAL, Agartha.MOD_ID);
    public static final net.minecraft.core.Holder<net.minecraft.world.item.ArmorMaterial> VAEL_ARMOR_MATERIAL =
            ARMOR_MATERIALS.register("vael", () -> new net.minecraft.world.item.ArmorMaterial(
                    Map.of(net.minecraft.world.item.ArmorItem.Type.BOOTS, 4,
                            net.minecraft.world.item.ArmorItem.Type.LEGGINGS, 7,
                            net.minecraft.world.item.ArmorItem.Type.CHESTPLATE, 9,
                            net.minecraft.world.item.ArmorItem.Type.HELMET, 4,
                            net.minecraft.world.item.ArmorItem.Type.BODY, 8),
                    20, SoundEvents.ARMOR_EQUIP_NETHERITE,
                    () -> net.minecraft.world.item.crafting.Ingredient.of(VAEL_REPAIR_INGREDIENTS),
                    java.util.List.of(new net.minecraft.world.item.ArmorMaterial.Layer(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "vael"))),
                    4.5F, 0.2F));
    /** For {@link dev.agartha.item.VaelSet}: a material of the mod's own. */
    public static net.minecraft.core.Holder<net.minecraft.world.item.ArmorMaterial> armorMaterial(String name,
            java.util.function.Supplier<net.minecraft.world.item.ArmorMaterial> material) {
        return ARMOR_MATERIALS.register(name, material);
    }
    public static void registerMaterials(net.neoforged.bus.api.IEventBus bus) { ARMOR_MATERIALS.register(bus); }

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
            properties -> new Item(properties.food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.6F)
                    .usingConvertsTo(COCONUT_BOWL.get()).build()))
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
            properties -> new Item(properties.durability(500)));
    /** Two Ice Axes bound together so one held stack fills both virtual climbing hands. */
    public static final DeferredItem<Item> PAIRED_ICE_AXES = ITEMS.registerItem("paired_ice_axes",
            properties -> new Item(properties.durability(500).stacksTo(1)));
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
            properties -> new net.minecraft.world.item.PickaxeItem(VAEL_TOOL_MATERIAL, properties.attributes(net.minecraft.world.item.PickaxeItem.createAttributes(VAEL_TOOL_MATERIAL, 1.0F, -2.8F)))
    );
    public static final DeferredItem<Item> VAEL_AXE = ITEMS.registerItem(
            "vael_axe",
            properties -> new AxeItem(VAEL_TOOL_MATERIAL, properties.attributes(AxeItem.createAttributes(VAEL_TOOL_MATERIAL, 5.0F, -3.1F)))
    );
    public static final DeferredItem<Item> VAEL_SHOVEL = ITEMS.registerItem(
            "vael_shovel",
            properties -> new ShovelItem(VAEL_TOOL_MATERIAL, properties.attributes(ShovelItem.createAttributes(VAEL_TOOL_MATERIAL, 1.5F, -3.0F)))
    );
    public static final DeferredItem<Item> VAEL_HOE = ITEMS.registerItem(
            "vael_hoe",
            properties -> new HoeItem(VAEL_TOOL_MATERIAL, properties.attributes(HoeItem.createAttributes(VAEL_TOOL_MATERIAL, 0, -3.0F)))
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
            properties -> new dev.agartha.item.HeadItem(properties.stacksTo(1)
                    .rarity(net.minecraft.world.item.Rarity.EPIC)));
    public static final DeferredItem<Item> KINGS_EXECUTIONER = ITEMS.registerItem("kings_executioner",
            // 26.1 gives it a 5-block AttackRange component; 1.21.1 has none, so it adds two blocks of reach.
            properties -> new dev.agartha.item.AbilityWeaponItem(VAEL_TOOL_MATERIAL, properties
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(VAEL_TOOL_MATERIAL, 15F, -3F)
                            .withModifierAdded(net.minecraft.world.entity.ai.attributes.Attributes.ENTITY_INTERACTION_RANGE,
                                    new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                                            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("agartha", "executioner_reach"), 2,
                                            net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),
                                    net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND))
                    .rarity(net.minecraft.world.item.Rarity.EPIC),
                    dev.agartha.item.AbilityWeaponItem.Ability.SENTENCE));

    public static final DeferredItem<Item> VAEL_SWORD = ITEMS.registerItem(
            "vael_sword",
            properties -> new net.minecraft.world.item.SwordItem(VAEL_TOOL_MATERIAL, properties.attributes(net.minecraft.world.item.SwordItem.createAttributes(VAEL_TOOL_MATERIAL, 3, -2.4F)))
    );

    public static final DeferredItem<Item> SUNBLADE = ITEMS.registerItem(
            "sunblade",
            // Two-handed (ExecutionerHands): a point more than the Vael Sword it is forged from.
            properties -> new dev.agartha.item.AbilityWeaponItem(VAEL_TOOL_MATERIAL, properties
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(VAEL_TOOL_MATERIAL, 5.0F, -2.4F))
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
            properties -> new dev.agartha.item.VaelArmorItem(VAEL_ARMOR_MATERIAL, net.minecraft.world.item.ArmorItem.Type.HELMET, properties.durability(net.minecraft.world.item.ArmorItem.Type.HELMET.getDurability(48)))
    );
    public static final DeferredItem<Item> VAEL_CHESTPLATE = ITEMS.registerItem(
            "vael_chestplate",
            properties -> new dev.agartha.item.VaelArmorItem(VAEL_ARMOR_MATERIAL, net.minecraft.world.item.ArmorItem.Type.CHESTPLATE, properties.durability(net.minecraft.world.item.ArmorItem.Type.CHESTPLATE.getDurability(48)))
    );
    /** A Vael chestplate that is also an elytra: full chestplate armour, and it glides. Made
     *  from a Vael chestplate and an elytra (crafting_transmute keeps the chestplate's
     *  enchantments, damage and name). Gliding wears it as an elytra wears, and like one it
     *  stops gliding one use before breaking. */
    public static final DeferredItem<Item> VAEL_WINGED_CHESTPLATE = ITEMS.registerItem(
            "vael_winged_chestplate",
            properties -> new dev.agartha.item.WingedVaelArmorItem(VAEL_ARMOR_MATERIAL,
                    properties.durability(net.minecraft.world.item.ArmorItem.Type.CHESTPLATE.getDurability(48))
                            .rarity(net.minecraft.world.item.Rarity.EPIC))
    );
    public static final DeferredItem<Item> VAEL_LEGGINGS = ITEMS.registerItem(
            "vael_leggings",
            properties -> new dev.agartha.item.VaelArmorItem(VAEL_ARMOR_MATERIAL, net.minecraft.world.item.ArmorItem.Type.LEGGINGS, properties.durability(net.minecraft.world.item.ArmorItem.Type.LEGGINGS.getDurability(48)))
    );
    public static final DeferredItem<Item> VAEL_BOOTS = ITEMS.registerItem(
            "vael_boots",
            properties -> new dev.agartha.item.VaelArmorItem(VAEL_ARMOR_MATERIAL, net.minecraft.world.item.ArmorItem.Type.BOOTS, properties.durability(net.minecraft.world.item.ArmorItem.Type.BOOTS.getDurability(48)))
    );

    private AgarthaItems() {
    }
}
