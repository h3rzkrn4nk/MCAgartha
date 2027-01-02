package dev.agartha.boss;

import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.registry.AgarthaParticles;
import dev.agartha.registry.AgarthaSounds;
import dev.agartha.world.puzzle.SunOpticBlock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Sunwarden, in the Sun Temple's dome (radius 10; see generate_sun_temple.py: centre (39, 20), walking
 * level 6). Three phases:
 * <ol>
 *   <li><b>Blade of Noon</b> (100–60%): the ward stays open through the charge and for half a second after impact.</li>
 *   <li><b>The Mirror Court</b> (60–30%): warded. Mirrors rise and the oculus lights one; light from that
 *       mirror glances off the ward, so it must be turned through a second mirror into the Sunwarden. That
 *       breaks the ward and stuns it. Two attacks lead into Noon Glare, which burns anyone outside a pillar's shadow.</li>
 *   <li><b>Overcharge</b> (30–0%): warded at the centre, it burns three to eight shifting patterns in succession. Three patterns
 *       that catch nobody expose it for a moment.</li>
 * </ol>
 * The temple's trial ({@code SunTempleTrial}) seals the dome, ticks this fight and raises the stair on victory.
 */
public final class SunwardenFight extends ArenaBossFight {
    public static final String BLADE = "blade_of_noon", MIRRORS = "mirror_court", OVERCHARGE = "overcharge";
    public static final List<String> PHASES = List.of(BLADE, MIRRORS, OVERCHARGE);
    static final float MAX_HEALTH = 800, MIRROR_AT = .6F, OVERCHARGE_AT = .3F;
    /** Template positions (temple coordinates). */
    static final int CX = 39, F = 6, AZ = 20, RADIUS = 10;
    static final int[][] MIRROR_SPOTS = {{4, 4}, {-4, 4}, {-4, -4}, {4, -4}};
    /** Shade pillars east, west and south (the balcony stair rises in the north). */
    static final int[][] PILLAR_SPOTS = {{7, 0}, {-7, 0}, {0, 7}};
    static final int PILLAR_HEIGHT = 4;
    static final Block PILLAR = Blocks.CHISELED_SANDSTONE;

    // Blade of Noon.
    static final int BLADE_RECOVERY = 10;
    static final int ATTACK_CYCLE = 32, SPEAR_TELEGRAPH = 10, FLARE_TELEGRAPH = 18;
    static final double SPEAR_WIDTH = 1.2, FLARE_RADIUS = 3.5;
    static final float SPEAR_DAMAGE = 9, FLARE_DAMAGE = 8, BLADE_DAMAGE_BONUS = 2;
    // Mirror Court.
    static final int STUN_TICKS = 80, GLARE_CYCLE = 112, GLARE_TELEGRAPH = 32;
    static final int COURT_FIRST_ATTACK = 20, COURT_SECOND_ATTACK = 50;
    static final double MIRROR_REACH = .6, WARD_RADIUS = 1.3, SHADE = .8;
    static final float GLARE_DAMAGE = 6, STUNNED_BONUS = 1.5F;
    // Overcharge.
    static final int EXPOSED_TICKS = 70, PATTERN_GAP = 10;
    static final int RAYS_TELEGRAPH = 14, HALF_TELEGRAPH = 26, OUTER_TELEGRAPH = 22, INNER_TELEGRAPH = 23;
    static final float PATTERN_DAMAGE = 7;
    private static final int PATTERN_SLOT = 0;

    private final Function<BlockPos, BlockPos> world;
    private final BlockPos centre;
    private final double cx, cz;
    private final int floorY;

    private int attacks, telegraph, bladeOpenUntil;
    private String attack = "";
    private double aimX, aimZ;
    private int sunlit = -1, stun, glare;
    static final int REQUIRED_DODGES = 3;
    private int dodged;
    private int pattern = -1, patternTimer, patternsLeft, exposed, lastPattern = -1, previousPattern = -1, patternHalf;
    private final List<BlockPos> placed = new ArrayList<>();

