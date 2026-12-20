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
    public static void registerMaterials(net.neoforged.bus.api.IEventBus bus) { ARMOR_MATERIALS.register(bus); }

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
    public static final DeferredItem<Item> VAEL_SWORD = ITEMS.registerItem(
            "vael_sword",
            properties -> new net.minecraft.world.item.SwordItem(VAEL_TOOL_MATERIAL, properties.attributes(net.minecraft.world.item.SwordItem.createAttributes(VAEL_TOOL_MATERIAL, 3, -2.4F)))
    );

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
