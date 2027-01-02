package dev.agartha.boss;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.registry.AgarthaEntities;
import dev.agartha.entity.HollowKing;
import dev.agartha.entity.HollowKing.Action;
import dev.agartha.vril.Spells;
import dev.agartha.vril.VrilData;
import dev.agartha.vril.VrilPath;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * The Hollow King, on the Hollowed Warren's throne (the "throne" module, 29 x 25 x 29; see
 * generate_warrens_and_settlements.py {@code throne_room}). Template positions: floor y 0 (feet at 1),
 * the dais x 8..20, z 2..8 (top y 3), the seat x 12..16, z 4..7 (feet at 6), the nave z 12..27 and the
 * passage in at z 28. Three movements:
 * <ol>
 *   <li><b>The Court</b> (100–65%): the King rises from the throne and calls guards out of soul circles on
 *       the nave floor. A player carrying a bright light (a torch, lantern, glowstone…) at a circle scatters
 *       its summoning. Guards ward the King until the forced opening after every two waves.</li>
 *   <li><b>The Drain</b> (65–30%): the King hangs over the nave and drinks Vril. Three pools of pale light
 *       drift across the floor: outside them the dark drains Vril and health, and wounds deeper once Vril runs out.</li>
 *   <li><b>The Collapse</b> (30–0%): the King comes down and the vault breaks. Stone falls where dust
 *       sifts down, faster and faster, leaving rubble that clears after a while.</li>
 * </ol>
 * Soul bolts (aimed, telegraphed lines) run through all three. Hollow-path casters hit the King harder
 * and take corruption for it. {@link HollowThrone} seals the hall, ticks this fight and opens the way out.
 */
public final class HollowKingFight extends ArenaBossFight {
    public static final String COURT = "court", DRAIN = "drain", COLLAPSE = "collapse";
    public static final List<String> PHASES = List.of(COURT, DRAIN, COLLAPSE);
    static final float MAX_HEALTH = 900, DRAIN_AT = .65F, COLLAPSE_AT = .3F;
    static final double SCALE = 2.2, SEAT_FORWARD = .1;
    /** The King while he waits on the throne: nothing can hurt him yet. */
    static final String SEATED_TAG = "agartha_seated_king";

    /** Ticks before the King is off the throne and can be hurt. */
    static final int RISE = 80;
    // The Court.
    static final int SUMMON_CYCLE = 160, SUMMON_TELEGRAPH = 60, MAX_GUARDS = 4, LIGHT_LEVEL = 10;
    static final int WAVES_PER_OPENING = 2, OPENING_TICKS = 120;
    static final double CIRCLE_RADIUS = 1.5, LIGHT_REACH = 3;
    static final float GUARD_HEALTH = 24;
    /** Soul circles on the nave floor (template x, z), clear of the pillar bases. */
    static final int[][] CIRCLES = {{14, 15}, {14, 22}, {7, 17}, {21, 17}, {7, 22}, {21, 22}};
    // Soul bolts.
    static final int COURT_BOLT_TELEGRAPH = 14, BOLT_TELEGRAPH = 25, CLEAVE_TELEGRAPH = 30;
    static final int CLOSE_TICKS = 40;
    static final double CLOSE_RANGE = 5;
    static final double BOLT_WIDTH = 1.1, BOLT_OVERSHOOT = 3;
    static final float BOLT_DAMAGE = 6;
    // The Drain.
    static final int DRAIN_EVERY = 20, POOLS = 3;
    static final double POOL_RADIUS = 2.5, POOL_SPEED = .045;
    /** Each second outside the pools: Vril and health; the wound doubles once the Vril is gone. */
    static final float VRIL_DRAIN = 4, DRAIN_WOUND = 2.5F, EMPTY_DRAIN_WOUND = 5;
    // The Collapse.
    static final int COLLAPSE_BOLT_TELEGRAPH = 16, COLLAPSE_CLEAVE_TELEGRAPH = 22, COLLAPSE_COOLDOWN = 24;
    static final int FALL_TELEGRAPH = 14, FIRST_GAP = 32, LAST_GAP = 20, RUBBLE_TICKS = 240;
    static final double FALL_RADIUS = 1.6;
    static final float FALL_DAMAGE = 8;
    static final Block RUBBLE = Blocks.COBBLED_DEEPSLATE;
    // Hollow casters.
    static final float HOLLOW_BONUS = 1.25F, HOLLOW_CORRUPTION = .01F;
    /** Nave bounds (template x, z) for pools and falling stone. */
    static final int NAVE_MIN_X = 3, NAVE_MAX_X = 25, NAVE_MIN_Z = 13, NAVE_MAX_Z = 26;