    /** @param world maps a temple template position to the world (the temple may be rotated) */
    public SunwardenFight(ServerLevel level, Function<BlockPos, BlockPos> world) {
        super(level, "Sunwarden", BossEvent.BossBarColor.YELLOW, BLADE);
        this.world = world;
        this.centre = world.apply(new BlockPos(CX, F, AZ));
        this.cx = centre.getX() + .5;
        this.cz = centre.getZ() + .5;
        this.floorY = centre.getY();
        this.grace = 40;
    }

    // ---- Pure rules (tests) ----

    static float phaseFloor(String phase) {
        return switch (phase) { case BLADE -> MAX_HEALTH * MIRROR_AT; case MIRRORS -> MAX_HEALTH * OVERCHARGE_AT; default -> 0; };
    }

    static String nextPhase(String phase, float health) {
        if (BLADE.equals(phase) && health <= phaseFloor(BLADE) + .01F) return MIRRORS;
        if (MIRRORS.equals(phase) && health <= phaseFloor(MIRRORS) + .01F) return OVERCHARGE;
        return "";
    }

    /** Health at the start of a phase, for a debug jump. */
    public static float phaseHealth(String phase) {
        return switch (phase) { case MIRRORS -> MAX_HEALTH * MIRROR_AT; case OVERCHARGE -> MAX_HEALTH * OVERCHARGE_AT; default -> MAX_HEALTH; };
    }

    /** A sidestep clears a ray. Crossing the inner circle from its centre takes the longest. */
    static int patternTelegraph(int pattern) {
        return switch (pattern) {
            case 0, 1 -> RAYS_TELEGRAPH;
            case 2 -> HALF_TELEGRAPH;
            case 3 -> OUTER_TELEGRAPH;
            default -> INNER_TELEGRAPH;
        };
    }

    /**
     * Whether a pattern burns a point at this offset from the centre. The floor's rays are 24 sectors of
     * 15 degrees. Every pattern leaves somewhere to stand.
     */
    static boolean burns(int pattern, int half, double dx, double dz) {
        double r = Math.hypot(dx, dz);
        int sector = Math.floorMod((int) Math.floor(Math.toDegrees(Math.atan2(dz, dx)) / 15), 24);
        return switch (pattern) {
            case 0 -> r > 2 && sector % 2 == 0;
            case 1 -> r > 2 && sector % 2 == 1;
            case 2 -> Math.floorMod(sector - half, 24) < 12;
            case 3 -> r > 5;
            default -> r <= 5;
        };
    }
    static final int PATTERNS = 5;

    /** The floor a pattern burns ({@link #burns}), as the players see it marked. */
    static DangerZone patternZone(int pattern, int half, double x, double y, double z, int ticks) {
        double edge = RADIUS - .4, sector = Math.PI / 12;
        return switch (pattern) {
            case 0 -> DangerZone.rays(x, y, z, 2, edge, 0, 12, ticks);
            case 1 -> DangerZone.rays(x, y, z, 2, edge, sector, 12, ticks);
            case 2 -> DangerZone.sector(DangerZone.Kind.DANGER, x, y, z, 0, edge, half * sector + Math.PI / 2, Math.PI / 2, ticks);
            case 3 -> DangerZone.ring(DangerZone.Kind.DANGER, x, y, z, 5, edge, ticks);
            default -> DangerZone.disc(DangerZone.Kind.DANGER, x, y, z, 5, ticks);
        };
    }

    /** The shade behind a pillar from a glare at (sx, sz) ({@link #shaded}). */
    static DangerZone shadeZone(double sx, double y, double sz, double px, double pz, int ticks) {
        double distance = Math.hypot(px - sx, pz - sz);
        return DangerZone.sector(DangerZone.Kind.SAFE, sx, y, sz, distance + .5, RADIUS - .4, Math.atan2(pz - sz, px - sx),
                Math.asin(Math.min(1, SHADE / distance)), ticks);
    }

    /** Whether a pillar at (px, pz) shades (x, z) from a glare at (sx, sz). */
    static boolean shaded(double sx, double sz, double x, double z, double px, double pz) {
        double dx = x - sx, dz = z - sz, length = Math.hypot(dx, dz);
        if (length < .01) return false;
        double ux = dx / length, uz = dz / length, along = (px - sx) * ux + (pz - sz) * uz;
        if (along <= 0 || along >= length) return false;
        return segmentDistance(px, pz, sx, sz, ux, uz, length) <= SHADE;
    }

