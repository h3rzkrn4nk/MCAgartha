package dev.agartha.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A two-handed weapon with a special move on right click (King's Executioner, Sunblade). The move uses
 * the item cooldown, which the client sees too: the HUD shows it in a spell slot beside the hotbar.
 * It only strikes what is hostile: monsters, and mobs hunting the wielder.
 */
public final class AbilityWeaponItem extends SwordItem {
    public enum Ability {
        /** A heavy cleave in front: finishes off the badly wounded, staggers the rest. */
        SENTENCE("sentence", 400),
        /** A flare of sunlight around the wielder: burns, and lays bare the undead and the Hollowed. */
        SUNBURST("sunburst", 300);

        public final String id;
        public final int cooldown;

        Ability(String id, int cooldown) {
            this.id = id;
            this.cooldown = cooldown;
        }

        public ResourceLocation icon() {
            return ResourceLocation.fromNamespaceAndPath("agartha", "weapon_ability/" + id);
        }
    }

    // Sentence: a 120-degree arc out to 4 blocks.
    static final double SENTENCE_RANGE = 4.0, SENTENCE_HALF_ANGLE = 60;
    static final float SENTENCE_DAMAGE = 12F;
    /** At or below this share of its health, an ordinary foe caught by the Sentence dies outright. */
    static final float EXECUTE_BELOW = 0.3F;
    // Sunburst: 5 blocks around; the undead and Hollowed take half again.
    static final double SUNBURST_RADIUS = 5.0;
    static final float SUNBURST_DAMAGE = 6F, SUNBURST_LIGHT_BONUS = 1.5F;
    static final int SUNBURST_FIRE_SECONDS = 5;

    private final Ability ability;

    public AbilityWeaponItem(Tier tier, Properties properties, Ability ability) {
        super(tier, properties);
        this.ability = ability;
    }

    public Ability ability() {
        return ability;
    }

    public static Ability ability(ItemStack stack) {
        return stack.getItem() instanceof AbilityWeaponItem weapon ? weapon.ability : null;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(stack);
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResultHolder.success(stack);
        ServerLevel server = serverPlayer.serverLevel();
        switch (ability) {
            case SENTENCE -> sentence(server, serverPlayer);
            case SUNBURST -> sunburst(server, serverPlayer);
        }
        player.swing(hand, true);
        player.getCooldowns().addCooldown(this, ability.cooldown);
        if (!player.getAbilities().instabuild) stack.hurtAndBreak(2, serverPlayer, LivingEntity.getSlotForHand(hand));
        return InteractionResultHolder.consume(stack);
    }

    private static void sentence(ServerLevel level, ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z).normalize();
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(SENTENCE_RANGE), e -> hostile(player, e))) {
            Vec3 to = target.getBoundingBox().getCenter().subtract(eye);
            if (!inArc(to, look, SENTENCE_RANGE, SENTENCE_HALF_ANGLE)) continue;
            boolean executed = executes(target.getHealth(), target.getMaxHealth(), boss(target));
            float damage = executed ? Math.max(SENTENCE_DAMAGE, target.getHealth() + 1F) : SENTENCE_DAMAGE;
            if (!target.hurt(player.damageSources().playerAttack(player), damage)) continue;
            target.knockback(0.8, -flat.x, -flat.z);
            if (target.isAlive()) target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), player);
            if (executed) {
                level.sendParticles(ParticleTypes.SOUL, target.getX(), target.getY(0.6), target.getZ(), 12, 0.3, 0.4, 0.3, 0.03);
            }
        }
        // Trace the rim in the plane of the cut, even when aiming up or down.
        Vec3 right = look.cross(player.getUpVector(1)).normalize();
        for (int i = -4; i <= 4; i++) {
            Vec3 at = eye.add(sentenceEdge(look, right, i / 4.0));
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, player.getX() + flat.x * 2, player.getY() + 0.1,
                player.getZ() + flat.z * 2, 20, 1.0, 0.05, 1.0, 0.02);
        level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1F, 0.6F);
        level.playSound(null, player.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.5F, 0.5F);
    }

    private static void sunburst(ServerLevel level, ServerPlayer player) {
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(SUNBURST_RADIUS), e -> hostile(player, e))) {
            if (target.distanceTo(player) > SUNBURST_RADIUS) continue;
            boolean fears = fearsLight(target);
            if (!target.hurt(player.damageSources().playerAttack(player),
                    SUNBURST_DAMAGE * (fears ? SUNBURST_LIGHT_BONUS : 1F))) continue;
            target.igniteForSeconds(SUNBURST_FIRE_SECONDS);
            Vec3 away = target.position().subtract(player.position());
            target.knockback(0.5, -away.x, -away.z);
            if (fears && target.isAlive()) target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120), player);
        }
        double y = player.getY() + 1.0;
        for (int i = 0; i < 32; i++) {
            double angle = i * Math.PI * 2 / 32;
            for (double r : new double[] {2.0, SUNBURST_RADIUS}) {
                level.sendParticles(ParticleTypes.FLAME, player.getX() + Math.cos(angle) * r, y,
                        player.getZ() + Math.sin(angle) * r, 1, 0, 0.05, 0, 0.01);
            }
        }
        level.sendParticles(ParticleTypes.END_ROD, player.getX(), y, player.getZ(), 40, 0.4, 0.6, 0.4, 0.25);
        level.playSound(null, player.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1F, 0.8F);
        level.playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8F, 1.6F);
    }

    /** Monsters, and any mob hunting the wielder; never the wielder's allies, pets or other players. */
    public static boolean hostile(ServerPlayer player, LivingEntity e) {
        if (e == player || !e.isAlive() || e.isSpectator() || !e.attackable() || e instanceof Player) return false;
        if (dev.agartha.vril.Spells.isAlly(player, e)) return false;
        return e instanceof Enemy || e instanceof Mob mob && mob.getTarget() == player;
    }

    /** Whether a point (relative to the eye) lies in the arc in front: within range and the half angle. */
    static boolean inArc(Vec3 to, Vec3 look, double range, double halfAngleDegrees) {
        double length = to.length();
        if (length > range) return false;
        if (length < 1.0E-4) return true;
        return to.scale(1 / length).dot(look) >= Math.cos(Math.toRadians(halfAngleDegrees));
    }

    /** The Sentence finishes an ordinary foe at or below {@link #EXECUTE_BELOW} of its health; never a boss. */
    static boolean executes(float health, float maxHealth, boolean boss) {
        return !boss && maxHealth > 0 && health <= maxHealth * EXECUTE_BELOW;
    }

    public static boolean boss(LivingEntity e) {
        return e.getTags().contains(dev.agartha.boss.ArenaBossFight.BOSS_TAG)
                || e.getType().builtInRegistryHolder().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)
                || e.getMaxHealth() >= 100F;
    }

    static boolean fearsLight(LivingEntity e) {
        if (e.getType().is(net.minecraft.tags.EntityTypeTags.UNDEAD)) return true;
        String path = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath();
        return path.contains("hollow") || path.contains("corrupt");
    }

    static Vec3 sentenceEdge(Vec3 look, Vec3 right, double fraction) {
        double angle = Math.toRadians(fraction * SENTENCE_HALF_ANGLE);
        return look.scale(Math.cos(angle) * SENTENCE_RANGE).add(right.scale(Math.sin(angle) * SENTENCE_RANGE));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        java.util.function.Consumer<Component> builder = tooltip::add;
        builder.accept(Component.translatable("item.agartha.two_handed").withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable("weapon_ability.agartha." + ability.id,
                ability.cooldown / 20).withStyle(ChatFormatting.GOLD));
        builder.accept(Component.translatable("weapon_ability.agartha." + ability.id + ".desc")
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