    private final Function<BlockPos, BlockPos> world;
    private final BoundingBox room;
    private final @Nullable BoundingBox shaft;
    private final int feetY;
    private final @Nullable HollowKing seated;

    // The Court.
    private boolean courtAnnounced;
    private int summonTimer, summoning, waves, opening;
    private final List<int[]> circles = new ArrayList<>();
    private final List<Boolean> scattered = new ArrayList<>();
    private final List<Integer> marks = new ArrayList<>();
    // Soul bolts.
    static final double CLEAVE_RADIUS = 6, FORK_ANGLE = Math.PI / 6;
    private Action attack = Action.BOLT;
    private int casts, recovery;
    private final Map<ServerPlayer, Integer> closeTicks = new HashMap<>();
    private int boltTimer = 70, boltTelegraph;
    /** Where he stands or hovers, and the ticks he has to get there before he strikes again. */
    private double[] home;
    static final int ARRIVE = 40;
    private double boltX, boltZ;
    // The Drain.
    private final double[][] pools = new double[POOLS][4]; // x, z, target x, target z (world)
    // The Collapse.
    private int fallTimer, falls, fallTelegraph;
    private final List<double[]> fallAt = new ArrayList<>();
    private final List<long[]> rubble = new ArrayList<>(); // packed pos, tick to clear

    /**
     * @param world maps a throne template position to the world (the throne may be rotated)
     * @param room the throne module's box
     * @param shaft the return shaft's box, which cuts into the hall and does not count as the arena
     * @param seated the King waiting on the throne ({@link #seat}), who gets up to fight; null spawns him there
     */
    public HollowKingFight(ServerLevel level, Function<BlockPos, BlockPos> world, BoundingBox room, @Nullable BoundingBox shaft,
            @Nullable HollowKing seated) {
        super(level, "The Hollow King", BossEvent.BossBarColor.PURPLE, COURT);
        this.world = world;
        this.room = room;
        this.shaft = shaft;
        this.feetY = room.minY() + 1;
        this.seated = seated;
    }

    // ---- Pure rules (tests) ----

    static float phaseFloor(String phase) {
        return switch (phase) { case COURT -> MAX_HEALTH * DRAIN_AT; case DRAIN -> MAX_HEALTH * COLLAPSE_AT; default -> 0; };
    }

    static String nextPhase(String phase, float health) {
        if (COURT.equals(phase) && health <= phaseFloor(COURT) + .01F) return DRAIN;
        if (DRAIN.equals(phase) && health <= phaseFloor(DRAIN) + .01F) return COLLAPSE;
        return "";
    }

    /** Health at the start of a phase, for a debug jump. */
    public static float phaseHealth(String phase) {
        return switch (phase) { case DRAIN -> MAX_HEALTH * DRAIN_AT; case COLLAPSE -> MAX_HEALTH * COLLAPSE_AT; default -> MAX_HEALTH; };
    }

    /** One pulse of the Drain on someone outside the pools: {new Vril, damage}. It takes both; an empty well wounds deeper. */
    static float[] drain(float vril) {
        if (vril > 0) return new float[]{Math.max(0, vril - VRIL_DRAIN), DRAIN_WOUND};
        return new float[]{0, EMPTY_DRAIN_WOUND};
    }

    /** Ticks from a stone landing to the next warning. */
    static int fallGap(int falls) { return Math.max(LAST_GAP, FIRST_GAP - 2 * falls); }

    /** How many stones fall at once: one per player, plus two strays. */
    static int stones(int players) { return players + 2; }

    /** A hit from a caster: Hollow-path casters hit harder. */
    static float hollowHit(float amount, boolean hollow) { return hollow ? amount * HOLLOW_BONUS : amount; }

    /** Whether a held item is bright enough to scatter a summoning. */
    static boolean bright(int lightEmission) { return lightEmission >= LIGHT_LEVEL; }

    static boolean inPool(double x, double z, double[][] pools) {
        for (double[] pool : pools) if (Math.hypot(x - pool[0], z - pool[1]) <= POOL_RADIUS) return true;
        return false;
    }

    // ---- Positions ----

    /** The centre of a template block, in the world. */
    private double[] at(double x, int y, double z) { return at(world, x, y, z); }