    // ---- Fight ----

    @Override protected boolean inArena(Entity entity) {
        double y = entity.getY() - floorY;
        return Math.hypot(entity.getX() - cx, entity.getZ() - cz) < RADIUS - .3 && y > -2 && y < 16;
    }

    @Override protected Mob createBoss() {
        Mob mob = EntityType.BLAZE.create(level, EntitySpawnReason.EVENT);
        if (mob == null) return null;
        mob.setCustomName(Component.literal("Sunwarden"));
        health(mob, MAX_HEALTH);
        scale(mob, 1.8);
        mob.setNoGravity(true);
        BossPose.IDLE.apply(mob);
        mob.setPos(cx, floorY + 1, cz);
        home(cx, 1, cz);
        return mob;
    }

    @Override protected boolean vulnerable() {
        return bladeVulnerable(phase, phaseAge, bladeOpenUntil) || stun > 0 || exposed > 0;
    }

    static boolean bladeVulnerable(String phase, int phaseAge, int openUntil) {
        return BLADE.equals(phase) && phaseAge < openUntil;
    }

    @Override protected float floor() { return phaseFloor(phase); }

    @Override protected String next() { return nextPhase(phase, boss.getHealth()); }

    @Override protected float landed(ServerPlayer attacker, float amount) {
        return stun > 0 ? amount * STUNNED_BONUS : amount;
    }

    @Override protected void enter(String phase) {
        bladeOpenUntil = 0;
        attack = ""; telegraph = 0; stun = 0; glare = 0; pattern = -1; exposed = 0; dodged = 0;
        bar.setName(BossPhaseMusic.title(phase, "Sunwarden — " + switch (phase) {
            case MIRRORS -> "Mirror Court"; case OVERCHARGE -> "Overcharge"; default -> "Blade of Noon"; }));
        switch (phase) {
            case MIRRORS -> {
                raiseProps();
                home(cx, 2.5, cz);
                newSunlit();
                sound(cx, floorY + 4, cz, AgarthaSounds.cue("entity.sunwarden.wake"), 2F, 1F);
            }
            case OVERCHARGE -> {
                lastPattern = previousPattern = -1;
                clearProps();
                home(cx, 2, cz);
                patternTimer = PATTERN_GAP;
                sound(cx, floorY + 4, cz, AgarthaSounds.cue("entity.sunwarden.phase"), 2F, 1F);
            }
            default -> home(cx, 1, cz);
        }
    }

    /** Where it hovers, and how high over the floor; it flies there. */
    private double homeX, homeY = 1, homeZ;

    private void home(double x, double height, double z) { homeX = x; homeY = height; homeZ = z; }

    /** It floats up and down in the air, and lies still only on the floor. */
    private void hover() {
        double bob = homeY > 0 ? Math.sin(level.getGameTime() * .07) * .25 : 0;
        settle(homeX, floorY + homeY + bob, homeZ, .6);
        // An aimed blow keeps its direction.
        if (telegraph == 0 && homeY > 0) watchNearest();
    }

    @Override protected void waiting() { hover(); }

    @Override protected void act() {
        if (age % 3 == 0) particle(ParticleTypes.FLAME, boss.getX(), boss.getY() + 1.5, boss.getZ(), 2, .6, .8, .6, .01);
        switch (phase) {
            case MIRRORS -> mirrorCourt();
            case OVERCHARGE -> overcharge();
            default -> blade();
        }
        (stun > 0 || exposed > 0 ? BossPose.DOWN
                : telegraph > 0 || pattern >= 0 || glare >= GLARE_CYCLE - GLARE_TELEGRAPH
                ? BossPose.CHARGE : BossPose.IDLE).apply(boss);
        hover();
    }

    // Blade of Noon.

    private void blade() {
        if (telegraph > 0) {
            tickAttack();
            return;
        }
        if (phaseAge % ATTACK_CYCLE != 0) return;
        ServerPlayer target = randomParticipant();
        if (target == null) return;
        if (++attacks % 3 == 0) sunStep(target);
        startAttack(target, attacks % 2 == 0);
        bladeOpenUntil = phaseAge + telegraph + BLADE_RECOVERY;
    }

