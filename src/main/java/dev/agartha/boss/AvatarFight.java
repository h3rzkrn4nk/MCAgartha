package dev.agartha.boss;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.registry.AgarthaEntities;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The Black Sun's Avatar, the final boss, in the Heart of the Sun's Sun Chamber (radius 38). A classic
 * three-phase fight: every phase can be hurt by blade, bow or spell, and every attack is telegraphed.
 * <ol>
 *   <li><b>Corona</b> (100–65%): it circles the dais. Sunfall marks each player's spot and bursts; solar
 *       bolts fly at one player; a corona pulse throws back anyone standing close on the ground (jump it).</li>
 *   <li><b>Eclipse</b> (65–30%): it rises under the oculus behind a shield and calls Umbral Echoes. While they
 *       live it is shielded and sweeps eclipse beams; kill them all and it falls to the lens, staggered and
 *       open to blows (half again as hard) for a while, then rises and calls more.</li>
 *   <li><b>Black Noon</b> (30–0%): enraged and always open. Faster sunfall and bolts, and the corona collapses:
 *       the floor beyond or within the inner ring (radius 16) burns in turn, so players keep moving.</li>
 * </ol>
 * The fight shuts the chamber's doorways while it lasts. It wakes only at Black Noon ({@link
 * dev.agartha.quest.SunStages}); after it falls, the ending is chosen at the antechamber's pillars.
 */
public final class AvatarFight extends ArenaBossFight {
    public static final String CORONA = "corona", ECLIPSE = "eclipse", BLACK_NOON = "black_noon";
    public static final List<String> PHASES = List.of(CORONA, ECLIPSE, BLACK_NOON);
    static final float BASE_HEALTH = 1400, EXTRA_PLAYER_HEALTH = .5F, ECLIPSE_AT = .65F, NOON_AT = .30F;
    static final String ECHO_TAG = "agartha_avatar_echo";

    // Corona.
    static final int CORONA_CYCLE = 50, NOON_CYCLE = 32, SUNFALL_TELEGRAPH = 26, PULSE_TELEGRAPH = 28, BOLT_TELEGRAPH = 16;
    /** Where solar bolts come down, around the spot they were aimed at. */
    static final double BOLT_SPREAD = 1, BOLT_RADIUS = 2;
    static final double SUNFALL_RADIUS = 2.75, PULSE_RADIUS = 9, ORBIT_RADIUS = 11, HOVER = 6;
    static final float SUNFALL_DAMAGE = 6, PULSE_DAMAGE = 6;
    // Eclipse.
    static final int STAGGER_TICKS = 180, BEAM_CYCLE = 90, BEAM_TELEGRAPH = 30, ECHOES = 3;
    static final double BEAM_WIDTH = 1.4, ECLIPSE_HOVER = 15;
    /** Blocks a tick on its way to where it circles or hovers. */
    static final double FLY_SPEED = .8;
    static final float BEAM_DAMAGE = 7, STAGGER_BONUS = 1.5F;
    // Black Noon.
    static final int COLLAPSE_CYCLE = 200, COLLAPSE_TELEGRAPH = 75, COLLAPSE_BURN = 40;
    static final double INNER_RING = 16;
    static final float COLLAPSE_DAMAGE = 4;

    /** The neutral mark a victory leaves on the lens, until an ending is chosen. */
    static final Block VICTORY_MARK = Blocks.CRYING_OBSIDIAN;

    /** The three endings, chosen at the antechamber's pillars after the Avatar falls. */
    public enum Ending {
        MEND("mend", "Song", Blocks.AMETHYST_BLOCK),
        WAKE("wake", "Light", Blocks.GLOWSTONE),
        RELEASE("release", "Silence", Blocks.OBSIDIAN);

        public final String id, pillar;
        /** Left on the lens once chosen. */
        final Block mark;

        Ending(String id, String pillar, Block mark) {
            this.id = id; this.pillar = pillar; this.mark = mark;
        }

        public static Ending of(String id) {
            for (Ending e : values()) if (e.id.equals(id)) return e;
            return null;
        }
    }

