package dev.agartha.item;

import dev.agartha.Agartha;
import dev.agartha.registry.AgarthaItems;
import dev.agartha.registry.AgarthaVrilItems;
import dev.agartha.vril.PathPassives;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Unit;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * The specialised Vael armour sets, one for each Path's theme. Each piece is a Vael piece reworked at a
 * smithing table (dev/generators/generate_vael_sets.py), a little tougher and just as durable; four of a kind
 * worn together give the set's passive, whatever Path the wearer follows. A Winged Vael Chestplate becomes
 * the set's winged chestplate, which glides and counts as its chestplate.
 *
 * <ul>
 *   <li><b>Sun-forged</b>, Sunfire: fire does nothing and lava half; whoever strikes the wearer burns,
 *       the Hollowed twice as long.</li>
 *   <li><b>Hollowbone</b>, Marrow Thirst: melee hits heal the wearer for part of the damage.</li>
 *   <li><b>Galewoven</b>, Tailwind: faster, steps up whole blocks, half the fall damage.</li>
 *   <li><b>Moonglass</b>, Moonsight: sight in the dark and through fog, and cheaper spells.</li>
 * </ul>
 */
public enum VaelSet {
    SUN_FORGED("sun_forged"), HOLLOWBONE("hollowbone"), GALEWOVEN("galewoven"), MOONGLASS("moonglass");