    /** Both phases use the same locked aim, warning and hit test. Only Blade of Noon steps away. */
    private void startAttack(ServerPlayer target, boolean allowFlare) {
        boolean close = participants.stream().anyMatch(p -> Math.hypot(p.getX() - boss.getX(), p.getZ() - boss.getZ()) < FLARE_RADIUS + 1);
        attack = close && allowFlare ? "flare" : "spear";
        aimX = target.getX(); aimZ = target.getZ();
        face(aimX, aimZ);
        boolean spear = attack.equals("spear");
        telegraph = spear ? SPEAR_TELEGRAPH : FLARE_TELEGRAPH;
        double[] s = spear();
        zones.mark(spear
                ? DangerZone.lane(DangerZone.Kind.DANGER, boss.getX(), floorY, boss.getZ(), Math.atan2(s[1], s[0]), s[2], SPEAR_WIDTH, telegraph)
                : DangerZone.disc(DangerZone.Kind.DANGER, boss.getX(), floorY, boss.getZ(), FLARE_RADIUS, telegraph));
        // Fit the warning sounds inside their wind-ups so the strike follows the cue.
        sound(boss.getX(), boss.getY(), boss.getZ(), spear ? AgarthaSounds.cue("entity.sunwarden.spear_warn")
                : AgarthaSounds.cue("entity.sunwarden.flare_warn"), 1.4F, spear ? 1.6F : 1.12F);
    }

    private void tickAttack() {
        telegraph--;
        if (attack.equals("spear")) {
            if (telegraph % 3 == 0) spearLine(AgarthaParticles.SUN_FLAME.get());
        } else if (telegraph % 2 == 0) {
            ring(AgarthaParticles.SUN_FLAME.get(), boss.getX(), floorY + .1, boss.getZ(), FLARE_RADIUS);
            ring(AgarthaParticles.SUN_FLAME.get(), boss.getX(), floorY + .1, boss.getZ(), FLARE_RADIUS * (1 - telegraph / (double) FLARE_TELEGRAPH));
        }
        if (telegraph == 0) release();
    }

    /** The spear runs from the Sunwarden through the aimed spot to the wall. */
    private double[] spear() {
        double dx = aimX - boss.getX(), dz = aimZ - boss.getZ(), len = Math.max(.01, Math.hypot(dx, dz));
        dx /= len; dz /= len;
        return new double[] {dx, dz, wallDistance(boss.getX(), boss.getZ(), dx, dz)};
    }

    private void spearLine(ParticleOptions type) {
        double[] s = spear();
        lane(type, boss.getX(), floorY + .15, boss.getZ(), s[0], s[1], s[2], SPEAR_WIDTH);
    }

    static float attackDamage(String phase, float base) {
        return BLADE.equals(phase) ? base + BLADE_DAMAGE_BONUS : base;
    }

    private void release() {
        if (attack.equals("spear")) {
            double[] s = spear();
            line(AgarthaParticles.SUN_SPARK.get(), boss.getX(), floorY + 1, boss.getZ(), boss.getX() + s[0] * s[2], floorY + 1, boss.getZ() + s[1] * s[2], .5);
            sound(boss.getX(), boss.getY(), boss.getZ(), AgarthaSounds.cue("entity.sunwarden.spear"), 1.6F, 1F);
            for (ServerPlayer p : List.copyOf(participants))
                if (segmentDistance(p.getX(), p.getZ(), boss.getX(), boss.getZ(), s[0], s[1], s[2]) <= SPEAR_WIDTH) hurt(p, attackDamage(phase, SPEAR_DAMAGE));
        } else {
            particle(AgarthaParticles.SUN_FLAME.get(), boss.getX(), floorY + .5, boss.getZ(), 80, FLARE_RADIUS * .5, .2, FLARE_RADIUS * .5, .08);
            sound(boss.getX(), boss.getY(), boss.getZ(), AgarthaSounds.cue("entity.sunwarden.flare"), 2F, 1F);
            for (ServerPlayer p : List.copyOf(participants)) {
                double dx = p.getX() - boss.getX(), dz = p.getZ() - boss.getZ(), d = Math.hypot(dx, dz);
                if (d > FLARE_RADIUS) continue;
                hurt(p, attackDamage(phase, FLARE_DAMAGE));
                if (d > .1) { p.push(dx / d * .8, .3, dz / d * .8); p.hurtMarked = true; }
            }
        }
        attack = "";
    }