    private static double[] at(Function<BlockPos, BlockPos> world, double x, int y, double z) {
        BlockPos pos = world.apply(new BlockPos((int) Math.floor(x), y, (int) Math.floor(z)));
        return new double[]{pos.getX() + (x - Math.floor(x)), pos.getY(), pos.getZ() + (z - Math.floor(z))};
    }

    private double[] naveSpot() {
        return at(NAVE_MIN_X + random.nextInt(NAVE_MAX_X - NAVE_MIN_X + 1) + .5, 1,
                NAVE_MIN_Z + random.nextInt(NAVE_MAX_Z - NAVE_MIN_Z + 1) + .5);
    }

    // ---- Fight ----

    @Override protected boolean inArena(Entity entity) {
        BlockPos pos = entity.blockPosition();
        if (shaft != null && shaft.isInside(pos)) return false;
        return pos.getX() > room.minX() && pos.getX() < room.maxX() && pos.getZ() > room.minZ() && pos.getZ() < room.maxZ()
                && pos.getY() >= room.minY() && pos.getY() <= room.maxY();
    }

    @Override protected Mob createBoss() {
        HollowKing mob = seated != null ? seated : seat(level, world);
        if (mob == null) return null;
        mob.removeTag(SEATED_TAG);
        health(mob, MAX_HEALTH);
        mob.animate(Action.RISE);
        return mob;
    }

    /** The King as he waits on his throne before the fight, not yet added to the level. */
    static @Nullable HollowKing seat(ServerLevel level, Function<BlockPos, BlockPos> world) {
        HollowKing mob = AgarthaEntities.HOLLOW_KING.get().create(level, EntitySpawnReason.EVENT);
        if (mob == null) return null;
        scale(mob, SCALE);
        mob.addTag(BOSS_TAG);
        mob.addTag(SEATED_TAG);
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.setSilent(true);
        mob.setPersistenceRequired();
        mob.setCustomName(Component.literal("The Hollow King"));
        mob.animate(Action.SIT);
        place(mob, world);
        return mob;
    }

    /** Puts the King squarely on the seat, looking down the nave. */
    static void place(HollowKing mob, Function<BlockPos, BlockPos> world) {
        double[] seat = seatSpot(world);
        float yaw = facing(world);
        mob.snapTo(seat[0], seat[1], seat[2], yaw, 0);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
    }

    /** Where he sits: the middle of the seat, a little forward of the throne's back, however the hall is turned. */
    private static double[] seatSpot(Function<BlockPos, BlockPos> world) {
        double[] seat = at(world, 14.5, 6, 7.5), nave = at(world, 14.5, 6, 20.5);
        for (int axis : new int[]{0, 2}) seat[axis] += (nave[axis] - seat[axis]) / 13 * SEAT_FORWARD;
        return seat;
    }

    private double[] seatSpot() { return seatSpot(world); }

    /** The yaw that looks from the throne down the nave. */
    private static float facing(Function<BlockPos, BlockPos> world) {
        double[] seat = at(world, 14.5, 6, 7.5), nave = at(world, 14.5, 6, 20.5);
        return (float) Math.toDegrees(Math.atan2(-(nave[0] - seat[0]), nave[2] - seat[2]));
    }

    private float facing() { return facing(world); }

    @Override protected boolean vulnerable() {
        return switch (phase) {
            case COURT -> age >= RISE && (opening > 0 || guards().isEmpty());
            default -> true;
        };
    }

    @Override protected float floor() { return phaseFloor(phase); }

    @Override protected String next() { return nextPhase(phase, boss.getHealth()); }

    @Override protected float landed(ServerPlayer attacker, float amount) {
        VrilData data = Spells.data(attacker);
        boolean hollow = data.active(VrilPath.HOLLOW);
        if (hollow) {
            data.addCorruption(HOLLOW_CORRUPTION);
            Spells.sync(attacker);
        }
        return hollowHit(amount, hollow);
    }

