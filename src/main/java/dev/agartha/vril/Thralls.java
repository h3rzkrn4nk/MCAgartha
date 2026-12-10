package dev.agartha.vril;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Thrall (Hollow, tier 4): a weakened mob fights for its binder for a while, then crumbles.
 * One thrall per caster. The bond lives in the mob's persistent data, so it outlasts a reload.
 */
public final class Thralls {
    public static final String OWNER = "agartha.thrall_owner";
    public static final String UNTIL = "agartha.thrall_until";
    /** A mob binds only below this share of its health; a stronger one just takes the hurt. */
    public static final float BIND_HEALTH = 0.3F;
    public static final float FAIL_DAMAGE = 4F;
    private static final List<Mob> LIVE = new ArrayList<>();

    private Thralls() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(Thralls::onServerTick);
        NeoForge.EVENT_BUS.addListener(Thralls::onJoin);
        NeoForge.EVENT_BUS.addListener(Thralls::onChangeTarget);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> { LIVE.clear(); LAST_BOUND.clear(); });
    }

    /** Whether {@code e} is a thrall bound to {@code caster}. */
    public static boolean ownedBy(LivingEntity e, Player caster) {
        return e instanceof Mob && (e.getPersistentData().contains(OWNER, net.minecraft.nbt.Tag.TAG_STRING) ? e.getPersistentData().getString(OWNER) : "").equals(caster.getUUID().toString());
    }

    /** Thrall 5: binds a mob at up to half its health, for twice as long. */
    public static final float BIND_HEALTH_LEVELLED = 0.5F;
    /** A newly bound thrall is mended to at least this share of its health, to be worth having. */
    public static final float BOUND_HEALTH = 0.65F;
    /** The game tick each caster last bound a thrall, so a Ring that binds one and fails another keeps its cooldown. */
    private static final java.util.Map<java.util.UUID, Long> LAST_BOUND = new java.util.HashMap<>();

    /** The health a mob is mended to when bound: {@link #BOUND_HEALTH} of its maximum, or more if it has it. */
    static float boundHealth(float health, float max) {
        return Math.max(health, max * BOUND_HEALTH);
    }

    public static void bind(ServerPlayer caster, LivingEntity target, int ticks, Entity source) {
        ServerLevel level = caster.serverLevel();
        boolean five = SpellLevels.has(caster, "thrall", SpellLevels.FIRST_SPECIAL);
        if (five) ticks *= 2;
        if (!(target instanceof Mob mob) || target instanceof Player || GlyphEffects.boss(target)
                || target.getHealth() > target.getMaxHealth() * (five ? BIND_HEALTH_LEVELLED : BIND_HEALTH)) {
            target.hurt( level.damageSources().indirectMagic(source, caster), FAIL_DAMAGE);
            caster.displayClientMessage(Component.translatable("message.agartha.thrall.too_strong"), true);
            refundCooldown(caster);
            return;
        }
        // One thrall at a time (two at Thrall 10): the oldest crumbles.
        int keep = SpellLevels.has(caster, "thrall", SpellLevels.SECOND_SPECIAL) ? 1 : 0;
        List<Mob> mine = new ArrayList<>(LIVE.stream().filter(m -> ownedBy(m, caster)).toList());
        for (int i = 0; i < mine.size() - keep; i++) crumble(mine.get(i));
        CompoundTag tag = mob.getPersistentData();
        tag.putString(OWNER, caster.getUUID().toString());
        tag.putLong(UNTIL, level.getGameTime() + ticks);
        mob.setTarget(null);
        mob.setPersistenceRequired();
        mob.setHealth(boundHealth(mob.getHealth(), mob.getMaxHealth()));
        LIVE.add(mob);
        LAST_BOUND.put(caster.getUUID(), level.getGameTime());
        level.sendParticles(ParticleTypes.SCULK_SOUL, mob.getX(), mob.getY() + mob.getBbHeight(), mob.getZ(), 12,
                0.3, 0.3, 0.3, 0.02);
        caster.displayClientMessage(Component.translatable("message.agartha.thrall.bound", mob.getDisplayName()), true);
    }

    /**
     * A failed binding gives Thrall's cooldown back. It is cleared a tick later, after the cast has set
     * it (an instant Form delivers before the cooldown is set), unless the same cast bound another mob.
     */
    private static void refundCooldown(ServerPlayer caster) {
        ServerLevel level = caster.serverLevel();
        long failedAt = level.getGameTime();
        net.minecraft.resources.ResourceLocation thrall =
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(dev.agartha.Agartha.MOD_ID, "thrall");
        SpellScheduler.after(level, 1, () -> {
            if (caster.isRemoved() || LAST_BOUND.getOrDefault(caster.getUUID(), -1L) == failedAt) return;
            Spells.data(caster).setCooldownUntil(thrall, 0L);
            Spells.sync(caster);
        });
    }

    /** Frees a thrall (Dispel): it is its own again, and hostile as before. */
    public static void release(ServerLevel level, LivingEntity e) {
        if (!(e instanceof Mob mob) || !e.getPersistentData().contains(OWNER)) return;
        e.getPersistentData().remove(OWNER);
        e.getPersistentData().remove(UNTIL);
        LIVE.remove(mob);
    }

    private static void crumble(Mob mob) {
        LIVE.remove(mob);
        if (mob.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.ASH, mob.getX(), mob.getY() + mob.getBbHeight() / 2, mob.getZ(), 30,
                    0.3, 0.5, 0.3, 0.02);
            level.sendParticles(ParticleTypes.SCULK_SOUL, mob.getX(), mob.getY() + mob.getBbHeight() / 2, mob.getZ(), 6,
                    0.3, 0.5, 0.3, 0.02);
        }
        mob.discard();
    }

    private static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof Mob mob
                && mob.getPersistentData().contains(OWNER) && !LIVE.contains(mob)) {
            LIVE.add(mob);
        }
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        if (LIVE.isEmpty()) return;
        for (Mob mob : List.copyOf(LIVE)) {
            if (mob.isRemoved() || !mob.isAlive()) {
                LIVE.remove(mob);
                continue;
            }
            if (!(mob.level() instanceof ServerLevel level) || level.getGameTime() % 10 != 0) continue;
            if (level.getGameTime() >= (mob.getPersistentData().contains(UNTIL, net.minecraft.nbt.Tag.TAG_ANY_NUMERIC) ? mob.getPersistentData().getLong(UNTIL) : 0L)) {
                crumble(mob);
                continue;
            }
            LivingEntity target = mob.getTarget();
            if (target == null || !target.isAlive() || !enemyOf(mob, target)) mob.setTarget(nearestEnemy(level, mob));
        }
    }

    /** Whether a thrall should fight {@code target}: hostile things that aren't its master's. */
    private static boolean enemyOf(Mob thrall, LivingEntity target) {
        if (target == thrall || target instanceof Player) return false;
        String owner = (thrall.getPersistentData().contains(OWNER, net.minecraft.nbt.Tag.TAG_STRING) ? thrall.getPersistentData().getString(OWNER) : "");
        if (owner.equals((target.getPersistentData().contains(OWNER, net.minecraft.nbt.Tag.TAG_STRING) ? target.getPersistentData().getString(OWNER) : "-"))) return false;
        return target instanceof Enemy
                || (target instanceof Mob m && m.getTarget() != null && m.getTarget().getUUID().toString().equals(owner));
    }

    private static LivingEntity nearestEnemy(ServerLevel level, Mob thrall) {
        LivingEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, thrall.getBoundingBox().inflate(16),
                e -> e.isAlive() && enemyOf(thrall, e))) {
            double d = e.distanceToSqr(thrall);
            if (d < bestD) {
                bestD = d;
                best = e;
            }
        }
        return best;
    }

    /** A thrall never turns on its master or the master's allies. */
    private static void onChangeTarget(LivingChangeTargetEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide()) return;
        String owner = (mob.getPersistentData().contains(OWNER, net.minecraft.nbt.Tag.TAG_STRING) ? mob.getPersistentData().getString(OWNER) : "");
        if (owner.isEmpty() || event.getNewAboutToBeSetTarget() == null) return;
        LivingEntity target = event.getNewAboutToBeSetTarget();
        if (target instanceof Player || owner.equals((target.getPersistentData().contains(OWNER, net.minecraft.nbt.Tag.TAG_STRING) ? target.getPersistentData().getString(OWNER) : "-"))) {
            event.setCanceled(true);
        }
    }
}