    private final HeartSite site;
    private final double cx, cz;
    private final int floorY;
    private final List<BlockPos> closed = new ArrayList<>();
    private final List<Mob> echoes = new ArrayList<>();
    private final List<double[]> sunfalls = new ArrayList<>();
    private int cycle, pulseTimer, beamTimer, stagger, collapseTimer;
    /** Ticks left of the casting pose after sunfall or bolts (AvatarModel's CHARGE). */
    private int casting;
    static final int CAST_POSE = 20;
    private int boltTimer, boltCount;
    private Vec3 boltAim = Vec3.ZERO;
    private boolean collapseOuter;
    private double beamX, beamZ;
    private double angle;

    public AvatarFight(HeartSite site) {
        super(site.level(), "The Black Sun's Avatar", BossEvent.BossBarColor.PURPLE, CORONA);
        this.site = site;
        this.cx = site.centreX();
        this.cz = site.centreZ();
        this.floorY = site.floor();
        this.grace = 60;
    }

    public HeartSite site() { return site; }

    // ---- Pure rules (tests) ----

    /** The Avatar's health for this many players: half again for each beyond the first. */
    static float maxHealth(int players) {
        return BASE_HEALTH * (1 + EXTRA_PLAYER_HEALTH * Math.max(0, players - 1));
    }

    static float phaseFloor(String phase, float max) {
        return switch (phase) { case CORONA -> max * ECLIPSE_AT; case ECLIPSE -> max * NOON_AT; default -> 0; };
    }

    static String nextPhase(String phase, float health, float max) {
        if (CORONA.equals(phase) && health <= phaseFloor(CORONA, max) + .01F) return ECLIPSE;
        if (ECLIPSE.equals(phase) && health <= phaseFloor(ECLIPSE, max) + .01F) return BLACK_NOON;
        return "";
    }

    /** Health at the start of a phase, for a debug jump. */
    static float phaseHealth(String phase, float max) {
        return switch (phase) { case ECLIPSE -> max * ECLIPSE_AT; case BLACK_NOON -> max * NOON_AT; default -> max; };
    }

    /** Whether the collapsing corona burns a spot at this radius ({@code outer}: the ring beyond the inner one). */
    static boolean collapseBurns(boolean outer, double radius) {
        return outer ? radius > INNER_RING : radius <= INNER_RING;
    }

    /** Whether a point (offset from the centre) lies in an eclipse beam from the centre toward (bx, bz). */
    static boolean inBeam(double bx, double bz, double x, double z) {
        double length = Math.hypot(bx, bz);
        if (length < .01) return Math.hypot(x, z) <= BEAM_WIDTH;
        return segmentDistance(x, z, 0, 0, bx / length, bz / length, HeartSite.CHAMBER_RADIUS) <= BEAM_WIDTH;
    }

    /** Ticks a solar bolt flies to something this far away (a vanilla small fireball: +0.1 a tick, 5% drag). */
    static int boltFlight(double distance) {
        double speed = .1, flown = 0;
        int ticks = 0;
        while (flown < distance && ticks < 100) {
            flown += speed;
            speed = (speed + .1) * .95;
            ticks++;
        }
        return ticks;
    }

    // ---- Fight ----

    @Override protected boolean inArena(Entity entity) { return site.inChamber(entity); }

    @Override protected Mob createBoss() {
        Mob mob = EntityType.WITHER_SKELETON.create(level, EntitySpawnReason.EVENT);
        if (mob == null) return null;
        int players = (int) level.players().stream().filter(p -> !p.isSpectator() && site.inChamber(p)).count();
        health(mob, maxHealth(players));
        scale(mob, 2.4);
        mob.setNoGravity(true);
        mob.setCustomName(Component.literal("The Black Sun's Avatar"));
        BossPose.IDLE.apply(mob);
        mob.setPos(cx, floorY + HOVER, cz);
        return mob;
    }

    @Override public boolean start() {
        if (!super.start()) return false;
        closeDoors();
        return true;
    }

    private float max() { return boss.getMaxHealth(); }

    @Override protected boolean vulnerable() { return !ECLIPSE.equals(phase) || stagger > 0; }

    @Override protected float floor() { return phaseFloor(phase, max()); }

    @Override protected String next() { return nextPhase(phase, boss.getHealth(), max()); }