    @Override protected void enter(String phase) {
        casts = recovery = 0;
        closeTicks.clear();
        waves = opening = 0;
        summonTimer = SUMMON_CYCLE - SUMMON_TELEGRAPH;
        circles.clear();
        scattered.clear();
        marks.clear();
        bar.setColor(BossEvent.BossBarColor.PURPLE);
        summoning = 0; boltTelegraph = 0; fallTelegraph = 0; falls = 0; fallAt.clear();
        bar.setName(BossPhaseMusic.title(phase, "The Hollow King — " + switch (phase) {
            case DRAIN -> "The Drain"; case COLLAPSE -> "The Collapse"; default -> "The Court"; }));
        switch (phase) {
            case DRAIN -> {
                double[] over = at(14.5, 5, 18.5);
                home = over;
                boltTimer = Math.max(boltTimer, ARRIVE);
                for (int i = 0; i < POOLS; i++) {
                    double[] spot = naveSpot(), target = naveSpot();
                    pools[i] = new double[]{spot[0], spot[2], target[0], target[2]};
                }
                sound(over[0], over[1], over[2], AgarthaSounds.cue("entity.hollow_king.lights_out"), 2F, 1F);
                say("story.agartha.king.drain");
            }
            case COLLAPSE -> {
                double[] down = at(14.5, 1, 18.5);
                home = down;
                boltTimer = COLLAPSE_COOLDOWN;
                fallTimer = LAST_GAP;
                sound(down[0], down[1], down[2], AgarthaSounds.cue("entity.hollow_king.fall"), 2F, 1F);
                say("story.agartha.king.vault");
            }
            default -> {
                if (age == 0) {
                    double[] seat = seatSpot();
                    sound(seat[0], seat[1], seat[2], AgarthaSounds.cue("entity.hollow_king.rage"), 1.5F, 1F);
                    sound(seat[0], seat[1], seat[2], AgarthaSounds.cue("block.hollow_throne.bell"), 1.5F, 1F);
                    say("story.agartha.king.year");
                } else {
                    double[] front = at(14.5, 4, 8.5);
                    home = front;
                    boltTimer = Math.max(boltTimer, ARRIVE);
                }
            }
        }
    }

    @Override protected void waiting() {
        closeTicks.clear();
    }

    @Override protected void act() {
        if (age % 4 == 0) particle(ParticleTypes.SOUL, boss.getX(), boss.getY() + 2.5, boss.getZ(), 1, .8, 1.2, .8, .01);
        if (COURT.equals(phase) && age < RISE) { rise(); return; }
        // Over the nave he drifts up and down; on his feet he stands.
        double bob = DRAIN.equals(phase) ? Math.sin(level.getGameTime() * .06) * .3 : 0;
        settle(home[0], home[1] + bob, home[2], .6);
        // An aimed blow keeps its direction.
        if (!COLLAPSE.equals(phase) && boltTelegraph == 0 && recovery == 0) watchNearest();
        if (recovery > 0) recovery--;
        bolts();
        switch (phase) {
            case DRAIN -> drain();
            case COLLAPSE -> {
                // Track the player even during recovery. The marked attack stays locked.
                watchNearest();
                collapse();
            }
            default -> court();
        }
        Action pose = boltTelegraph > 0 ? attack
                : recovery > 0 ? (attack == Action.CLEAVE ? Action.SWEEP : Action.STRIKE)
                : summoning > 0 ? Action.SUMMON : fallTelegraph > 0 ? Action.QUAKE
                : DRAIN.equals(phase) ? Action.SIPHON : Action.WATCH;
        ((HollowKing) boss).animate(pose);
        clearRubble(false);
    }

    /** The King lifts off the throne and steps to the front of the dais. */
    private void rise() {
        double[] seat = seatSpot(), front = at(14.5, 4, 8.5);
        double t = Math.min(1, age / (double) RISE);
        double lift = Math.sin(t * Math.PI) * 1.5;
        place(seat[0] + (front[0] - seat[0]) * t, seat[1] + (front[1] - seat[1]) * t + lift, seat[2] + (front[2] - seat[2]) * t);
        boss.setYRot(facing()); boss.setYHeadRot(facing()); boss.setYBodyRot(facing());
        particle(ParticleTypes.SCULK_SOUL, boss.getX(), boss.getY() + 1, boss.getZ(), 2, .6, 1, .6, .02);
        home = front;
        if (age == 25) say("story.agartha.king.above");
        if (age == 50) say("story.agartha.king.sunrise");
        if (age == RISE - 1) sound(boss.getX(), boss.getY(), boss.getZ(), AgarthaSounds.cue("entity.hollow_king.roar"), 2F, 1F);
    }

    // ---- The Court ----

    private List<Mob> guards() {
        return level.getEntitiesOfClass(Mob.class, new AABB(room.minX(), room.minY(), room.minZ(), room.maxX() + 1, room.maxY() + 1, room.maxZ() + 1),
                mob -> mob.isAlive() && mob.entityTags().contains(ADD_TAG));
    }

