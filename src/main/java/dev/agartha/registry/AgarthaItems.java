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
    /** Split coconut: the edible half. Two come from one coconut. */
    public static final DeferredItem<Item> COCONUT_HALF = ITEMS.registerSimpleItem(
            "coconut_half",
            properties -> properties.food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.6F).build())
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
    public static final DeferredItem<Item> THRESHOLD_FRAGMENT = ITEMS.registerItem("threshold_fragment",
            properties -> new Item(properties.stacksTo(16)));
    public static final DeferredItem<Item> WHALE_HARNESS = ITEMS.registerItem("whale_harness",
            properties -> new Item(properties.stacksTo(1)));
    public static final DeferredItem<dev.agartha.item.GoldenWhistleItem> GOLDEN_WHISTLE = ITEMS.registerItem("golden_whistle",
            properties -> new dev.agartha.item.GoldenWhistleItem(properties.stacksTo(1)));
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
    public static final DeferredItem<Item> VAEL_SWORD = ITEMS.registerItem(
            "vael_sword",
            properties -> new Item(properties.sword(VAEL_TOOL_MATERIAL, 3.0F, -2.4F))
    );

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