    @Override protected float landed(ServerPlayer attacker, float amount) {
        return stagger > 0 ? amount * STAGGER_BONUS : amount;
    }

    @Override protected void enter(String phase) {
        cycle = 0; pulseTimer = 0; boltTimer = 0; beamTimer = 0; stagger = 0; collapseTimer = COLLAPSE_CYCLE / 2;
        sunfalls.clear();
        bar.setName(BossPhaseMusic.title(phase, "The Black Sun's Avatar — " + switch (phase) {
            case ECLIPSE -> "Eclipse"; case BLACK_NOON -> "Black Noon"; default -> "Corona"; }));
        switch (phase) {
            case ECLIPSE -> {
                bar.setColor(BossEvent.BossBarColor.BLUE);
                rise();
                summonEchoes();
                sound(cx, floorY + 10, cz, AgarthaSounds.cue("entity.avatar.echoes"), 3F, 1F);
            }
            case BLACK_NOON -> {
                bar.setColor(BossEvent.BossBarColor.RED);
                clearEchoes();
                sound(cx, floorY + 10, cz, AgarthaSounds.cue("entity.avatar.wake"), 3F, 1F);
            }
            default -> {
                bar.setColor(BossEvent.BossBarColor.PURPLE);
                if (age == 0) say("story.agartha.avatar.wake");
            }
        }
    }

    @Override protected void act() {
        if (age % 4 == 0) particle(ParticleTypes.SMOKE, boss.getX(), boss.getY() + 2.5, boss.getZ(), 4, .8, 1.2, .8, .01);
        switch (phase) {
            case ECLIPSE -> eclipse();
            case BLACK_NOON -> noon();
            default -> corona();
        }
        tickSunfalls();
        tickBolts();
        tickPulse();
        if (casting > 0) casting--;
        pose(phase, stagger, beamTimer > 0 && beamTimer < BEAM_TELEGRAPH, pulseTimer > 0, casting > 0).apply(boss);
        ServerPlayer target = nearest();
        if (target != null) turn(target.getX(), target.getZ());
    }

    // Corona.

    private void corona() {
        orbit(.012);
        if (++cycle < CORONA_CYCLE) return;
        cycle = 0;
        switch (random.nextInt(3)) {
            case 0 -> markSunfalls();
            case 1 -> bolts(3);
            default -> { if (closeOnGround() && pulseTimer == 0) startPulse(); else markSunfalls(); }
        }
    }

    /** It stops to gather a pulse, so the blow comes from where it was marked. */
    private void orbit(double speed) {
        if (pulseTimer > 0) return;
        angle += speed;
        fly(cx + Math.cos(angle) * ORBIT_RADIUS, floorY + HOVER + Math.sin(level.getGameTime() * .05) * .6, cz + Math.sin(angle) * ORBIT_RADIUS, FLY_SPEED);
    }

    /** It circles its chamber before it fights, and while nobody is there to fight. */
    @Override protected void waiting() {
        if (!ECLIPSE.equals(phase)) orbit(.012);
        watchNearest();
    }

    /** The model's pose for the fight's moment: staggered, shielded, winding up a pulse, casting, or at rest. */
    static BossPose pose(String phase, int stagger, boolean beamCharging, boolean pulsing, boolean casting) {
        if (ECLIPSE.equals(phase)) return stagger > 0 ? BossPose.DOWN : beamCharging ? BossPose.CHARGE : BossPose.SHROUD;
        if (pulsing) return BossPose.DIVE;
        if (casting) return BossPose.CHARGE;
        return BLACK_NOON.equals(phase) ? BossPose.ENRAGED : BossPose.IDLE;
    }

    private void markSunfalls() {
        casting = CAST_POSE;
        for (ServerPlayer p : participants) {
            sunfalls.add(new double[] {p.getX(), p.getZ(), SUNFALL_TELEGRAPH});
            zones.mark(DangerZone.disc(DangerZone.Kind.DANGER, p.getX(), surface(p.getX(), p.getZ()), p.getZ(), SUNFALL_RADIUS, SUNFALL_TELEGRAPH));
        }
        sound(cx, floorY + 8, cz, AgarthaSounds.cue("entity.avatar.sunfall_warn"), 2F, 1F);
    }