    private void court() {
        if (opening > 0) {
            if (--opening == 0) bar.setColor(BossEvent.BossBarColor.PURPLE);
            return;
        }
        if (summoning > 0) {
            summoning--;
            for (int i = 0; i < circles.size(); i++) {
                if (scattered.get(i)) continue;
                double[] c = at(circles.get(i)[0] + .5, 1, circles.get(i)[1] + .5);
                if (summoning % 3 == 0) ring(ParticleTypes.SOUL_FIRE_FLAME, c[0], c[1] + .1, c[2], CIRCLE_RADIUS);
                if (summoning % 6 == 0) particle(ParticleTypes.SOUL, c[0], c[1] + .5, c[2], 3, .4, .6, .4, .02);
                if (lightBearer(c[0], c[1], c[2])) {
                    scattered.set(i, true);
                    zones.remove(marks.get(i));
                    particle(ParticleTypes.END_ROD, c[0], c[1] + 1, c[2], 24, .6, .8, .6, .08);
                    sound(c[0], c[1], c[2], AgarthaSounds.cue("entity.hollow_king.quench"), 1F, 1F);
                }
            }
            if (summoning == 0) {
                waves++;
                int alive = guards().size();
                for (int i = 0; i < circles.size(); i++) {
                    if (scattered.get(i) || alive >= MAX_GUARDS) continue;
                    double[] c = at(circles.get(i)[0] + .5, 1, circles.get(i)[1] + .5);
                    if (spawnGuard(c)) alive++;
                }
                circles.clear();
                scattered.clear();
                marks.clear();
            }
            return;
        }
        if (--summonTimer > 0) return;
        // Give the last wave its usual time on the floor, then drop the ward even if guards survive.
        if (waves == WAVES_PER_OPENING) {
            waves = 0;
            opening = OPENING_TICKS;
            bar.setColor(BossEvent.BossBarColor.WHITE);
            sound(boss.getX(), boss.getY(), boss.getZ(), AgarthaSounds.cue("entity.hollow_king.quench"), 2F, 1F);
            return;
        }
        summonTimer = SUMMON_CYCLE;
        int count = Math.min(CIRCLES.length, participants.size() > 1 ? 3 : 2);
        List<int[]> order = new ArrayList<>(List.of(CIRCLES));
        for (int i = 0; i < count; i++) {
            circles.add(order.remove(random.nextInt(order.size())));
            scattered.add(false);
            double[] c = at(circles.get(i)[0] + .5, 1, circles.get(i)[1] + .5);
            marks.add(zones.mark(DangerZone.disc(DangerZone.Kind.SUMMON, c[0], c[1], c[2], CIRCLE_RADIUS, SUMMON_TELEGRAPH)));
        }
        summoning = SUMMON_TELEGRAPH;
        sound(boss.getX(), boss.getY(), boss.getZ(), AgarthaSounds.cue("entity.hollow_king.summon"), 2F, 1F);
        if (!courtAnnounced) {
            say("story.agartha.king.court");
            courtAnnounced = true;
        }
    }

    /** A participant at the circle with a bright light in hand. */
    private boolean lightBearer(double x, double y, double z) {
        for (ServerPlayer p : participants) {
            if (Math.hypot(p.getX() - x, p.getZ() - z) > LIGHT_REACH || Math.abs(p.getY() - y) > 3) continue;
            if (bright(p.getMainHandItem()) || bright(p.getOffhandItem())) return true;
        }
        return false;
    }

    private static boolean bright(ItemStack stack) {
        return stack.getItem() instanceof BlockItem block && bright(block.getBlock().defaultBlockState().getLightEmission());
    }

    private boolean spawnGuard(double[] at) {
        Mob mob = AgarthaEntities.HOLLOWED.get().create(level, EntitySpawnReason.EVENT);
        if (mob == null) return false;
        mob.addTag(ADD_TAG);
        mob.setPersistenceRequired();
        addHealth(mob, GUARD_HEALTH);
        mob.snapTo(at[0], at[1], at[2], random.nextFloat() * 360, 0);
        ServerPlayer target = randomParticipant();
        if (target != null) mob.setTarget(target);
        if (!level.addFreshEntity(mob)) return false;
        particle(ParticleTypes.SCULK_SOUL, at[0], at[1] + 1, at[2], 16, .4, .8, .4, .04);
        sound(at[0], at[1], at[2], AgarthaSounds.cue("entity.hollow_king.guard"), 1F, 1F);
        return true;
    }

    // ---- Soul bolts ----