    /** A step through the sun: the Sunwarden vanishes and stands somewhere else in the dome. */
    private void sunStep(ServerPlayer target) {
        for (int attempt = 0; attempt < 10; attempt++) {
            double a = random.nextDouble() * Math.PI * 2, r = 3 + random.nextDouble() * 3;
            double x = cx + Math.cos(a) * r, z = cz + Math.sin(a) * r;
            if (Math.hypot(x - target.getX(), z - target.getZ()) < 3) continue;
            particle(ParticleTypes.END_ROD, boss.getX(), boss.getY() + 1, boss.getZ(), 20, .4, .8, .4, .05);
            home(x, 1, z);
            vanish(x, floorY + 1, z);
            particle(ParticleTypes.END_ROD, x, floorY + 2, z, 20, .4, .8, .4, .05);
            sound(x, floorY + 1, z, AgarthaSounds.cue("entity.sunwarden.step"), 1F, 1F);
            return;
        }
    }

    // The Mirror Court.

    private void mirrorCourt() {
        if (stun > 0) {
            if (--stun == 0) {
                home(cx, 2.5, cz);
                scatterMirrors();
                newSunlit();
                sound(cx, floorY + 3, cz, AgarthaSounds.cue("entity.sunwarden.phase"), 2F, 1F);
            } else if (stun % 4 == 0) {
                particle(ParticleTypes.SMOKE, boss.getX(), boss.getY() + 1, boss.getZ(), 4, .4, .5, .4, .02);
            }
            return;
        }
        if (age % 3 == 0) ring(ParticleTypes.END_ROD, cx, boss.getY() + 1.2, cz, WARD_RADIUS + .4);
        if (sunlit >= 0 && age % 3 == 0) {
            BlockPos m = mirror(sunlit);
            line(ParticleTypes.END_ROD, m.getX() + .5, floorY + 14, m.getZ() + .5, m.getX() + .5, m.getY() + .6, m.getZ() + .5, 1.2);
        }
        if (age % 2 == 0 && trace(true)) {
            stun = STUN_TICKS;
            home(cx, 0, cz);
            particle(ParticleTypes.END_ROD, cx, floorY + 1.5, cz, 1, 0, 0, 0, 0);
            sound(cx, floorY + 1, cz, AgarthaSounds.cue("entity.sunwarden.shatter"), 2F, 1F);
            attack = "";
            telegraph = 0;
            glare = 0;
            zones.clear();
            return;
        }
        glare++;
        if (telegraph > 0) {
            tickAttack();
        } else if (glare == COURT_FIRST_ATTACK || glare == COURT_SECOND_ATTACK) {
            // Stay at the centre so the reflected beam and pillar shadows remain aligned.
            ServerPlayer target = randomParticipant();
            if (target != null) startAttack(target, glare == COURT_SECOND_ATTACK);
        }
        if (glare == GLARE_CYCLE - GLARE_TELEGRAPH) markGlare();
        if (glare >= GLARE_CYCLE - GLARE_TELEGRAPH && glare < GLARE_CYCLE) {
            double progress = (glare - (GLARE_CYCLE - GLARE_TELEGRAPH)) / (double) GLARE_TELEGRAPH;
            if (glare % 4 == 0) {
                particle(AgarthaParticles.SUN_SPARK.get(), boss.getX(), boss.getY() + 1, boss.getZ(), (int) (6 + progress * 20), .8, .8, .8, .05);
                sound(boss.getX(), boss.getY(), boss.getZ(), AgarthaSounds.cue("entity.sunwarden.charge"), 1.5F, (float) (.85 + progress * .4));
            }
        }
        if (glare >= GLARE_CYCLE) {
            glare = 0;
            noonGlare();
        }
    }