    /** The walking level at a spot in the chamber. */
    private int surface(double x, double z) { return floorY + HeartSite.surface(site.radius(x, z)) - HeartSite.W; }

    private void tickSunfalls() {
        for (var it = sunfalls.iterator(); it.hasNext(); ) {
            double[] s = it.next();
            int y = surface(s[0], s[1]);
            if (s[2]-- > 0) {
                if ((int) s[2] % 3 == 0) ring(ParticleTypes.FLAME, s[0], y + .1, s[1], SUNFALL_RADIUS);
                continue;
            }
            it.remove();
            particle(ParticleTypes.EXPLOSION, s[0], y + .5, s[1], 2, .8, .2, .8, 0);
            particle(ParticleTypes.LAVA, s[0], y + .5, s[1], 10, 1.2, .2, 1.2, 0);
            sound(s[0], y, s[1], AgarthaSounds.cue("entity.avatar.sunfall"), 1F, 1F);
            for (ServerPlayer p : participants) {
                if (Math.hypot(p.getX() - s[0], p.getZ() - s[1]) <= SUNFALL_RADIUS && p.getY() - y < 3) {
                    hurtMagic(p, SUNFALL_DAMAGE);
                    p.igniteForSeconds(3);
                }
            }
        }
    }

    /** Takes aim at a spot: the bolts come down there, not wherever the target has gone since. */
    private void bolts(int count) {
        ServerPlayer target = randomParticipant();
        if (target == null) return;
        casting = CAST_POSE + BOLT_TELEGRAPH;
        boltTimer = BOLT_TELEGRAPH;
        boltCount = count;
        boltAim = target.position();
        zones.mark(DangerZone.disc(DangerZone.Kind.DANGER, boltAim.x, surface(boltAim.x, boltAim.z), boltAim.z, BOLT_RADIUS,
                BOLT_TELEGRAPH + boltFlight(boltAim.distanceTo(muzzle()))));
        sound(boss.getX(), boss.getY(), boss.getZ(), AgarthaSounds.cue("entity.avatar.bolt_aim"), 2F, 1F);
    }

    private Vec3 muzzle() { return boss.position().add(0, boss.getBbHeight() * .7, 0); }

    private void tickBolts() {
        if (boltTimer <= 0) return;
        Vec3 from = muzzle();
        if (--boltTimer > 0) {
            if (boltTimer % 2 == 0) particle(ParticleTypes.FLAME, from.x, from.y, from.z, 6, .5, .5, .5, .02);
            return;
        }
        for (int i = 0; i < boltCount; i++) {
            Vec3 aim = boltAim.add((random.nextDouble() - .5) * 2 * BOLT_SPREAD, 1, (random.nextDouble() - .5) * 2 * BOLT_SPREAD)
                    .subtract(from).normalize();
            SmallFireball bolt = new SmallFireball(level, boss, aim.scale(.9));
            bolt.setPos(from.x, from.y, from.z);
            level.addFreshEntity(bolt);
        }
        sound(boss.getX(), boss.getY(), boss.getZ(), AgarthaSounds.cue("entity.avatar.bolt"), 2F, 1F);
    }

    private boolean closeOnGround() {
        for (ServerPlayer p : participants)
            if (Math.hypot(p.getX() - boss.getX(), p.getZ() - boss.getZ()) < PULSE_RADIUS) return true;
        return false;
    }

    private void startPulse() {
        pulseTimer = PULSE_TELEGRAPH;
        zones.mark(DangerZone.disc(DangerZone.Kind.JUMP, boss.getX(), floorY, boss.getZ(), PULSE_RADIUS, PULSE_TELEGRAPH));
        sound(boss.getX(), floorY, boss.getZ(), AgarthaSounds.cue("entity.avatar.pulse_charge"), 2F, 1F);
    }

