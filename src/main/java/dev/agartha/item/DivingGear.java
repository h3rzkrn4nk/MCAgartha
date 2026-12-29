package dev.agartha.item;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.Agartha;
import dev.agartha.compat.CuriosCompat;
import dev.agartha.registry.AgarthaItems;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import dev.agartha.registry.AgarthaSounds;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * A diver's suit of oiled hide. Each piece makes its wearer faster in water, the fins most, and that is all it does: it
 * protects like leather and holds no air. Breath under water is left to Tidebreath and the Spirit Skiff. With Curios it also
 * fits slots of its own under other armor, where it only gives its speed.
 */
public final class DivingGear {
    /** What each piece adds to swimming speed; a full suit adds 80%. */
    public static final Map<ArmorItem.Type, Double> SWIM = Collections.unmodifiableMap(new EnumMap<>(Map.of(
            ArmorItem.Type.HELMET, 0.10, ArmorItem.Type.CHESTPLATE, 0.15, ArmorItem.Type.LEGGINGS, 0.20, ArmorItem.Type.BOOTS, 0.35)));
    private static final int DURABILITY = 12;
    private static final TagKey<Item> REPAIRS = TagKey.create(Registries.ITEM, id("repairs_diving_gear"));
    private static final Holder<ArmorMaterial> MATERIAL = AgarthaItems.armorMaterial("diving_gear", () -> new ArmorMaterial(
            Map.of(ArmorItem.Type.HELMET, 1, ArmorItem.Type.CHESTPLATE, 3, ArmorItem.Type.LEGGINGS, 2, ArmorItem.Type.BOOTS, 1), 12,
            AgarthaSounds.holder("item.diving_gear.equip"), () -> Ingredient.of(REPAIRS), List.of(new ArmorMaterial.Layer(id("diving_gear"))), 0F, 0F));

    public static final DeferredItem<Item> HOOD = piece("diving_hood", ArmorItem.Type.HELMET);
    public static final DeferredItem<Item> VEST = piece("diving_vest", ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<Item> LEGGINGS = piece("diving_leggings", ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<Item> FINS = piece("diving_fins", ArmorItem.Type.BOOTS);

    private DivingGear() {
    }

    /** Loads the class, so that its items are registered. */
    public static void init() {
        if (ModList.get().isLoaded("curios")) NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Post.class, event -> wearCurios(event.getEntity()));
    }

    /** The same speed for a piece in a Curios slot. One worn as armor already gives it, so a second adds nothing. */
    private static void wearCurios(Player player) {
        if (player.level().isClientSide() || player.tickCount % 10 != 0) return;
        AttributeInstance speed = player.getAttribute(NeoForgeMod.SWIM_SPEED);
        if (speed == null) return;
        for (var entry : pieces().entrySet()) {
            Item piece = entry.getValue().get();
            ResourceLocation id = entry.getValue().getId().withSuffix("_curio");
            boolean gives = !player.getItemBySlot(entry.getKey().getSlot()).is(piece) && !CuriosCompat.stack(player, piece).isEmpty();
            if (gives == speed.hasModifier(id)) continue;
            if (gives) speed.addTransientModifier(new AttributeModifier(id, SWIM.get(entry.getKey()), AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            else speed.removeModifier(id);
        }
    }

    public static Map<ArmorItem.Type, DeferredItem<Item>> pieces() {
        return Map.of(ArmorItem.Type.HELMET, HOOD, ArmorItem.Type.CHESTPLATE, VEST, ArmorItem.Type.LEGGINGS, LEGGINGS, ArmorItem.Type.BOOTS, FINS);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, path);
    }

    private static DeferredItem<Item> piece(String name, ArmorItem.Type type) {
        return AgarthaItems.ITEMS.registerItem(name, properties -> new Piece(name, type, properties.durability(type.getDurability(DURABILITY))));
    }

    private static final class Piece extends ArmorItem {
        private final AttributeModifier swim;
        private ItemAttributeModifiers modifiers;

        private Piece(String name, Type type, Properties properties) {
            super(MATERIAL, type, properties);
            swim = new AttributeModifier(id(name), SWIM.get(type), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        }

        @Override
        public ItemAttributeModifiers getDefaultAttributeModifiers() {
            if (modifiers == null) {
                modifiers = super.getDefaultAttributeModifiers().withModifierAdded(NeoForgeMod.SWIM_SPEED, swim,
                        EquipmentSlotGroup.bySlot(type.getSlot()));
            }
            return modifiers;
        }

        @Override
        public ResourceLocation getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, ArmorMaterial.Layer layer, boolean innerModel) {
            return id("textures/entity/equipment/" + (innerModel ? "humanoid_leggings" : "humanoid") + "/diving_gear.png");
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("item.agartha.diving_gear.desc").withStyle(ChatFormatting.GRAY));
        }
    }
}
