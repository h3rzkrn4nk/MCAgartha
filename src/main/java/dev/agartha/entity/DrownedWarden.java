package dev.agartha.entity;

import dev.agartha.boss.DangerZone;
import dev.agartha.boss.DangerZones;
import dev.agartha.registry.AgarthaEntities;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Wreck sentinel. The lash draws swimmers in, then a marked pressure sphere bursts. */
public final class DrownedWarden extends HollowedDrowned {
    private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(),
            Component.translatable("entity.agartha.drowned_warden"), BossEvent.BossBarColor.BLUE,
            BossEvent.BossBarOverlay.NOTCHED_10);
    public static final int MAX_HEALTH = 240;
    /** The burst's reach, and the ticks from its marking to the blow. */
    private static final double BURST = 3.5;
    private static final int WARNING = 40;
    /** How far from the visitor it looks for water to rise from, nearest first. */
    private static final int[] WATER_SEARCH = {5, 8, 12, 16};
    private int cooldown = 60;
    private int warning;
    private Vec3 center = Vec3.ZERO;
    private DangerZones zones;

    public DrownedWarden(EntityType<? extends DrownedWarden> type, Level level) {
        super(type, level);
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.TRIDENT));
        setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
        setDropChance(EquipmentSlot.MAINHAND, 0);
        setDropChance(EquipmentSlot.HEAD, 0);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return HollowedDrowned.createAttributes().add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.SCALE, 1.4).add(Attributes.KNOCKBACK_RESISTANCE, 0.75)
                .add(Attributes.ATTACK_DAMAGE, 4);
    }

    @Override
    protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput input) {
        super.readAdditionalSaveData(input);
        BossHealth.raise(this, 120, MAX_HEALTH);
    }

    private static boolean nearby(ServerPlayer player) {
        return !player.level().getEntitiesOfClass(DrownedWarden.class, player.getBoundingBox().inflate(96),
                DrownedWarden::isAlive).isEmpty();
    }

    public static boolean summon(ServerPlayer player) {
        ServerLevel level = player.level();
        if (level.getDifficulty() == Difficulty.PEACEFUL || nearby(player)) return false;
        var boss = AgarthaEntities.DROWNED_WARDEN.get().create(level, EntitySpawnReason.TRIGGERED);
        if (boss == null || !boss.positionAtWreck(player)) return false;
        boss.setPersistenceRequired();
        if (!level.addFreshEntity(boss)) return false;
        if (!player.isCreative()) boss.setTarget(player);
        boss.playSound(dev.agartha.registry.AgarthaSounds.voice("drowned_warden", "surge"), 1, 0.8F);
        return true;
    }

    /** The nearest water around the visitor that covers the enlarged body, never dry ground: a hull lying
     *  high on the beach wakes nobody until someone comes to it from a side with water. */
    private boolean positionAtWreck(ServerPlayer player) {
        ServerLevel level = player.level();
        for (int distance : WATER_SEARCH) {
            for (int dy : new int[]{0, 1, -1, 2, -2, 3, -3, 4, -4, -5, -6}) {
                for (int i = 0; i < 16; i++) {
                    double angle = i * Math.PI / 8;
                    snapTo(player.getX() + distance * Math.cos(angle), player.getY() + dy,
                            player.getZ() + distance * Math.sin(angle), 0, 0);
                    if (level.isPositionEntityTicking(blockPosition()) && submerged(level) && level.noCollision(this)) return true;
                }
            }
        }
        return false;
    }

    private boolean submerged(ServerLevel level) {
        for (var pos = blockPosition().mutable(); pos.getY() < getBoundingBox().maxY - 0.5; pos.move(net.minecraft.core.Direction.UP)) {
            if (!level.isWaterAt(pos)) return false;
        }
        return true;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    private DangerZones zones(ServerLevel level) {
        if (zones == null) zones = new DangerZones(level, getId());
        return zones;
    }

    /** A Warden that dies or leaves takes its burst with it. */
    @Override
    public void remove(RemovalReason reason) {
        if (zones != null) zones.clear();
        super.remove(reason);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel level) || !isAlive()) return;
        bar.setProgress(getHealth() / getMaxHealth());
        bar.setPlayBossMusic(getTarget() != null);
        boolean deep = getHealth() <= getMaxHealth() / 2;
        if (warning == 0) {
            var target = getTarget();
            if (target == null || distanceTo(target) > 18 || !getSensing().hasLineOfSight(target) || --cooldown > 0) return;
            // At half health the burst follows the swimmer's last position instead of the Warden.
            center = (deep ? target : this).getBoundingBox().getCenter();
            warning = WARNING;
            zones(level).mark(DangerZone.ball(center.x, center.y, center.z, BURST, WARNING));
            triggerAnim("current", "lash");
            playSound(dev.agartha.registry.AgarthaSounds.voice("drowned_warden", "surge"), 1, deep ? 1.25F : 1.0F);
        }
        if (--warning % 4 != 0) return;
        double radius = BURST;
        for (int i = 0; i < 32; i++) {
            double angle = i * Math.PI / 16;
            double x = radius * Math.cos(angle), z = radius * Math.sin(angle);
            level.sendParticles(ParticleTypes.END_ROD, center.x + x, center.y, center.z + z, 1, 0, 0, 0, 0);
            level.sendParticles(ParticleTypes.END_ROD, center.x, center.y + x, center.z + z, 1, 0, 0, 0, 0);
        }
        if (warning > 0) return;
        cooldown = deep ? 45 : 85;
        level.sendParticles(ParticleTypes.BUBBLE, center.x, center.y, center.z, 120, 1, 1, 1, 0.2);
        playSound(dev.agartha.registry.AgarthaSounds.voice("drowned_warden", "burst"), 1.0F, 1.0F);
        for (ServerPlayer player : level.players()) {
            Vec3 delta = player.getBoundingBox().getCenter().subtract(center);
            if (delta.lengthSqr() > radius * radius || player.isCreative() || player.isSpectator()
                    || !getSensing().hasLineOfSight(player)) continue;
            if (player.hurtServer(level, damageSources().mobAttack(this), 10)) {
                Vec3 push = delta.normalize().scale(1.2);
                player.push(push.x, push.y + 0.3, push.z);
                player.hurtMarked = true;
            }
        }
    }

    @Override
    protected String voiceName() {
        return "drowned_warden";
    }
}