    private void tickPulse() {
        if (pulseTimer <= 0) return;
        if (--pulseTimer > 0) {
            if (pulseTimer % 4 == 0) ring(ParticleTypes.END_ROD, boss.getX(), floorY + .2, boss.getZ(),
                    PULSE_RADIUS * (1 - pulseTimer / (double) PULSE_TELEGRAPH));
            return;
        }
        ring(ParticleTypes.CLOUD, boss.getX(), floorY + .5, boss.getZ(), PULSE_RADIUS * .7);
        sound(boss.getX(), floorY, boss.getZ(), AgarthaSounds.cue("entity.avatar.pulse"), 2F, 1F);
        for (ServerPlayer p : participants) {
            double dx = p.getX() - boss.getX(), dz = p.getZ() - boss.getZ(), d = Math.hypot(dx, dz);
            if (d >= PULSE_RADIUS || !p.onGround()) continue; // a jump clears it
            hurtMagic(p, PULSE_DAMAGE);
            double push = 1.4 / Math.max(.5, d);
            p.push(dx * push, .5, dz * push);
            p.hurtMarked = true;
        }
    }

    // Eclipse.

    private void rise() {
        beamTimer = BEAM_CYCLE;
    }

    private void eclipse() {
        echoes.removeIf(m -> !m.isAlive());
        if (stagger > 0) {
            if (stagger % 10 == 0) particle(ParticleTypes.CRIT, boss.getX(), boss.getY() + 1, boss.getZ(), 12, 1, 1, 1, .2);
            settle(cx, floorY + HeartSite.surface(0) - HeartSite.W + .2, cz, 1.4);
            if (--stagger == 0) {
                rise();
                summonEchoes();
            }
            return;
        }
        settle(cx, floorY + ECLIPSE_HOVER + Math.sin(level.getGameTime() * .05) * .6, cz, FLY_SPEED);
        if (age % 6 == 0) ring(new DustParticleOptions(0x332255, 2F), boss.getX(), boss.getY() + 2, boss.getZ(), 3.2);
        if (echoes.isEmpty()) {
            stagger = STAGGER_TICKS;
            sound(cx, floorY + 3, cz, AgarthaSounds.cue("entity.avatar.eclipse_land"), 2F, 1F);
            return;
        }
        if (--beamTimer == BEAM_TELEGRAPH) {
            ServerPlayer target = randomParticipant();
            if (target == null) { beamTimer = BEAM_CYCLE; return; }
            beamX = target.getX() - cx;
            beamZ = target.getZ() - cz;
            zones.mark(DangerZone.lane(DangerZone.Kind.DANGER, cx, floorY, cz, Math.atan2(beamZ, beamX), HeartSite.CHAMBER_RADIUS, BEAM_WIDTH, BEAM_TELEGRAPH));
            sound(cx, floorY + 5, cz, AgarthaSounds.cue("entity.avatar.eclipse_charge"), 2F, 1F);
        }
        if (beamTimer < BEAM_TELEGRAPH && beamTimer > 0 && beamTimer % 3 == 0) beamEdges(ParticleTypes.SMOKE);
        if (beamTimer <= 0) {
            beamLine(ParticleTypes.SOUL_FIRE_FLAME);
            sound(cx, floorY + 5, cz, AgarthaSounds.cue("entity.avatar.beam"), 2F, 1F);
            for (ServerPlayer p : participants) {
                if (!inBeam(beamX, beamZ, p.getX() - cx, p.getZ() - cz)) continue;
                hurtMagic(p, BEAM_DAMAGE);
                p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60));
            }
            beamTimer = BEAM_CYCLE;
        }
        if (age % 70 == 0) markSunfalls();
    }

    private void beamEdges(ParticleOptions type) {
        double length = Math.hypot(beamX, beamZ);
        if (length >= .01) lane(type, cx, floorY + .2, cz, beamX / length, beamZ / length, HeartSite.CHAMBER_RADIUS, BEAM_WIDTH);
    }

    private void beamLine(ParticleOptions type) {
        double length = Math.hypot(beamX, beamZ);
        if (length < .01) return;
        double ux = beamX / length, uz = beamZ / length;
        line(type, cx, floorY + 1, cz, cx + ux * HeartSite.CHAMBER_RADIUS, floorY + 1, cz + uz * HeartSite.CHAMBER_RADIUS, 1.2);
    }

    private void summonEchoes() {
        clearEchoes();
        int count = ECHOES + Math.max(0, participants.size() - 1);
        for (int i = 0; i < count; i++) {
            Mob echo = AgarthaEntities.HOLLOWED.get().create(level, EntitySpawnReason.EVENT);
            if (echo == null) continue;
            double a = Math.PI * 2 * i / count + random.nextDouble() * .4;
            double x = cx + Math.cos(a) * 20, z = cz + Math.sin(a) * 20;
            echo.setPos(x, floorY, z);
            echo.addTag(ECHO_TAG);
            echo.addTag(ADD_TAG);
            echo.setPersistenceRequired();
            echo.setCustomName(Component.literal("Umbral Echo"));
            ServerPlayer target = randomParticipant();
            if (target != null) echo.setTarget(target);
            if (level.addFreshEntity(echo)) {
                echoes.add(echo);
                particle(ParticleTypes.SQUID_INK, x, floorY + 1, z, 20, .4, .8, .4, .05);
            }
        }
    }

    private void clearEchoes() {
        echoes.forEach(Entity::discard);
        echoes.clear();
    }

    // Black Noon.

    private void noon() {
        orbit(.02);
        if (++cycle >= NOON_CYCLE) {
            cycle = 0;
            if (random.nextBoolean()) markSunfalls();
            else bolts(4);
            if (closeOnGround() && pulseTimer == 0 && random.nextInt(3) == 0) startPulse();
        }
        collapse();
    }

    private void collapse() {
        collapseTimer--;
        if (collapseTimer == COLLAPSE_TELEGRAPH) {
            collapseOuter = !collapseOuter;
            zones.mark(DangerZone.ring(DangerZone.Kind.DANGER, cx, floorY, cz, collapseOuter ? INNER_RING : 0,
                    collapseOuter ? HeartSite.CHAMBER_RADIUS - .3 : INNER_RING, COLLAPSE_TELEGRAPH).holding(COLLAPSE_BURN));
            sound(cx, floorY + 5, cz, AgarthaSounds.cue("entity.avatar.collapse"), 2F, 1F);
        }
        if (collapseTimer < COLLAPSE_TELEGRAPH && collapseTimer > 0 && collapseTimer % 5 == 0)
            ring(ParticleTypes.FLAME, cx, floorY + .2, cz, INNER_RING);
        // Smoke rises only from the side about to burn.
        if (collapseTimer < COLLAPSE_TELEGRAPH && collapseTimer > 0 && collapseTimer % 2 == 0) {
            double a = random.nextDouble() * Math.PI * 2, r = burning();
            particle(ParticleTypes.LARGE_SMOKE, cx + Math.cos(a) * r, floorY + .3, cz + Math.sin(a) * r, 3, .8, .1, .8, .01);
        }
        if (collapseTimer <= 0 && collapseTimer > -COLLAPSE_BURN) {
            if (collapseTimer % 5 == 0) {
                for (int i = 0; i < 6; i++) {
                    double a = random.nextDouble() * Math.PI * 2;
                    double r = burning();
                    particle(ParticleTypes.LAVA, cx + Math.cos(a) * r, floorY + .3, cz + Math.sin(a) * r, 2, .3, 0, .3, 0);
                }
            }
            if (collapseTimer % 10 == 0) {
                for (ServerPlayer p : participants)
                    if (collapseBurns(collapseOuter, site.radius(p.getX(), p.getZ()))) {
                        hurtMagic(p, COLLAPSE_DAMAGE);
                        p.igniteForSeconds(2);
                    }
            }
        }
        if (collapseTimer <= -COLLAPSE_BURN) collapseTimer = COLLAPSE_CYCLE;
    }

    /** A random radius on the side the corona collapses on. */
    private double burning() {
        return collapseOuter ? INNER_RING + random.nextDouble() * (HeartSite.CHAMBER_RADIUS - INNER_RING) : random.nextDouble() * INNER_RING;
    }

    private ServerPlayer nearest() {
        ServerPlayer best = null;
        double distance = Double.MAX_VALUE;
        for (ServerPlayer p : participants) {
            double d = p.distanceToSqr(boss);
            if (d < distance) { distance = d; best = p; }
        }
        return best;
    }

    // ---- End ----

    @Override protected void finish(boolean victory) {
        clearEchoes();
        openDoors();
        if (!victory) return;
        for (int[] c : HeartSite.LENS_MARK) level.setBlock(site.at(c, HeartSite.W + 2), VICTORY_MARK.defaultBlockState(), Block.UPDATE_ALL);
        BlockPos lens = BlockPos.containing(cx, floorY + 3, cz);
        sound(cx, floorY + 3, cz, AgarthaSounds.cue("entity.avatar.defeat"), 2F, 1F);
        particle(ParticleTypes.END_ROD, cx, floorY + 6, cz, 200, 6, 6, 6, .2);
        int players = Math.max(1, participants.size());
        drop(lens, new net.minecraft.world.item.ItemStack(dev.agartha.registry.AgarthaVrilItems.SUNSHARD.get(), 6 + 2 * players));
        drop(lens, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.NETHER_STAR));
        net.minecraft.world.entity.ExperienceOrb.award(level, Vec3.atCenterOf(lens), 1000);
    }

    private void drop(BlockPos pos, net.minecraft.world.item.ItemStack stack) {
        var item = new net.minecraft.world.entity.item.ItemEntity(level, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, stack);
        item.setDefaultPickUpDelay();
        level.addFreshEntity(item);
    }

    // ---- Blocks the fight changes ----

    @Override public boolean protects(BlockPos pos) { return closed.contains(pos); }

    @Override public boolean guards(BlockPos pos) { return site.inChamber(pos); }

    /** Shuts every open doorway of the chamber with the Black Sun's own black stone. */
    private void closeDoors() {
        for (BlockPos pos : site.doorways()) {
            if (!level.getBlockState(pos).isAir()) continue;
            level.setBlock(pos, Blocks.BLACK_CONCRETE.defaultBlockState(), Block.UPDATE_ALL);
            closed.add(pos);
        }
    }

    private void openDoors() {
        for (BlockPos pos : closed)
            if (level.getBlockState(pos).is(Blocks.BLACK_CONCRETE)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        closed.clear();
    }

    /** Undoes anything a fight lost to a crash can leave behind: shut doorways and stray echoes or bosses. */
    static void restore(HeartSite site) {
        var level = site.level();
        for (BlockPos pos : site.doorways())
            if (level.getBlockState(pos).is(Blocks.BLACK_CONCRETE)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(site.centreX() - 42, site.floor() - 4, site.centreZ() - 42,
                site.centreX() + 42, site.floor() + 50, site.centreZ() + 42),
                m -> m.entityTags().contains(ECHO_TAG) || m.entityTags().contains(BOSS_TAG)).forEach(Mob::discard);
    }

    /** Whether this site's Avatar was overcome: its lens carries the victory mark or an ending's. */
    static boolean defeated(HeartSite site) {
        BlockState state = site.level().getBlockState(site.at(HeartSite.LENS_MARK[0], HeartSite.W + 2));
        if (state.is(VICTORY_MARK)) return true;
        for (Ending e : Ending.values()) if (state.is(e.mark)) return true;
        return false;
    }

    /** Marks the lens with the chosen ending. */
    static void markEnding(HeartSite site, Ending ending) {
        for (int[] c : HeartSite.LENS_MARK)
            site.level().setBlock(site.at(c, HeartSite.W + 2), ending.mark.defaultBlockState(), Block.UPDATE_ALL);
    }

    /** Debug: clears the lens so the Avatar can be fought again. */
    static void unmark(HeartSite site) {
        for (int[] c : HeartSite.LENS_MARK)
            site.level().setBlock(site.at(c, HeartSite.W + 2), Blocks.ORANGE_STAINED_GLASS.defaultBlockState(), Block.UPDATE_ALL);
    }

    /** Debug: jumps to a phase at that phase's starting health. */
    public void jump(String selected) {
        if (boss != null && PHASES.contains(selected)) jump(selected, phaseHealth(selected, max()));
    }

    /** Validation: how many of the Eclipse's echoes still stand. */
    int echoCount() { return (int) echoes.stream().filter(Mob::isAlive).count(); }

    /** Validation: kills every echo, as players would. */
    void killEchoes() { for (Mob m : List.copyOf(echoes)) m.kill(level); }

    boolean staggered() { return stagger > 0; }
}
