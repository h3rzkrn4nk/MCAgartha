package dev.agartha.item;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.Agartha;
import dev.agartha.compat.CuriosCompat;
import dev.agartha.registry.AgarthaItems;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;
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
    public static final Map<ArmorType, Double> SWIM = Collections.unmodifiableMap(new EnumMap<>(Map.of(
            ArmorType.HELMET, 0.10, ArmorType.CHESTPLATE, 0.15, ArmorType.LEGGINGS, 0.20, ArmorType.BOOTS, 0.35)));
    private static final TagKey<Item> REPAIRS = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "repairs_diving_gear"));
    private static final ArmorMaterial MATERIAL = new ArmorMaterial(12, Map.of(ArmorType.HELMET, 1, ArmorType.CHESTPLATE, 3,
            ArmorType.LEGGINGS, 2, ArmorType.BOOTS, 1), 12, AgarthaSounds.holder("item.diving_gear.equip"), 0F, 0F, REPAIRS,
            ResourceKey.create(EquipmentAssets.ROOT_ID, Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "diving_gear")));

    public static final DeferredItem<Item> HOOD = piece("diving_hood", ArmorType.HELMET);
    public static final DeferredItem<Item> VEST = piece("diving_vest", ArmorType.CHESTPLATE);
    public static final DeferredItem<Item> LEGGINGS = piece("diving_leggings", ArmorType.LEGGINGS);
    public static final DeferredItem<Item> FINS = piece("diving_fins", ArmorType.BOOTS);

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
            Identifier id = entry.getValue().getId().withSuffix("_curio");
            boolean gives = !player.getItemBySlot(entry.getKey().getSlot()).is(piece) && !CuriosCompat.stack(player, piece).isEmpty();
            if (gives == speed.hasModifier(id)) continue;
            if (gives) speed.addTransientModifier(new AttributeModifier(id, SWIM.get(entry.getKey()), AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            else speed.removeModifier(id);
        }
    }

    public static boolean is(ItemStack stack) {
        return stack.getItem() instanceof Piece;
    }

    public static Map<ArmorType, DeferredItem<Item>> pieces() {
        return Map.of(ArmorType.HELMET, HOOD, ArmorType.CHESTPLATE, VEST, ArmorType.LEGGINGS, LEGGINGS, ArmorType.BOOTS, FINS);
    }

    private static DeferredItem<Item> piece(String name, ArmorType type) {
        return AgarthaItems.ITEMS.registerItem(name, properties -> new Piece(properties.humanoidArmor(MATERIAL, type).attributes(
                MATERIAL.createAttributes(type).withModifierAdded(NeoForgeMod.SWIM_SPEED,
                        new AttributeModifier(Identifier.fromNamespaceAndPath(Agartha.MOD_ID, name), SWIM.get(type), AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
                        EquipmentSlotGroup.bySlot(type.getSlot())))));
    }

    private static final class Piece extends Item {
        private Piece(Properties properties) {
            super(properties);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
            lines.accept(Component.translatable("item.agartha.diving_gear.desc").withStyle(ChatFormatting.GRAY));
        }
    }
}