    static Action chooseAttack(String phase, int cast, double distance) {
        if (!DRAIN.equals(phase) && distance < CLEAVE_RADIUS && cast % 2 == 1) return Action.CLEAVE;
        if (COLLAPSE.equals(phase) || (DRAIN.equals(phase) && cast % 2 == 1)) return Action.FORK;
        return Action.BOLT;
    }

    static boolean cleaves(double x, double z, double dx, double dz) {
        return x*x + z*z <= CLEAVE_RADIUS*CLEAVE_RADIUS && x*dx + z*dz >= 0;
    }

    // Follow the three stairs up to the throne, and any rubble on the nave floor.
    private void trace(ParticleOptions type, double x, double z, double endX, double endZ) {
        int steps = Math.max(1, (int)Math.ceil(Math.hypot(endX-x,endZ-z)/.8));
        for (int i=0; i<=steps; i++) {
            double t = (double)i/steps;
            double px = x+(endX-x)*t, pz = z+(endZ-z)*t;
            int y = feetY;
            while (y < feetY+3 && !level.getBlockState(BlockPos.containing(px,y,pz)).isAir()) y++;
            particle(type, px,y+.18,pz,1,0,0,0,0);
        }
    }

    /** Track each player separately so taking turns near the King cannot trigger a slash. */
    private @Nullable ServerPlayer closeTarget() {
        if (DRAIN.equals(phase) || (boltTelegraph > 0 && attack == Action.CLEAVE)) return null;
        closeTicks.keySet().retainAll(participants);
        ServerPlayer target = null;
        for (ServerPlayer player : participants) {
            if (player.distanceToSqr(boss) > CLOSE_RANGE * CLOSE_RANGE) {
                closeTicks.remove(player);
            } else if (closeTicks.merge(player, 1, Integer::sum) >= CLOSE_TICKS && target == null) {
                target = player;
            }
        }
        return target;
    }

    private void bolts() {
        double sx = boss.getX(), sy = boss.getY() + boss.getBbHeight() * .7, sz = boss.getZ();
        ServerPlayer close = closeTarget();
        if (boltTelegraph == 0) {
            if (--boltTimer > 0 && (close == null || recovery > 0)) return;
            ServerPlayer target = close != null ? close : randomParticipant();
            if (target == null) return;
            boltTimer = switch (phase) { case DRAIN -> 60; case COLLAPSE -> COLLAPSE_COOLDOWN; default -> 70; };
            boltX = target.getX();
            boltZ = target.getZ();
            double distance = Math.hypot(boltX-sx, boltZ-sz);
            if (distance < .01) boltZ = sz + .01;
            attack = close != null ? Action.CLEAVE : chooseAttack(phase, casts, distance);
            casts++;
            if (attack == Action.CLEAVE) closeTicks.clear();
            if (!COLLAPSE.equals(phase)) face(boltX, boltZ);
            boltTelegraph = telegraph(phase, attack);
            for (DangerZone zone : zones(attack, sx, feetY, sz, boltX, boltZ, boltTelegraph)) zones.mark(zone);
            sound(sx, sy, sz, attack == Action.CLEAVE ? AgarthaSounds.cue("entity.hollow_king.cleave_warn")
                    : AgarthaSounds.cue("entity.hollow_king.cast_warn"), 1.2F, 1F);
        } else boltTelegraph--;
        boolean release = boltTelegraph == 0;
        if (!release && boltTelegraph != telegraph(phase, attack) && boltTelegraph % 4 != 0) return;
        double angle = Math.atan2(boltZ-sz, boltX-sx);
        double reach = Math.hypot(boltX-sx, boltZ-sz) + BOLT_OVERSHOOT;
        var flame = release ? ParticleTypes.SCULK_SOUL : ParticleTypes.SOUL_FIRE_FLAME;
        if (attack == Action.CLEAVE) {
            for (int i = -12; i <= 12; i++) {
                double a = angle + i*Math.PI/24;
                double x = sx + CLEAVE_RADIUS*Math.cos(a), z = sz + CLEAVE_RADIUS*Math.sin(a);
                if (i % 6 == 0 || release) trace(flame, sx, sz, x, z);
                else trace(flame, x, z, x, z);
            }
        } else {
            int spread = attack == Action.FORK ? 1 : 0;
            for (int i = -spread; i <= spread; i++) {
                double dx = Math.cos(angle+i*FORK_ANGLE), dz = Math.sin(angle+i*FORK_ANGLE);
                for (int edge : new int[]{-1,1}) {
                    double x = sx - edge*dz*BOLT_WIDTH, z = sz + edge*dx*BOLT_WIDTH;
                    trace(flame, x, z, x+dx*reach, z+dz*reach);
                }
                line(flame, sx, sy, sz, sx+dx*reach, feetY+1, sz+dz*reach, release ? .35 : 1.4);
            }
        }
        if (!release) return;
        recovery = 12;
        sound(sx, sy, sz, attack == Action.CLEAVE ? AgarthaSounds.cue("entity.hollow_king.cleave")
                : AgarthaSounds.cue("entity.hollow_king.cast"), 2F, 1F);
        for (ServerPlayer p : List.copyOf(participants)) {
            if (p.getY() >= feetY+6) continue;
            if (hits(attack, p.getX()-sx, p.getZ()-sz, angle, reach))
                hurt(p, attack == Action.CLEAVE ? 8F : BOLT_DAMAGE);
        }
    }

