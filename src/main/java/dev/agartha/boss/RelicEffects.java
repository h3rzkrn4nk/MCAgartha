package dev.agartha.boss;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.Agartha;
import dev.agartha.entity.HollowKing;
import dev.agartha.entity.Hollowed;
import dev.agartha.registry.AgarthaItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The boss relics ({@link BossRewards}). Worn in their Curios slot when Curios is installed; carried
 * anywhere in the inventory without it (like the Climbing Clip).
 *
 * <ul>
 *   <li><b>Sunwarden's Signet</b> (ring): melee hits set the foe alight; fire hurts half as much.</li>
 *   <li><b>Threshold Ward</b> (necklace): a blow that would kill leaves you at 4 health with a moment's
 *       Resistance and Regeneration; then it sleeps for five minutes.</li>
 *   <li><b>Bracelet of the Hollow Court</b> (bracelet): the Hollowed leave you be until you strike one.</li>
 *   <li><b>Galefeather Cloak</b> (back): falls hurt half as much; hold sneak while falling to drift down unhurt.</li>
 *   <li><b>Corona Charm</b> (charm): two more hearts, and under an open sky in daylight it slowly heals.</li>
 * </ul>
 */
public final class RelicEffects {
    public static final int SIGNET_BURN_SECONDS = 3;
    public static final float SIGNET_FIRE_FACTOR = 0.5F;
    /** Share of fall damage the cloak leaves when its wearer does not drift. */
    public static final float CLOAK_FALL_FACTOR = 0.5F;
    public static final int WARD_COOLDOWN = 20 * 60 * 5;
    public static final float WARD_HEALTH = 4F;
    /** How long a Hollowed may keep a bracelet wearer as its target after being struck. */
    public static final int COURT_PROVOKED_TICKS = 20 * 15;
    public static final double CORONA_HEALTH = 4;
    public static final int CORONA_HEAL_INTERVAL = 80;
    private static final String PROVOKED = "agartha_court_provoked";
    private static final ResourceLocation CORONA = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "corona_charm");

    private RelicEffects() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(RelicEffects::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(RelicEffects::onDeath);
        NeoForge.EVENT_BUS.addListener(RelicEffects::onFall);
        NeoForge.EVENT_BUS.addListener(RelicEffects::onChangeTarget);
        NeoForge.EVENT_BUS.addListener(RelicEffects::onTick);
    }

    /** The relic as worn: its Curios stack, or (without Curios) any carried stack; empty if none. */
    public static ItemStack worn(Player player, Item relic) {
        if (ModList.get().isLoaded("curios")) return dev.agartha.compat.CuriosCompat.stack(player, relic);
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(relic)) return stack;
        }
        return ItemStack.EMPTY;
    }

    public static boolean wears(Player player, Item relic) {
        return !worn(player, relic).isEmpty();
    }

    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide()) return;
        var source = event.getSource();
        // Sunwarden's Signet: a melee hit (the attacker is what struck) sets the foe alight.
        if (source.getDirectEntity() instanceof Player attacker && source.getEntity() == attacker
                && wears(attacker, AgarthaItems.SUNWARDEN_SIGNET.get()) && !victim.fireImmune()) {
            victim.igniteForSeconds(SIGNET_BURN_SECONDS);
        }
        if (victim instanceof Player player && source.is(DamageTypeTags.IS_FIRE)
                && wears(player, AgarthaItems.SUNWARDEN_SIGNET.get())) {
            event.setAmount(event.getAmount() * SIGNET_FIRE_FACTOR);
        }
        // Striking a Hollowed lets the court turn on you for a while.
        if (victim instanceof Hollowed && source.getEntity() instanceof Player attacker) {
            attacker.getPersistentData().putLong(PROVOKED, attacker.level().getGameTime());
        }
    }

    private static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        ItemStack ward = worn(player, AgarthaItems.THRESHOLD_WARD.get());
        if (ward.isEmpty() || player.getCooldowns().isOnCooldown(ward.getItem())) return;
        event.setCanceled(true);
        player.setHealth(WARD_HEALTH);
        player.removeAllEffects();
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 1));
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
        player.getCooldowns().addCooldown(ward.getItem(), WARD_COOLDOWN);
        ServerLevel level = player.serverLevel();
        level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1, player.getZ(), 40, 0.4, 0.8, 0.4, 0.08);
        level.playSound(null, player.blockPosition(), AgarthaSounds.cue("spell.rescue"), SoundSource.PLAYERS, 0.6F, 1F);
        player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.agartha.relic.ward"), true);
    }

    private static void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof Player player && !player.level().isClientSide()
                && wears(player, AgarthaItems.GALEFEATHER_CLOAK.get())) {
            event.setDamageMultiplier(event.getDamageMultiplier() * CLOAK_FALL_FACTOR);
        }
    }

    private static void onChangeTarget(LivingChangeTargetEvent event) {
        if (!(event.getEntity() instanceof Hollowed hollowed) || hollowed instanceof HollowKing) return;
        if (!(event.getNewAboutToBeSetTarget() instanceof Player player) || player.level().isClientSide()) return;
        if (!wears(player, AgarthaItems.HOLLOW_COURT_BRACELET.get())) return;
        long provoked = (player.getPersistentData().contains(PROVOKED) ? player.getPersistentData().getLong(PROVOKED) : Long.MIN_VALUE / 2);
        if (player.level().getGameTime() - provoked > COURT_PROVOKED_TICKS) event.setCanceled(true);
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 10 != 0) return;
        // Galefeather Cloak: sneak while falling to drift.
        if (!player.onGround() && player.isShiftKeyDown() && player.getDeltaMovement().y < -0.2
                && !player.isFallFlying() && wears(player, AgarthaItems.GALEFEATHER_CLOAK.get())) {
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 15, 0, false, false, true));
        }
        if (player.tickCount % 20 != 0) return;
        var maxHealth = player.getAttribute(Attributes.MAX_HEALTH);
        boolean corona = wears(player, AgarthaItems.CORONA_CHARM.get());
        if (maxHealth != null) {
            boolean has = maxHealth.hasModifier(CORONA);
            if (corona && !has) {
                maxHealth.addTransientModifier(new AttributeModifier(CORONA, CORONA_HEALTH, AttributeModifier.Operation.ADD_VALUE));
            } else if (!corona && has) {
                maxHealth.removeModifier(CORONA);
                if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
            }
        }
        if (corona && player.tickCount % CORONA_HEAL_INTERVAL == 0 && !player.level().isNight()
                && player.level().canSeeSky(player.blockPosition().above()) && player.getHealth() < player.getMaxHealth()) {
            player.heal(1F);
        }
    }
}
