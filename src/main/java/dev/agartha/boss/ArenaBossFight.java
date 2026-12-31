package dev.agartha.boss;

import dev.agartha.registry.AgarthaSounds;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * A scripted boss fought in a generated structure (Sunwarden, Hollow King). The boss is a placeholder mob
 * without AI that this class moves and attacks with. Its health is real, but a hit only lands while the
 * fight says it is {@link #vulnerable()}, and never takes it below the current phase's {@link #floor()}:
 * every phase must be played. Anyone inside the arena takes part. Hostile mobs, so no fight in Peaceful.
 */
public abstract class ArenaBossFight {
    public static final String BOSS_TAG = "agartha_arena_boss", ADD_TAG = "agartha_arena_add";
    /** Ticks with no one in the arena before the fight gives up. */
    static final int IDLE_LIMIT = 600;
    /** Every hit on a player is the base damage scaled by this. */
    static final float DAMAGE_SCALE = 1F;

    protected final ServerLevel level;
    protected final RandomSource random;
    protected final ServerBossEvent bar;
    protected final List<ServerPlayer> participants = new ArrayList<>();
    /** Everyone who has taken part, and those of them who died: for them this fight is over. */
    private final Set<UUID> fighters = new HashSet<>(), fallen = new HashSet<>();
    protected Mob boss;
    protected String phase;
    protected int age, phaseAge, idle, grace;
    /** What the players see painted on the floor; every blow with a warning marks its true reach here. */
    protected DangerZones zones;
    private int lastDeflect = -100;
    private String result = "";

    protected ArenaBossFight(ServerLevel level, String title, BossEvent.BossBarColor color, String firstPhase) {
        this.level = level;
        this.random = level.getRandom();
        this.bar = new ServerBossEvent(UUID.randomUUID(), Component.literal(title), color, BossEvent.BossBarOverlay.NOTCHED_10);
        this.bar.setPlayBossMusic(true);
        this.phase = firstPhase;
    }

    // ---- What each boss supplies ----

    /** Whether the entity counts as inside the arena. */
    protected abstract boolean inArena(Entity entity);
    /** Creates (not yet adds) the boss mob, placed and set up. Null if it can't be made. */
    protected abstract Mob createBoss();
    /** One tick of the current phase, with at least one participant present. */
    protected abstract void act();
    /** One tick in which it does not fight: before the first move, or with nobody in the arena. */
    protected void waiting() {}
    /** The lowest health the boss may be hit down to in this phase. */
    protected abstract float floor();
    /** Whether a hit lands now. */
    protected abstract boolean vulnerable();
    /** The phase that follows the current one, or "". */
    protected abstract String next();
    /** Called on entering a phase (also the first). */
    protected abstract void enter(String phase);
    /** Undo every change to the world; on a victory, grant what the fight grants. */
    protected abstract void finish(boolean victory);

    /** The owner used ({@code primary}: attacked, else used) a block; true if the fight took it. */
    public boolean use(ServerPlayer player, net.minecraft.core.BlockPos pos, boolean primary) { return false; }

    /** Whether a block may not be broken or replaced while the fight lasts. */
    public boolean protects(net.minecraft.core.BlockPos pos) { return false; }

    /** Whether a block may not be broken while the fight lasts (the props, and for some fights the arena). */
    public boolean guards(net.minecraft.core.BlockPos pos) { return protects(pos); }

    /** Extra scaling on a landed hit from this attacker (and its side effects). */
    protected float landed(ServerPlayer attacker, float amount) { return amount; }

    // ---- Lifecycle ----

    /** Spawns the boss and starts the first phase. False if it can't start (Peaceful, spawn refused). */
    public boolean start() {
        if (level.getDifficulty() == Difficulty.PEACEFUL) return false;
        boss = createBoss();
        if (boss == null) return false;
        boss.addTag(BOSS_TAG);
        boss.setNoAi(true);
        boss.setPersistenceRequired();
        boss.setSilent(true);
        // A boss that was already waiting in its arena is in the level.
        if (!boss.isAddedToLevel() && !level.addFreshEntity(boss)) return false;
        WorldBosses.add(this);
        zones = new DangerZones(level, boss.getId());
        updateParticipants();
        enter(phase);
        return true;
    }

    /** "" while the fight lasts; "success" or the reason it ended. */
    public String tick() {
        if (!result.isEmpty()) return result;
        if (boss == null || boss.isRemoved() && !boss.isDeadOrDying()) return result = "lost";
        if (boss.isDeadOrDying()) return result = "success";
        if (level.getDifficulty() == Difficulty.PEACEFUL) return result = "peaceful";
        if (vanished > 0 && --vanished == 0) boss.setInvisible(false);
        updateParticipants();
        if (participants.isEmpty()) {
            if (defeated(fighters, fallen, id -> level.getServer().getPlayerList().getPlayer(id) != null)) {
                for (UUID id : fallen)
                    if (level.getServer().getPlayerList().getPlayer(id) instanceof ServerPlayer p) p.sendSystemMessage(Component.translatable("message.agartha.boss.lost"));
                return result = "defeated";
            }
            if (++idle >= IDLE_LIMIT) return result = "abandoned";
            waiting();
            return "";
        }
        idle = 0;
        bar.setProgress(Math.clamp(boss.getHealth() / boss.getMaxHealth(), 0F, 1F));
        if (boss.isOnFire()) boss.clearFire();
        if (grace > 0) { grace--; waiting(); return ""; }
        age++;
        phaseAge++;
        act();
        String next = next();
        if (!next.isEmpty()) setPhase(next);
        return "";
    }

    /** Ends the fight: removes the bar and the boss, and puts the arena back. */
    public void end(boolean victory) {
        WorldBosses.remove(this);
        bar.removeAllPlayers();
        if (zones != null) zones.clear();
        if (boss != null && !boss.isDeadOrDying()) boss.discard();
        finish(victory);
    }

    /** Debug: jumps to a phase, with the boss's health at that phase's start. */
    public void jump(String selected, float health) {
        if (boss == null) return;
        boss.setHealth(health);
        setPhase(selected);
    }

    protected void setPhase(String next) {
        phase = next;
        phaseAge = 0;
        zones.clear();
        enter(next);
    }

    public String phase() { return phase; }
    public Mob boss() { return boss; }
    public List<ServerPlayer> participants() { return participants; }
    public ServerLevel level() { return level; }

    /** Whether everyone who fought has died. Someone still standing may have left the arena only for a moment; those who logged out don't count. */
    static boolean defeated(Set<UUID> fighters, Set<UUID> fallen, Predicate<UUID> online) {
        return !fallen.isEmpty() && fighters.stream().allMatch(id -> fallen.contains(id) || !online.test(id));
    }

    /** Whether this player died in this fight. They can't go on with it, but watch how it ends. */
    boolean fallen(Entity player) { return fallen.contains(player.getUUID()); }

    /** Who shares in a victory: the fighters, and the fallen who came back to see it. */
    public List<ServerPlayer> victors() {
        return level.players().stream().filter(p -> participants.contains(p) || fallen(p) && p.isAlive() && inArena(p)).toList();
    }

    private void updateParticipants() {
        // Whoever has respawned since is another player object; the one in this list stays dead.
        for (ServerPlayer p : participants) if (p.isDeadOrDying()) fallen.add(p.getUUID());
        participants.clear();
        for (ServerPlayer p : level.players())
            if (p.isAlive() && !p.isSpectator() && !fallen(p) && inArena(p)) {
                participants.add(p);
                fighters.add(p.getUUID());
            }
        for (ServerPlayer p : List.copyOf(bar.getPlayers())) if (!participants.contains(p)) bar.removePlayer(p);
        participants.forEach(bar::addPlayer);
    }

    // ---- Damage ----

    boolean owns(Entity entity) { return boss != null && entity == boss; }

    /** Whether the boss can't be touched right now (guarded, or the grace after a phase turns): spells
     *  then pass it by entirely, not just their damage. */
    boolean shielded() { return boss != null && (!vulnerable() || grace > 0); }

    /** What a hit on the boss really deals: 0 while it is guarded, never past the phase's floor. */
    float incoming(DamageSource source, float amount) {
        if (boss == null) return 0;
        if (!vulnerable() || grace > 0 || source.getEntity() != null && fallen(source.getEntity())) { deflect(source); return 0; }
        if (source.getEntity() instanceof ServerPlayer player) amount = landed(player, amount);
        amount /= damageScale;
        float dealt = limit(boss.getHealth(), floor(), amount);
        if (dealt <= 0) deflect(source);
        else {
            particle(ParticleTypes.DAMAGE_INDICATOR, boss.getX(), boss.getY() + boss.getBbHeight() * .6, boss.getZ(),
                    Math.clamp(Math.round(dealt / 2), 2, 10), .4, .4, .4, .2);
        }
        return dealt;
    }

    /** A hit of {@code amount} on {@code health} that may not pass {@code floor}. */
    static float limit(float health, float floor, float amount) {
        return Math.max(0, Math.min(amount, health - floor));
    }

    private void deflect(DamageSource source) {
        if (age - lastDeflect < 4) return;
        lastDeflect = age;
        var at = source.getSourcePosition();
        double x = at == null ? boss.getX() : (boss.getX() + at.x) / 2, z = at == null ? boss.getZ() : (boss.getZ() + at.z) / 2;
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, boss.getY() + boss.getBbHeight() * .6, z, 14, .2, .3, .2, .2);
        sound(boss.getX(), boss.getY(), boss.getZ(), AgarthaSounds.cue("entity.boss.deflect"), .5F, 1F);
    }

    // ---- Shared moves and effects ----

    protected void hurt(ServerPlayer player, float amount) {
        player.hurtServer(level, boss != null ? level.damageSources().mobAttack(boss) : level.damageSources().magic(),
                amount * DAMAGE_SCALE);
    }

    protected void hurtMagic(ServerPlayer player, float amount) {
        player.hurtServer(level, level.damageSources().magic(), amount * DAMAGE_SCALE);
    }

    protected void say(String key) {
        for (ServerPlayer p : participants) p.sendSystemMessage(Component.translatable(key));
    }

    protected ServerPlayer randomParticipant() {
        return participants.isEmpty() ? null : participants.get(random.nextInt(participants.size()));
    }

    protected void place(double x, double y, double z) {
        boss.setPos(x, y, z);
        boss.setDeltaMovement(0, 0, 0);
    }

    /** The next step of a straight flight from one point to another: never further than {@code speed}. */
    static net.minecraft.world.phys.Vec3 glide(net.minecraft.world.phys.Vec3 from, net.minecraft.world.phys.Vec3 to, double speed) {
        var way = to.subtract(from);
        double length = way.length();
        return length <= speed ? to : from.add(way.scale(speed / length));
    }

    /** One tick of flight towards a point, so the boss never jumps there. */
    protected void fly(double x, double y, double z, double speed) {
        var to = glide(boss.position(), new net.minecraft.world.phys.Vec3(x, y, z), speed);
        place(to.x, to.y, to.z);
    }

    /** Like {@link #fly}, but slowing down as it arrives. */
    protected void settle(double x, double y, double z, double speed) {
        double left = boss.position().distanceTo(new net.minecraft.world.phys.Vec3(x, y, z));
        fly(x, y, z, Math.min(speed, Math.max(.06, left * .25)));
    }

    /** The degrees a boss turns in a tick. */
    static final float TURN = 12;

    /** Turns towards a point, a little every tick. */
    protected void turn(double x, double z) { turn(boss, x, z); }

    static void turn(Mob mob, double x, double z) {
        double dx = x - mob.getX(), dz = z - mob.getZ();
        if (Math.hypot(dx, dz) < .5) return;
        float yaw = net.minecraft.util.Mth.wrapDegrees(net.minecraft.util.Mth.approachDegrees(mob.getYRot(),
                (float) Math.toDegrees(Math.atan2(-dx, dz)), TURN));
        mob.setYRot(yaw); mob.setYHeadRot(yaw); mob.setYBodyRot(yaw);
    }

    protected void watchNearest() {
        ServerPlayer near = null;
        for (ServerPlayer p : participants) if (near == null || p.distanceToSqr(boss) < near.distanceToSqr(boss)) near = p;
        if (near != null) turn(near.getX(), near.getZ());
    }

    /** Ticks a boss stays unseen after it vanishes: until players' games have carried it to its new place. */
    static final int VANISHED = 4;
    private int vanished;

    /** Vanishes and stands somewhere else, instead of being seen to shoot across the arena. */
    protected void vanish(double x, double y, double z) {
        place(x, y, z);
        boss.setInvisible(true);
        vanished = VANISHED;
    }

    protected void face(double x, double z) {
        float yaw = (float) Math.toDegrees(Math.atan2(-(x - boss.getX()), z - boss.getZ()));
        boss.setYRot(yaw); boss.setYHeadRot(yaw); boss.setYBodyRot(yaw);
    }

    protected void particle(ParticleOptions type, double x, double y, double z, int count, double dx, double dy, double dz, double speed) {
        level.sendParticles(type, true, false, x, y, z, count, dx, dy, dz, speed);
    }

    protected void ring(ParticleOptions type, double x, double y, double z, double radius) {
        int points = Math.max(12, (int) Math.ceil(radius * 3));
        for (int i = 0; i < points; i++) {
            double a = i * Math.PI * 2 / points;
            particle(type, x + Math.cos(a) * radius, y, z + Math.sin(a) * radius, 1, 0, 0, 0, 0);
        }
    }

    protected void line(ParticleOptions type, double x0, double y0, double z0, double x1, double y1, double z1, double step) {
        double length = Math.sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0) + (z1 - z0) * (z1 - z0));
        int dots = Math.max(1, (int) Math.ceil(length / step));
        for (int i = 0; i <= dots; i++) {
            double t = i / (double) dots;
            particle(type, x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, z0 + (z1 - z0) * t, 1, 0, 0, 0, 0);
        }
    }

    /** Both edges of a lane of this half width, along the floor. */
    protected void lane(ParticleOptions type, double x, double y, double z, double dx, double dz, double length, double halfWidth) {
        for (int side : new int[]{-1, 1}) {
            double ox = -dz * halfWidth * side, oz = dx * halfWidth * side;
            line(type, x + ox, y, z + oz, x + ox + dx * length, y, z + oz + dz * length, .8);
        }
    }

    protected void sound(double x, double y, double z, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, x, y, z, sound, SoundSource.HOSTILE, volume, pitch);
    }

    /** Minecraft caps maximum health at 1,024: a bigger pool is kept at this and the boss takes
     *  proportionally less from each hit instead, so it lasts as long as the full pool would. */
    static final float HEALTH_CAP = 1000F;
    /** What every landed hit is divided by: 1 unless the pool is bigger than {@link #HEALTH_CAP}. */
    protected float damageScale = 1F;

    /** Sets the boss's health pool (before it is added). */
    protected void health(Mob mob, float health) {
        float real = Math.min(health, HEALTH_CAP);
        damageScale = damageScale(health);
        var attribute = mob.getAttribute(Attributes.MAX_HEALTH);
        if (attribute != null) attribute.setBaseValue(real);
        mob.setHealth(real);
    }

    /** The divisor on landed hits for a pool of {@code health}: above the cap, pool ÷ cap. */
    static float damageScale(float health) { return health > HEALTH_CAP ? health / HEALTH_CAP : 1F; }

    /** Sets an add's (a guard's, an echo's) health; the fight's damage scale is the boss's alone. */
    protected static void addHealth(Mob mob, float health) {
        var attribute = mob.getAttribute(Attributes.MAX_HEALTH);
        if (attribute != null) attribute.setBaseValue(health);
        mob.setHealth(health);
    }

    /** The boss's pool as the fight means it: its real health times {@link #damageScale}. */
    float effectiveMaxHealth() { return boss == null ? 0 : boss.getMaxHealth() * damageScale; }

    protected static void scale(Mob mob, double scale) {
        var attribute = mob.getAttribute(Attributes.SCALE);
        if (attribute != null) attribute.setBaseValue(scale);
    }

    /** Horizontal distance from a point to the segment (x0,z0) + t(dx,dz), t in 0..length (unit direction). */
    static double segmentDistance(double x, double z, double x0, double z0, double dx, double dz, double length) {
        double t = Math.clamp((x - x0) * dx + (z - z0) * dz, 0, length);
        return Math.hypot(x - (x0 + dx * t), z - (z0 + dz * t));
    }
}