    /** Armour toughness each piece has over Vael's 4.5. A full Vael set already blocks the most armour can
     *  (80%) of any hit up to 26 damage, so toughness is what still helps: it blunts the heavier ones. The game
     *  counts at most 20 toughness, so a full set gains 2 over Vael, about 6% less damage from those hits. */
    public static final float EXTRA_TOUGHNESS = 1F;
    public static final float LAVA_FACTOR = 0.5F;
    public static final int BURN_SECONDS = 4, HOLLOWED_BURN_SECONDS = 8;
    public static final float DRAIN = 0.15F, DRAIN_MAX = 4F;
    /** Added to the player's own step height of 0.6. */
    public static final double SPEED = 0.15, STEP = 0.4;
    /** Share of fall damage a Galewoven wearer still takes. Only what costs a key, a hand or Vril spares all of it. */
    public static final float FALL_FACTOR = 0.5F;
    public static final float SPELL_COST = 0.85F;
    /** Night vision flickers in its last 10 seconds, so the sight is renewed well before. */
    private static final int SIGHT_TICKS = 300, INTERVAL = 20;
    private static final Identifier TAILWIND = Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "tailwind");

    private final String id;
    private final Map<ArmorType, DeferredItem<Item>> pieces;
    private final DeferredItem<Item> winged;

    VaelSet(String id) {
        this.id = id;
        ArmorMaterial vael = AgarthaItems.VAEL_ARMOR_MATERIAL;
        ArmorMaterial material = new ArmorMaterial(vael.durability(), vael.defense(), vael.enchantmentValue(), vael.equipSound(),
                vael.toughness() + EXTRA_TOUGHNESS, vael.knockbackResistance(), vael.repairIngredient(),
                asset(id));
        Map<ArmorType, DeferredItem<Item>> items = new EnumMap<>(ArmorType.class);
        for (ArmorType type : new ArmorType[] {ArmorType.HELMET, ArmorType.CHESTPLATE, ArmorType.LEGGINGS, ArmorType.BOOTS}) {
            items.put(type, AgarthaItems.ITEMS.registerItem(id + "_" + type.getName(), properties -> new Piece(
                    (id.equals("sun_forged") ? properties.fireResistant() : properties).humanoidArmor(material, type), this)));
        }
        pieces = Collections.unmodifiableMap(items);
        winged = AgarthaItems.ITEMS.registerItem(id + "_winged_chestplate", properties -> new Piece(
                (id.equals("sun_forged") ? properties.fireResistant() : properties).humanoidArmor(material, ArmorType.CHESTPLATE)
                        .rarity(Rarity.EPIC)
                        .component(DataComponents.GLIDER, Unit.INSTANCE)
                        .component(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.CHEST)
                                .setEquipSound(vael.equipSound()).setAsset(asset(id + "_winged")).build()), this));
    }

    private static ResourceKey<EquipmentAsset> asset(String name) {
        return ResourceKey.create(EquipmentAssets.ROOT_ID, Identifier.fromNamespaceAndPath(Agartha.MOD_ID, name));
    }

    public String id() {
        return id;
    }

    /** The set's helmet, chestplate, leggings and boots. */
    public Map<ArmorType, DeferredItem<Item>> pieces() {
        return pieces;
    }

    /** The chestplate with wings: it glides like an elytra and counts as the set's chestplate. */
    public DeferredItem<Item> winged() {
        return winged;
    }

    /** Whether {@code entity} wears all four pieces. */
    public boolean worn(LivingEntity entity) {
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.CHEST, EquipmentSlot.HEAD, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (!(entity.getItemBySlot(slot).getItem() instanceof Piece piece) || piece.set != this) return false;
        }
        return true;
    }

    /** What one melee hit of {@code damage} gives back to a Hollowbone wearer. */
    public static float drain(float damage) {
        return Math.min(DRAIN_MAX, Math.max(0F, damage) * DRAIN);
    }

    /** Registers the pieces (by loading this class) and the passives. */
    public static void register() {
        NeoForge.EVENT_BUS.addListener(VaelSet::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(VaelSet::onDamaged);
        NeoForge.EVENT_BUS.addListener(VaelSet::onFall);
        NeoForge.EVENT_BUS.addListener(VaelSet::onTick);
    }

    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !event.getSource().is(DamageTypeTags.IS_FIRE)
                || !SUN_FORGED.worn(player)) return;
        if (event.getSource().is(DamageTypes.LAVA)) event.setAmount(event.getAmount() * LAVA_FACTOR);
        else event.setCanceled(true);
    }

    private static void onDamaged(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        DamageSource source = event.getSource();
        // Only blows struck by hand: arrows, spells and thorns have another direct entity or type.
        if (victim.level().isClientSide() || event.getHealthDamage() <= 0F || source.is(DamageTypes.THORNS)
                || !(source.getEntity() instanceof LivingEntity attacker) || source.getDirectEntity() != attacker) return;
        if (victim instanceof ServerPlayer player && attacker != player && SUN_FORGED.worn(player)) {
            attacker.igniteForSeconds(PathPassives.hollowed(attacker) ? HOLLOWED_BURN_SECONDS : BURN_SECONDS);
        }
        if (attacker instanceof ServerPlayer player && source.is(DamageTypeTags.IS_PLAYER_ATTACK)
                && !(victim instanceof ArmorStand) && player.isAlive() && HOLLOWBONE.worn(player)) {
            player.heal(drain(event.getHealthDamage()));
        }
    }

    private static void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && GALEWOVEN.worn(player)) {
            event.setDamageMultiplier(event.getDamageMultiplier() * FALL_FACTOR);
        }
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % INTERVAL != 0) return;
        // The flames go out, or they would keep covering the wearer's view.
        if (player.isOnFire() && !player.isInLava() && SUN_FORGED.worn(player)) player.clearFire();
        boolean gale = GALEWOVEN.worn(player);
        modifier(player, Attributes.MOVEMENT_SPEED, gale, SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        modifier(player, Attributes.STEP_HEIGHT, gale, STEP, AttributeModifier.Operation.ADD_VALUE);
        if (MOONGLASS.worn(player)) {
            see(player, MobEffects.NIGHT_VISION);
            see(player, AgarthaVrilItems.CLEAR_SIGHT);
        }
    }

    private static void modifier(ServerPlayer player, Holder<Attribute> attribute, boolean on, double amount,
            AttributeModifier.Operation operation) {
        var instance = player.getAttribute(attribute);
        if (instance == null || instance.hasModifier(TAILWIND) == on) return;
        if (on) instance.addTransientModifier(new AttributeModifier(TAILWIND, amount, operation));
        else instance.removeModifier(TAILWIND);
    }

    private static void see(ServerPlayer player, Holder<MobEffect> effect) {
        player.addEffect(new MobEffectInstance(effect, SIGHT_TICKS, 0, true, false, false));
    }

    /** One piece of a set; its tooltip says what the full set does. */
    public static final class Piece extends Item {
        private final VaelSet set;

        Piece(Properties properties, VaelSet set) {
            super(properties);
            this.set = set;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                    Consumer<Component> builder, TooltipFlag flag) {
            String key = "armor_set.agartha." + set.id;
            builder.accept(Component.translatable("armor_set.agartha.full", Component.translatable(key)).withStyle(ChatFormatting.GOLD));
            builder.accept(Component.translatable(key + ".1").withStyle(ChatFormatting.GRAY));
            builder.accept(Component.translatable(key + ".2").withStyle(ChatFormatting.GRAY));
        }
    }
}