    static int telegraph(String phase, Action attack) {
        if (COLLAPSE.equals(phase)) {
            return attack == Action.CLEAVE ? COLLAPSE_CLEAVE_TELEGRAPH : COLLAPSE_BOLT_TELEGRAPH;
        }
        if (attack == Action.CLEAVE) return CLEAVE_TELEGRAPH;
        return COURT.equals(phase) ? COURT_BOLT_TELEGRAPH : BOLT_TELEGRAPH;
    }

    /** The floor an attack from (sx, sz) at this target strikes ({@link #hits}), as the players see it marked. */
    static List<DangerZone> zones(Action attack, double sx, double y, double sz, double targetX, double targetZ, int ticks) {
        double angle = Math.atan2(targetZ - sz, targetX - sx), reach = Math.hypot(targetX - sx, targetZ - sz) + BOLT_OVERSHOOT;
        if (attack == Action.CLEAVE)
            return List.of(DangerZone.sector(DangerZone.Kind.DANGER, sx, y, sz, 0, CLEAVE_RADIUS, angle, Math.PI / 2, ticks));
        List<DangerZone> out = new ArrayList<>();
        int spread = attack == Action.FORK ? 1 : 0;
        for (int i = -spread; i <= spread; i++)
            out.add(DangerZone.lane(DangerZone.Kind.DANGER, sx, y, sz, angle + i * FORK_ANGLE, reach, BOLT_WIDTH, ticks));
        return out;
    }

    static boolean hits(Action attack, double x, double z, double angle, double reach) {
        if (attack == Action.CLEAVE) return cleaves(x,z,Math.cos(angle),Math.sin(angle));
        int spread = attack == Action.FORK ? 1 : 0;
        for (int i = -spread; i <= spread; i++) {
            double a = angle + i*FORK_ANGLE;
            if (segmentDistance(x,z,0,0,Math.cos(a),Math.sin(a),reach) <= BOLT_WIDTH) return true;
        }
        return false;
    }

    // ---- The Drain ----

    private void drain() {
        for (int i = 0; i < POOLS; i++) {
            double[] pool = pools[i];
            double dx = pool[2] - pool[0], dz = pool[3] - pool[1], d = Math.hypot(dx, dz);
            if (d < .3) {
                double[] target = naveSpot();
                pool[2] = target[0];
                pool[3] = target[2];
            } else {
                pool[0] += dx / d * POOL_SPEED;
                pool[1] += dz / d * POOL_SPEED;
            }
            if (age % 4 == 0) {
                ring(ParticleTypes.END_ROD, pool[0], feetY + .15, pool[1], POOL_RADIUS);
                zones.set(i, DangerZone.disc(DangerZone.Kind.SAFE, pool[0], feetY, pool[1], POOL_RADIUS, 0).holding(8));
            }
            if (age % 8 == 0) particle(ParticleTypes.GLOW, pool[0], feetY + .6, pool[1], 3, 1, .3, 1, 0);
        }
        if (age % DRAIN_EVERY != 0) return;
        for (ServerPlayer p : participants) {
            if (inPool(p.getX(), p.getZ(), pools)) continue;
            VrilData data = Spells.data(p);
            float[] pulse = drain(data.vril());
            if (pulse[0] != data.vril()) {
                data.setVril(pulse[0]);
                Spells.sync(p);
            }
            if (pulse[1] > 0) hurtMagic(p, pulse[1]);
            line(ParticleTypes.SCULK_SOUL, p.getX(), p.getY() + 1, p.getZ(), boss.getX(), boss.getY() + 1.5, boss.getZ(), 1.2);
        }
    }