    /** The whole court burns but for the shade behind each pillar. */
    private void markGlare() {
        zones.mark(DangerZone.disc(DangerZone.Kind.DANGER, cx, floorY, cz, RADIUS - .4, GLARE_TELEGRAPH));
        for (int[] s : PILLAR_SPOTS) {
            BlockPos pillar = world.apply(new BlockPos(CX + s[0], F, AZ + s[1]));
            zones.mark(shadeZone(boss.getX(), floorY, boss.getZ(), pillar.getX() + .5, pillar.getZ() + .5, GLARE_TELEGRAPH));
        }
    }

    private void noonGlare() {
        particle(AgarthaParticles.SUN_SPARK.get(), boss.getX(), boss.getY() + 1, boss.getZ(), 1, 0, 0, 0, 0);
        sound(boss.getX(), boss.getY(), boss.getZ(), AgarthaSounds.cue("entity.sunwarden.glare"), 2.5F, 1F);
        for (ServerPlayer p : List.copyOf(participants)) {
            boolean safe = false;
            for (int[] s : PILLAR_SPOTS) {
                BlockPos pillar = world.apply(new BlockPos(CX + s[0], F, AZ + s[1]));
                safe |= shaded(boss.getX(), boss.getZ(), p.getX(), p.getZ(), pillar.getX() + .5, pillar.getZ() + .5);
            }
            if (!safe) {
                hurtMagic(p, GLARE_DAMAGE);
                particle(AgarthaParticles.SUN_FLAME.get(), p.getX(), p.getY() + 1, p.getZ(), 12, .3, .5, .3, .03);
            }
        }
    }

    private BlockPos mirror(int i) {
        return world.apply(new BlockPos(CX + MIRROR_SPOTS[i][0], F, AZ + MIRROR_SPOTS[i][1]));
    }

    private int heading(int i) {
        BlockState state = level.getBlockState(mirror(i));
        if (!state.is(AgarthaBlocks.SUN_TEMPLE_MIRROR.get())) return -1;
        return MirrorHeadings.heading(state.getValue(SunOpticBlock.FACING), state.getValue(SunOpticBlock.DIAGONAL));
    }

    private void setMirror(int i, int heading) {
        level.setBlock(mirror(i), AgarthaBlocks.SUN_TEMPLE_MIRROR.get().defaultBlockState()
                .setValue(SunOpticBlock.FACING, MirrorHeadings.headingFacing(heading))
                .setValue(SunOpticBlock.DIAGONAL, MirrorHeadings.headingDiagonal(heading)), Block.UPDATE_ALL);
    }

    private void scatterMirrors() {
        for (int i = 0; i < MIRROR_SPOTS.length; i++) setMirror(i, random.nextInt(8));
    }

    private void newSunlit() {
        int previous = sunlit;
        do sunlit = random.nextInt(MIRROR_SPOTS.length); while (sunlit == previous && MIRROR_SPOTS.length > 1);
    }

    @Override public boolean use(ServerPlayer player, BlockPos pos, boolean primary) { return turn(pos, primary); }

    @Override public boolean protects(BlockPos pos) { return prop(pos); }

    /** Turns one of the court's mirrors an eighth (back with {@code counter}). */
    boolean turn(BlockPos pos, boolean counter) {
        if (!MIRRORS.equals(phase)) return false;
        for (int i = 0; i < MIRROR_SPOTS.length; i++) {
            if (!mirror(i).equals(pos)) continue;
            setMirror(i, Math.max(0, heading(i)) + (counter ? -1 : 1));
            level.playSound(null, pos, AgarthaSounds.cue("block.puzzle.turn"), net.minecraft.sounds.SoundSource.BLOCKS, 1F, 1F);
            return true;
        }
        return false;
    }

    /**
     * Follows the sunlight from the sunlit mirror through the court: each mirror it reaches sends it on
     * along its own facing. True when light that has been turned at least once strikes the Sunwarden.
     */
    private boolean trace(boolean draw) {
        if (sunlit < 0) return false;
        int at = sunlit, heading = heading(at);
        Set<Integer> visited = new HashSet<>();
        visited.add(at);
        double x = mirror(at).getX() + .5, z = mirror(at).getZ() + .5, y = floorY + .6;
        ParticleOptions gold = new DustColorTransitionOptions(0xFFF4CD, 0xFFB76B, 1.1F);
        for (int segment = 0; segment < 4 && heading >= 0; segment++) {
            double[] d = MirrorHeadings.headingVector(heading);
            double end = wallDistance(x, z, d[0], d[1]);
            int nextMirror = -1;
            for (int i = 0; i < MIRROR_SPOTS.length; i++) {
                if (visited.contains(i)) continue;
                BlockPos m = mirror(i);
                double mx = m.getX() + .5 - x, mz = m.getZ() + .5 - z, along = mx * d[0] + mz * d[1];
                if (along <= .5 || along >= end) continue;
                if (Math.abs(mx * d[1] - mz * d[0]) <= MIRROR_REACH) { end = along; nextMirror = i; }
            }
            double bx = boss.getX() - x, bz = boss.getZ() - z, along = bx * d[0] + bz * d[1];
            boolean strikes = along > .5 && along < end && Math.abs(bx * d[1] - bz * d[0]) <= WARD_RADIUS;
            if (strikes) end = along;
            if (draw) line(segment == 0 && strikes ? ParticleTypes.WAX_OFF : gold, x, y, z, x + d[0] * end, y, z + d[1] * end, .6);
            if (strikes) {
                if (segment == 0 && draw && age % 10 == 0) particle(ParticleTypes.WAX_OFF, boss.getX(), boss.getY() + 1, boss.getZ(), 8, .5, .5, .5, .1);
                return segment > 0;
            }
            if (nextMirror < 0) return false;
            visited.add(nextMirror);
            BlockPos m = mirror(nextMirror);
            x = m.getX() + .5; z = m.getZ() + .5;
            heading = heading(nextMirror);
        }
        return false;
    }

    // Overcharge.

    static int dodgeProgress(int previous, boolean caught) {
        return caught ? previous : previous + 1;
    }

    static int burstSize(net.minecraft.util.RandomSource random) {
        return random.nextIntBetweenInclusive(3, 8);
    }