    // ---- The Collapse ----

    @Override protected void turn(double x, double z) {
        if (COLLAPSE.equals(phase)) face(x, z);
        else super.turn(x, z);
    }

    private void collapse() {
        if (fallTelegraph > 0) {
            fallTelegraph--;
            BlockParticleOption dust = new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.DEEPSLATE.defaultBlockState());
            for (double[] f : fallAt) {
                if (fallTelegraph % 2 == 0) particle(dust, f[0], feetY + 8, f[1], 4, .6, .5, .6, 0);
                if (fallTelegraph % 4 == 0) ring(ParticleTypes.SMOKE, f[0], feetY + .1, f[1], FALL_RADIUS);
            }
            if (fallTelegraph > 0) return;
            for (double[] f : fallAt) land(f[0], f[1]);
            fallAt.clear();
            return;
        }
        if (--fallTimer > 0) return;
        fallTimer = fallGap(++falls);
        for (ServerPlayer p : participants) fallAt.add(new double[]{p.getX(), p.getZ()});
        for (int i = fallAt.size(); i < stones(participants.size()); i++) {
            double[] spot = naveSpot();
            fallAt.add(new double[]{spot[0], spot[2]});
        }
        fallTelegraph = FALL_TELEGRAPH;
        for (double[] f : fallAt) zones.mark(DangerZone.disc(DangerZone.Kind.DANGER, f[0], feetY, f[1], FALL_RADIUS, FALL_TELEGRAPH));
        sound(boss.getX(), feetY + 8, boss.getZ(), AgarthaSounds.cue("entity.hollow_king.collapse_warn"), 1.5F, 1F);
    }

    private void land(double x, double z) {
        particle(ParticleTypes.EXPLOSION, x, feetY + .5, z, 1, 0, 0, 0, 0);
        particle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE.defaultBlockState()), x, feetY + .5, z, 30, .8, .3, .8, .1);
        sound(x, feetY, z, AgarthaSounds.cue("entity.hollow_king.rubble"), 1.2F, 1F);
        for (ServerPlayer p : participants)
            if (Math.hypot(p.getX() - x, p.getZ() - z) <= FALL_RADIUS && p.getY() < feetY + 3) hurt(p, FALL_DAMAGE);
        BlockPos at = BlockPos.containing(x, feetY, z);
        if (random.nextFloat() < .5F || !inArena(boss) || !level.getBlockState(at).isAir()) return;
        AABB space = new AABB(at);
        if (!level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, space.inflate(.3)).isEmpty()) return;
        if (shaft != null && shaft.inflatedBy(1).isInside(at)) return;
        level.setBlock(at, RUBBLE.defaultBlockState(), Block.UPDATE_ALL);
        rubble.add(new long[]{at.asLong(), level.getGameTime() + RUBBLE_TICKS});
    }

    /** Clears rubble whose time is up (all of it with {@code all}). */
    private void clearRubble(boolean all) {
        long now = level.getGameTime();
        rubble.removeIf(r -> {
            if (!all && r[1] > now) return false;
            BlockPos pos = BlockPos.of(r[0]);
            if (level.getBlockState(pos).is(RUBBLE)) {
                level.levelEvent(2001, pos, Block.getId(RUBBLE.defaultBlockState()));
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
            return true;
        });
    }

    @Override protected void finish(boolean victory) {
        clearRubble(true);
        for (Mob guard : guards()) guard.discard();
        if (victory && boss != null) {
            particle(ParticleTypes.SCULK_SOUL, boss.getX(), boss.getY() + 2, boss.getZ(), 60, 1, 2, 1, .08);
            sound(boss.getX(), boss.getY(), boss.getZ(), AgarthaSounds.cue("entity.hollow_king.defeat"), .65F, 1F);
        }
    }

    /** After a lost session: rubble left on the nave floor. Only the fight places this block there. */
    public static void restore(ServerLevel level, Function<BlockPos, BlockPos> world) {
        for (int x = NAVE_MIN_X - 2; x <= NAVE_MAX_X + 2; x++)
            for (int z = NAVE_MIN_Z - 2; z <= NAVE_MAX_Z + 1; z++) {
                BlockPos pos = world.apply(new BlockPos(x, 1, z));
                if (level.getBlockState(pos).is(RUBBLE)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
    }

    /** Where the boss stands (for rewards). */
    public BlockPos rewardSpot() {
        double[] front = at(14.5, 1, 14.5);
        return BlockPos.containing(front[0], front[1], front[2]);
    }
}