    private void overcharge() {
        if (exposed > 0) {
            if (--exposed == 0) {
                home(cx, 2, cz);
                sound(cx, floorY + 3, cz, AgarthaSounds.cue("entity.sunwarden.overcharge"), 1.6F, 1F);
                patternTimer = PATTERN_GAP;
            }
            return;
        }
        if (age % 3 == 0) ring(ParticleTypes.END_ROD, cx, boss.getY() + 1.2, cz, WARD_RADIUS + .4);
        if (pattern < 0) {
            if (--patternTimer > 0) return;
            patternsLeft = burstSize(random);
            warnPattern();
            return;
        }
        int half = patternHalf;
        if (patternTimer % 4 == 0) {
            for (int dx = -RADIUS; dx <= RADIUS; dx++) for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                if (dx * dx + dz * dz > (RADIUS - .5) * (RADIUS - .5) || !burns(pattern, half, dx, dz)) continue;
                level.sendParticles(AgarthaParticles.SUN_FLAME.get(), cx + dx, floorY + .1, cz + dz, 1, .2, 0, .2, 0);
            }
        }
        if (--patternTimer > 0) return;
        boolean caught = false;
        for (ServerPlayer p : List.copyOf(participants)) {
            if (!burns(pattern, half, p.getX() - cx, p.getZ() - cz)) continue;
            caught = true;
            hurtMagic(p, PATTERN_DAMAGE);
            particle(AgarthaParticles.SUN_FLAME.get(), p.getX(), p.getY() + .5, p.getZ(), 16, .3, .4, .3, .05);
        }
        for (int dx = -RADIUS; dx <= RADIUS; dx += 2) for (int dz = -RADIUS; dz <= RADIUS; dz += 2)
            if (dx * dx + dz * dz <= 90 && burns(pattern, half, dx, dz))
                level.sendParticles(AgarthaParticles.SUN_FLAME.get(), cx + dx, floorY + .3, cz + dz, 2, .5, .1, .5, .02);
        sound(cx, floorY + 1, cz, AgarthaSounds.cue("entity.sunwarden.pattern"), 2F, 1F);
        dodged = dodgeProgress(dodged, caught);
        if (--patternsLeft > 0) {
            warnPattern();
            return;
        }
        pattern = -1;
        if (dodged < REQUIRED_DODGES) {
            patternTimer = PATTERN_GAP;
        } else {
            dodged = 0;
            exposed = EXPOSED_TICKS;
            home(cx, 0, cz);
            sound(cx, floorY + 1, cz, AgarthaSounds.cue("entity.sunwarden.shatter"), 1.6F, 1F);
        }
    }

    private void warnPattern() {
        // Avoid either of the last two shapes, even across bursts.
        do {
            pattern = random.nextInt(PATTERNS);
        } while (pattern == lastPattern || pattern == previousPattern);
        previousPattern = lastPattern;
        lastPattern = pattern;
        patternHalf = random.nextInt(24);
        patternTimer = patternTelegraph(pattern);
        zones.set(PATTERN_SLOT, patternZone(pattern, patternHalf, cx, floorY, cz, patternTimer));
        sound(cx, floorY + 2, cz, AgarthaSounds.cue("entity.sunwarden.pattern_warn"), 1.6F, Math.max(1F, 20F / patternTimer));
    }

    // ---- Blocks ----

    private double wallDistance(double x, double z, double dx, double dz) {
        double px = x - cx, pz = z - cz, r = RADIUS - .6, b = px * dx + pz * dz, c = px * px + pz * pz - r * r;
        return Math.max(0, -b + Math.sqrt(Math.max(0, b * b - c)));
    }

    private void raiseProps() {
        for (int i = 0; i < MIRROR_SPOTS.length; i++) {
            if (level.getBlockState(mirror(i)).isAir()) placed.add(mirror(i));
        }
        scatterMirrors();
        for (int[] s : PILLAR_SPOTS) for (int y = 0; y < PILLAR_HEIGHT; y++) {
            BlockPos pos = world.apply(new BlockPos(CX + s[0], F + y, AZ + s[1]));
            if (!level.getBlockState(pos).isAir()) continue;
            level.setBlock(pos, PILLAR.defaultBlockState(), Block.UPDATE_ALL);
            placed.add(pos);
        }
        sound(cx, floorY, cz, AgarthaSounds.cue("entity.sunwarden.pillars"), 1.5F, 1F);
    }

    private void clearProps() {
        restore(level, world);
        placed.clear();
        sunlit = -1;
    }

    /** Whether a block is one of the fight's props (protected while it lasts). */
    public boolean prop(BlockPos pos) {
        if (!MIRRORS.equals(phase)) return false;
        for (int i = 0; i < MIRROR_SPOTS.length; i++) if (mirror(i).equals(pos)) return true;
        return placed.contains(pos);
    }

    @Override protected void finish(boolean victory) { clearProps(); }

    /** Removes the mirrors and pillars a fight left in the dome (also after a crash). */
    /** Whether none of the fight's mirrors or pillars stand in the dome. */
    public static boolean cleared(ServerLevel level, Function<BlockPos, BlockPos> world) {
        for (int[] s : MIRROR_SPOTS)
            if (level.getBlockState(world.apply(new BlockPos(CX + s[0], F, AZ + s[1]))).is(AgarthaBlocks.SUN_TEMPLE_MIRROR.get())) return false;
        for (int[] s : PILLAR_SPOTS)
            if (level.getBlockState(world.apply(new BlockPos(CX + s[0], F, AZ + s[1]))).is(PILLAR)) return false;
        return true;
    }

    public static void restore(ServerLevel level, Function<BlockPos, BlockPos> world) {
        for (int[] s : MIRROR_SPOTS) {
            BlockPos pos = world.apply(new BlockPos(CX + s[0], F, AZ + s[1]));
            if (level.getBlockState(pos).is(AgarthaBlocks.SUN_TEMPLE_MIRROR.get())) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        for (int[] s : PILLAR_SPOTS) for (int y = 0; y < PILLAR_HEIGHT; y++) {
            BlockPos pos = world.apply(new BlockPos(CX + s[0], F + y, AZ + s[1]));
            if (level.getBlockState(pos).is(PILLAR)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }
}
