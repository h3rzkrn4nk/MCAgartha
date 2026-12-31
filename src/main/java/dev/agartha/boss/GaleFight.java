package dev.agartha.boss;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.world.puzzle.SunOpticBlock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Unsung Gale, over the Castle in the Sky. The observatory's keepers sang the sky verse to the upper
 * winds; when the singing stopped, the wind kept the verse and went wild. The fight is on the Broken Ring, the
 * castle's weathered observation ring, floating over its great tree (template castle_in_the_sky/broken_ring,
 * from dev/generators/generate_gale_ring.py): a floating disc of radius 15 with four windbreaks, three
 * sighting posts and a lantern heart. Three phases:
 * <ol>
 *   <li><b>Crosswinds</b> (100–65%): the Gale circles beyond the rim. It dives across the ring along a
 *       marked line and perches on the far rim for a moment, open to blades. Gusts blow across the ring:
 *       crouch, or shelter behind a windbreak.</li>
 *   <li><b>The Sighting</b> (65–30%): the Gale rises into a storm and is warded. Three sighting markers stand
 *       on the posts. A marker turned onto the Gale locks on for as long as it points there; with all three locked at once, the sighting
 *       pins it to the ring, open and stunned. Lightning falls on marked circles.</li>
 *   <li><b>The Eye</b> (30–0%): the Gale comes down to the centre. The ring crumbles from the rim inward, and
 *       shockwaves roll out from the eye: jump them.</li>
 * </ol>
 * Anyone blown or fallen off the ring is caught by the wind below it and thrown back on, bruised.
 */
public final class GaleFight extends ArenaBossFight {
    public static final String CROSSWINDS = "crosswinds", SIGHTING = "sighting", EYE = "eye";
    public static final List<String> PHASES = List.of(CROSSWINDS, SIGHTING, EYE);
    static final float MAX_HEALTH = 850, SIGHTING_AT = .65F, EYE_AT = .3F;

    // The Broken Ring.
    static final int RING = 15, MIN_RING = 7, BREAK_RADIUS = 7, POST_RADIUS = 11;
    static final int[] BREAK_ANGLES = {45, 135, 225, 315}, POST_ANGLES = {90, 210, 330};
    /** How far over and under the floor a crumbling band goes: down to the last of the underside, so nobody lands on it. */
    static final int BREAK_HEIGHT = 4, BREAK_DEPTH = 8;
    /** The ring as built, and where its corner sits from the centre (generate_gale_ring.py MIN). */
    static final net.minecraft.resources.Identifier TEMPLATE =
            net.minecraft.resources.Identifier.fromNamespaceAndPath(dev.agartha.Agartha.MOD_ID, "castle_in_the_sky/broken_ring");
    static final BlockPos TEMPLATE_MIN = new BlockPos(-18, -15, -17);

    // Flight: the Gale never jumps from one place to the next. Blocks per tick, and degrees per tick.
    static final double FLY_SPEED = .8, PIN_SPEED = 1.5;
    /** How far it draws back from the rim before a dive, and the small circle it keeps to in the Eye. */
    static final double DRAW_BACK = 4, EYE_CIRCLE = 1.5;

    // Falling.
    static final double CATCH_DEPTH = 5;
    static final float FALL_BRUISE = 4;
    // Crosswinds.
    static final double ORBIT = 19, ORBIT_SPEED = .012, DIVE_WIDTH = 1.5;
    static final int DIVE_CYCLE = 120, DIVE_TELEGRAPH = 30, DIVE_TICKS = 10;
    /** How long it lies on the rim after a dive: at least so long, then until someone strikes it, but no longer than the second. */
    static final int PERCH = 100, PERCH_AT_MOST = 200;
    static final float DIVE_DAMAGE = 7;
    /** From here down it dives back across the ring before it rests, and throws a second fan of blades in every round. */
    static final float ANGRY_AT = .82F;
    static final int RETURN_TELEGRAPH = 24;
    /** Wind blades: a fan of lanes thrown while it circles, the middle one at someone. */
    static final int BLADES = 5, BLADE_SPREAD = 13, BLADE_TELEGRAPH = 24, FIRST_BLADES = 80, SECOND_BLADES = 40;
    static final double BLADE_WIDTH = .8;
    static final float BLADE_DAMAGE = 5;
    // Gusts.
    static final int GUST_TELEGRAPH = 40;
    static final double GUST_PUSH = 1.4, CROUCH_FACTOR = .3, SHELTER_LENGTH = 4;
    /** What a gust of the Crosswinds cuts from those who neither crouch nor shelter. */
    static final float GUST_DAMAGE = 3;
    // The Sighting.
    static final double DRIFT = 18, DRIFT_SPEED = .005, DRIFT_HEIGHT = 8, AIM_TOLERANCE = 25, BEAM_GAP = 4;
    /** A sighting only holds while its marker points at the Gale; LOCK is the moment it takes to slip once the Gale has drifted off it. */
    static final int LOCK = 20, PINNED = 160, STRIKE_CYCLE = 42, STRIKE_TELEGRAPH = 22;
    /** Bolts besides the one under every player: some close by, some anywhere on the ring; one of each while the Gale is pinned. */
    static final int NEAR_BOLTS = 2, STRAY_BOLTS = 3;
    static final double STRIKE_RADIUS = 2;
    static final float STRIKE_DAMAGE = 6, PINNED_BONUS = 1.3F;
    // The Eye.
    static final int CRUMBLE_EVERY = 50, CRUMBLE_TELEGRAPH = 30, WAVE_CYCLE = 70, WAVE_TELEGRAPH = 20;
    static final double WAVE_SPEED = .5, WAVE_WIDTH = .7;
    static final float WAVE_DAMAGE = 6;

    private final double cx, cz;
    private final int floorBlock, feetY;

    private double angle;
    private int edge = RING;
    // Crosswinds.
    private int diveTimer = 60, diveTelegraph, diving;
    /** Ticks it has lain on the rim, from 1; 0 while it flies. */
    private int perched;
    private boolean struck, returning;
    private int bladeTelegraph;
    /** The lanes of the blades on their way: where each starts, and its direction. */
    private final List<double[]> blades = new ArrayList<>();
    private double diveX0, diveY0, diveZ0, diveX1, diveZ1;
    private final Set<UUID> diveHit = new HashSet<>();
    // Gusts.
    private int gustTimer = 100, gustTelegraph;
    private double gustX, gustZ;
    // The Sighting.
    private final int[] locked = new int[POST_ANGLES.length];
    private int pinned, strikeTimer = 60, strikeTelegraph;
    private final List<double[]> strikes = new ArrayList<>();
    // The Eye.
    private int crumbleTimer = CRUMBLE_EVERY, waveTimer = WAVE_CYCLE, waveTelegraph;
    private double wave = -1;
    private final Set<UUID> waveHit = new HashSet<>();

    /** @param centre the floor block at the middle of the ring */
    public GaleFight(ServerLevel level, BlockPos centre) {
        super(level, "The Unsung Gale", BossEvent.BossBarColor.BLUE, CROSSWINDS);
        this.cx = centre.getX() + .5;
        this.cz = centre.getZ() + .5;
        this.floorBlock = centre.getY();
        this.feetY = centre.getY() + 1;
        this.grace = 40;
    }

    // ---- Pure rules (tests) ----

    static float phaseFloor(String phase) {
        return switch (phase) { case CROSSWINDS -> MAX_HEALTH * SIGHTING_AT; case SIGHTING -> MAX_HEALTH * EYE_AT; default -> 0; };
    }

    static String nextPhase(String phase, float health) {
        if (CROSSWINDS.equals(phase) && health <= phaseFloor(CROSSWINDS) + .01F) return SIGHTING;
        if (SIGHTING.equals(phase) && health <= phaseFloor(SIGHTING) + .01F) return EYE;
        return "";
    }

    public static float phaseHealth(String phase) {
        return switch (phase) { case SIGHTING -> MAX_HEALTH * SIGHTING_AT; case EYE -> MAX_HEALTH * EYE_AT; default -> MAX_HEALTH; };
    }

    /** The directions of a fan of blades whose middle one flies along (dx, dz), a unit vector. */
    static List<double[]> fan(double dx, double dz) {
        List<double[]> out = new ArrayList<>();
        for (int i = 0; i < BLADES; i++) {
            double a = Math.toRadians((i - BLADES / 2) * BLADE_SPREAD);
            out.add(new double[]{dx * Math.cos(a) - dz * Math.sin(a), dx * Math.sin(a) + dz * Math.cos(a)});
        }
        return out;
    }

    /** Whether it leaves the rim: it always lies there long enough to be reached, and gives whoever comes the chance for a blow. */
    static boolean takesOff(int perched, boolean struck) {
        return perched >= (struck ? PERCH : PERCH_AT_MOST);
    }

    /** Offset of a feature at {@code degrees} around the ring, at {@code radius}. */
    static int[] around(int degrees, int radius) {
        double a = Math.toRadians(degrees);
        return new int[]{(int) Math.round(Math.cos(a) * radius), (int) Math.round(Math.sin(a) * radius)};
    }

    /** Whether a marker at (mx, mz) with this heading points at (tx, tz), within the tolerance. */
    static boolean aimed(double mx, double mz, int heading, double tx, double tz) {
        double[] d = MirrorHeadings.headingVector(heading);
        double dx = tx - mx, dz = tz - mz, len = Math.hypot(dx, dz);
        if (len < .1) return false;
        double cos = (dx * d[0] + dz * d[1]) / len;
        return cos >= Math.cos(Math.toRadians(AIM_TOLERANCE));
    }

    /** How far it is from (x, z) inside a circle around the origin along the unit vector (dx, dz) to the circle. */
    static double toCircle(double x, double z, double dx, double dz, double radius) {
        double along = x * dx + z * dz;
        return -along + Math.sqrt(Math.max(0, along * along - x * x - z * z + radius * radius));
    }

    /** The push of a gust on someone: crouching holds most of it off, a windbreak all of it. */
    static double push(boolean crouching, boolean sheltered) {
        if (sheltered) return 0;
        return crouching ? GUST_PUSH * CROUCH_FACTOR : GUST_PUSH;
    }

    /** Whether a shockwave at radius {@code wave} strikes someone at {@code distance} from the eye. */
    static boolean waveHits(double wave, double distance, boolean onGround) {
        return onGround && Math.abs(distance - wave) <= WAVE_WIDTH;
    }

    // ---- The ring ----

    /** Places the Broken Ring with its floor block at {@code centre}: the castle has it already, so this
     *  mends what the Eye crumbled (or adds it to a castle generated before it). Only adds blocks. */
    public static boolean build(ServerLevel level, BlockPos centre) {
        var template = level.getServer().getStructureManager().get(TEMPLATE);
        if (template.isEmpty()) return false;
        BlockPos at = centre.offset(TEMPLATE_MIN);
        // The chime stays in its frame through a mend.
        BlockState frame = level.getBlockState(centre.above());
        boolean hung = frame.hasProperty(ChimeStandBlock.HUNG) && frame.getValue(ChimeStandBlock.HUNG);
        template.get().placeInWorld(level, at, at, new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings(),
                level.getRandom(), Block.UPDATE_CLIENTS);
        BlockState after = level.getBlockState(centre.above());
        if (hung && after.hasProperty(ChimeStandBlock.HUNG)) level.setBlock(centre.above(), after.setValue(ChimeStandBlock.HUNG, true), Block.UPDATE_CLIENTS);
        return true;
    }

    /** How many blocks of the ring as built are missing at {@code centre} (0 once it is whole, -1 if unknown). */
    public static int missing(ServerLevel level, BlockPos centre) {
        var blocks = blocks(level, TEMPLATE);
        if (blocks.isEmpty()) return -1;
        BlockPos at = centre.offset(TEMPLATE_MIN);
        int missing = 0;
        for (var entry : blocks.entrySet())
            if (!level.getBlockState(at.offset(entry.getKey())).is(entry.getValue().getBlock())) missing++;
        return missing;
    }

    /** A structure template's blocks by their offset from its corner (empty if it can't be read). */
    static java.util.Map<BlockPos, BlockState> blocks(ServerLevel level, net.minecraft.resources.Identifier template) {
        var file = net.minecraft.resources.Identifier.fromNamespaceAndPath(template.getNamespace(), "structure/" + template.getPath() + ".nbt");
        var resource = level.getServer().getResourceManager().getResource(file);
        if (resource.isEmpty()) return java.util.Map.of();
        try (var input = resource.get().open()) {
            var tag = net.minecraft.nbt.NbtIo.readCompressed(input, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
            var palette = tag.getListOrEmpty("palette");
            var states = new java.util.ArrayList<BlockState>();
            for (int i = 0; i < palette.size(); i++)
                states.add(net.minecraft.nbt.NbtUtils.readBlockState(net.minecraft.core.registries.BuiltInRegistries.BLOCK, palette.getCompoundOrEmpty(i)));
            var out = new java.util.LinkedHashMap<BlockPos, BlockState>();
            for (var entry : tag.getListOrEmpty("blocks")) {
                var block = (net.minecraft.nbt.CompoundTag) entry;
                var pos = block.getListOrEmpty("pos");
                out.put(new BlockPos(pos.getIntOr(0, 0), pos.getIntOr(1, 0), pos.getIntOr(2, 0)), states.get(block.getIntOr("state", 0)));
            }
            return out;
        } catch (java.io.IOException e) {
            return java.util.Map.of();
        }
    }

    /** Whether the ring stands at {@code centre} (its lantern heart). */
    public static boolean standing(ServerLevel level, BlockPos centre) {
        return level.getBlockState(centre).is(Blocks.SEA_LANTERN);
    }

    private BlockPos centreBlock() { return BlockPos.containing(cx, floorBlock, cz); }

    private BlockPos post(int i) {
        int[] o = around(POST_ANGLES[i], POST_RADIUS);
        return centreBlock().offset(o[0], 1, o[1]);
    }

    // ---- Fight ----

    @Override protected boolean inArena(Entity entity) {
        double y = entity.getY() - feetY;
        return Math.hypot(entity.getX() - cx, entity.getZ() - cz) < RING + 8 && y > -14 && y < 24;
    }

    @Override protected Mob createBoss() {
        Phantom mob = EntityType.PHANTOM.create(level, EntitySpawnReason.EVENT);
        if (mob == null) return null;
        mob.setPhantomSize(5);
        health(mob, MAX_HEALTH);
        scale(mob, 1.6);
        mob.setNoGravity(true);
        BossPose.IDLE.apply(mob);
        mob.setCustomName(Component.literal("The Unsung Gale"));
        mob.snapTo(cx + ORBIT, feetY + 5, cz, 0, 0);
        return mob;
    }

    @Override protected boolean vulnerable() {
        return switch (phase) {
            case SIGHTING -> pinned > 0;
            default -> true;
        };
    }

    @Override protected float floor() { return phaseFloor(phase); }

    @Override protected String next() { return nextPhase(phase, boss.getHealth()); }

    @Override protected float landed(ServerPlayer attacker, float amount) {
        if (perched > 0) struck = true;
        return pinned > 0 ? amount * PINNED_BONUS : amount;
    }

    @Override public boolean use(ServerPlayer player, BlockPos pos, boolean primary) {
        if (!SIGHTING.equals(phase)) return false;
        for (int i = 0; i < POST_ANGLES.length; i++) {
            if (!post(i).equals(pos)) continue;
            setMarker(i, Math.max(0, heading(i)) + (primary ? -1 : 1));
            locked[i] = 0;
            level.playSound(null, pos, AgarthaSounds.cue("block.puzzle.turn"), net.minecraft.sounds.SoundSource.BLOCKS, 1F, 1F);
            return true;
        }
        return false;
    }

    @Override public boolean protects(BlockPos pos) {
        for (int i = 0; i < POST_ANGLES.length; i++) if (post(i).equals(pos)) return true;
        return false;
    }

    @Override public boolean guards(BlockPos pos) {
        if (protects(pos)) return true;
        return Math.hypot(pos.getX() + .5 - cx, pos.getZ() + .5 - cz) <= RING + 1 && pos.getY() >= floorBlock - 1 && pos.getY() <= floorBlock + BREAK_HEIGHT;
    }

    @Override protected void enter(String phase) {
        diveTelegraph = 0; diving = 0; perched = 0; returning = false; bladeTelegraph = 0; blades.clear(); gustTelegraph = 0; pinned = 0; strikeTelegraph = 0; strikes.clear();
        waveTelegraph = 0; wave = -1;
        bar.setName(BossPhaseMusic.title(phase, "The Unsung Gale — " + switch (phase) {
            case SIGHTING -> "The Sighting"; case EYE -> "The Eye"; default -> "Crosswinds"; }));
        switch (phase) {
            case SIGHTING -> {
                for (int i = 0; i < POST_ANGLES.length; i++) { setMarker(i, random.nextInt(8)); locked[i] = 0; }
                sound(cx, feetY + 8, cz, AgarthaSounds.cue("entity.gale.thunder"), 2F, 1F);
            }
            case EYE -> {
                clearMarkers();
                sound(cx, feetY + 2, cz, AgarthaSounds.cue("entity.gale.storm"), 2F, 1F);
            }
            default -> {}
        }
    }

    @Override protected void act() {
        catchFallers();
        if (age % 3 == 0 && !SIGHTING.equals(phase)) particle(ParticleTypes.CLOUD, boss.getX(), boss.getY() + .5, boss.getZ(), 2, 1.2, .4, 1.2, .01);
        switch (phase) {
            case SIGHTING -> sighting();
            case EYE -> eye();
            default -> crosswinds();
        }
        gusts();
        pose();
    }

    private void pose() {
        (pinned > 0 || perched > 0 ? BossPose.DOWN
                : diving > 0 ? BossPose.DIVE
                : diveTelegraph > 0 || bladeTelegraph > 0 || gustTelegraph > 0 || waveTelegraph > 0 || strikeTelegraph > 0
                ? BossPose.CHARGE : BossPose.IDLE).apply(boss);
    }

    /** Anyone below the ring is caught by the wind and thrown back on, bruised. */
    private void catchFallers() {
        for (ServerPlayer p : participants) {
            if (p.getY() >= feetY - CATCH_DEPTH) continue;
            double a = random.nextDouble() * Math.PI * 2, r = Math.min(edge - 2, 6) * random.nextDouble();
            p.teleportTo(level, cx + Math.cos(a) * r, feetY + 1, cz + Math.sin(a) * r, Set.of(), p.getYRot(), p.getXRot(), true);
            p.setDeltaMovement(0, 0, 0);
            p.resetFallDistance();
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 40, 0, false, false));
            hurtMagic(p, FALL_BRUISE);
            particle(ParticleTypes.CLOUD, p.getX(), p.getY() + .5, p.getZ(), 20, .5, .5, .5, .05);
        }
    }

    // ---- Flight ----

    /** Along a circle round the ring, facing the way it flies. */
    private void circle(double radius, double y) {
        fly(cx + Math.cos(angle) * radius, y, cz + Math.sin(angle) * radius, FLY_SPEED);
        turn(cx + Math.cos(angle + .4) * radius, cz + Math.sin(angle + .4) * radius);
    }

    /** It never hangs still in the air: with nobody to fight it ends its dive and its rest, and circles. */
    @Override protected void waiting() {
        if (pinned > 0) {
            held();
            return;
        }
        if (perched > 0 || diving > 0) {
            crosswinds();
            pose();
            return;
        }
        bladeTelegraph = 0;
        blades.clear();
        angle += ORBIT_SPEED;
        circle(ORBIT, feetY + 5);
        BossPose.IDLE.apply(boss);
    }

    // ---- Crosswinds ----

    private void crosswinds() {
        if (perched > 0) {
            fly(cx + Math.cos(angle) * (RING - 2), feetY, cz + Math.sin(angle) * (RING - 2), FLY_SPEED);
            turn(cx, cz);
            if (perched % 10 == 0) particle(ParticleTypes.CRIT, boss.getX(), boss.getY() + 1, boss.getZ(), 10, 1, .6, 1, .1);
            if (takesOff(perched++, struck)) {
                perched = 0;
                sound(boss.getX(), boss.getY(), boss.getZ(), AgarthaSounds.cue("entity.gale.flap"), 2F, 1F);
            }
            return;
        }
        if (diving > 0) {
            double t = 1 - (--diving) / (double) DIVE_TICKS;
            double fromX = boss.getX(), fromZ = boss.getZ();
            // Down to the floor within the first third.
            double drop = Math.max(0, 1 - t * 3);
            place(diveX0 + (diveX1 - diveX0) * t, feetY + .5 + (diveY0 - feetY - .5) * drop, diveZ0 + (diveZ1 - diveZ0) * t);
            sweep(fromX, fromZ);
            if (diving == 0 && angry() && !returning) {
                returning = true;
                aimDive(boss.getX(), boss.getZ(), RETURN_TELEGRAPH);
            } else if (diving == 0) {
                returning = false;
                perched = 1;
                struck = false;
                sound(boss.getX(), boss.getY(), boss.getZ(), AgarthaSounds.cue("entity.gale.exposed"), 2F, 1.2F);
                angle = Math.atan2(diveZ1 - cz, diveX1 - cx);
            }
            return;
        }
        if (diveTelegraph > 0) {
            // It draws back and up along its line all through the warning, and dives from there.
            double backX = diveX0 - diveX1, backZ = diveZ0 - diveZ1, back = DRAW_BACK / Math.max(.1, Math.hypot(backX, backZ));
            var from = new net.minecraft.world.phys.Vec3(diveX0 + backX * back, feetY + 6, diveZ0 + backZ * back);
            fly(from.x, from.y, from.z, from.distanceTo(boss.position()) / diveTelegraph);
            turn(diveX1, diveZ1);
            diveTelegraph--;
            if (diveTelegraph % 3 == 0) {
                double dx = diveX1 - diveX0, dz = diveZ1 - diveZ0, len = Math.max(.1, Math.hypot(dx, dz));
                lane(ParticleTypes.CLOUD, diveX0, feetY + .3, diveZ0, dx / len, dz / len, len, DIVE_WIDTH);
            }
            if (diveTelegraph == 0) dive();
            return;
        }
        angle += ORBIT_SPEED;
        circle(ORBIT, feetY + 5 + Math.sin(age * .05));
        blades();
        if (--diveTimer > 0 || gustTelegraph > 0 || bladeTelegraph > 0) return;
        diveTimer = DIVE_CYCLE;
        // From the Gale's side of the ring.
        aimDive(cx + Math.cos(angle) * (RING + 2), cz + Math.sin(angle) * (RING + 2), DIVE_TELEGRAPH);
    }

    private boolean angry() {
        return boss.getHealth() <= MAX_HEALTH * ANGRY_AT;
    }

    /** Marks a dive from (x, z) through someone to the far rim. */
    private void aimDive(double x, double z, int telegraph) {
        ServerPlayer target = randomParticipant();
        if (target == null) return;
        double dx = target.getX() - boss.getX(), dz = target.getZ() - boss.getZ(), len = Math.hypot(dx, dz);
        if (len < 1) { // Right on top of it: across the middle.
            dx = cx - x; dz = cz - z; len = Math.max(.1, Math.hypot(dx, dz));
        }
        dx /= len; dz /= len;
        diveX0 = x;
        diveZ0 = z;
        double[] far = rimCrossing(diveX0, diveZ0, dx, dz);
        diveX1 = far[0];
        diveZ1 = far[1];
        diveTelegraph = telegraph;
        zones.mark(DangerZone.lane(DangerZone.Kind.DANGER, diveX0, feetY, diveZ0, Math.atan2(diveZ1 - diveZ0, diveX1 - diveX0),
                Math.hypot(diveX1 - diveX0, diveZ1 - diveZ0), DIVE_WIDTH, telegraph).holding(DIVE_TICKS));
        sound(boss.getX(), boss.getY(), boss.getZ(), AgarthaSounds.cue("entity.gale.dive_warn"), 2F, 1F);
    }

    /** While it circles it beats blades of wind across the ring: a fan of lanes with room to stand between them. A windbreak stops them. */
    private void blades() {
        if (bladeTelegraph > 0) {
            if (--bladeTelegraph % 4 == 0)
                for (double[] b : blades) line(ParticleTypes.CLOUD, b[0], feetY + .3, b[1], b[0] + b[2] * ORBIT * 1.8, feetY + .3, b[1] + b[3] * ORBIT * 1.8, 1.5);
            if (bladeTelegraph > 0) return;
            sound(boss.getX(), boss.getY(), boss.getZ(), AgarthaSounds.cue("entity.gale.gust"), 2F, 1.6F);
            Set<UUID> hit = new HashSet<>();
            for (double[] b : blades) {
                for (double at = 3; at < ORBIT * 1.8; at += 2.5) particle(ParticleTypes.SWEEP_ATTACK, b[0] + b[2] * at, feetY + 1, b[1] + b[3] * at, 1, 0, 0, 0, 0);
                for (ServerPlayer p : List.copyOf(participants)) {
                    if (p.getY() > feetY + 2.5 || segmentDistance(p.getX(), p.getZ(), b[0], b[1], b[2], b[3], ORBIT * 1.8) > BLADE_WIDTH) continue;
                    boolean sheltered = false;
                    for (int[] o : shelters()) sheltered |= sheltered(p.getX(), p.getZ(), cx + o[0], cz + o[1], b[2], b[3]);
                    if (!sheltered && hit.add(p.getUUID())) hurt(p, BLADE_DAMAGE);
                }
            }
            blades.clear();
            return;
        }
        if (diveTimer != FIRST_BLADES && !(diveTimer == SECOND_BLADES && angry())) return;
        ServerPlayer target = randomParticipant();
        if (target == null) return;
        double x = boss.getX(), z = boss.getZ(), dx = target.getX() - x, dz = target.getZ() - z, len = Math.max(.1, Math.hypot(dx, dz));
        for (double[] d : fan(dx / len, dz / len)) {
            blades.add(new double[]{x, z, d[0], d[1]});
            zones.mark(DangerZone.lane(DangerZone.Kind.DANGER, x, feetY, z, Math.atan2(d[1], d[0]), ORBIT * 1.8, BLADE_WIDTH, BLADE_TELEGRAPH));
        }
        bladeTelegraph = BLADE_TELEGRAPH;
        sound(x, boss.getY(), z, AgarthaSounds.cue("entity.gale.gust_warn"), 2F, 1.5F);
    }

    /** Where a line from (x, z) along (dx, dz) leaves the ring on the far side. */
    private double[] rimCrossing(double x, double z, double dx, double dz) {
        double px = x - cx, pz = z - cz, r = RING - 1, b = px * dx + pz * dz, c = px * px + pz * pz - r * r;
        double t = -b + Math.sqrt(Math.max(0, b * b - c));
        return new double[]{x + dx * t, z + dz * t};
    }

    private void dive() {
        diving = DIVE_TICKS;
        diveHit.clear();
        diveX0 = boss.getX();
        diveY0 = boss.getY();
        diveZ0 = boss.getZ();
        sound(diveX0, feetY, diveZ0, AgarthaSounds.cue("entity.gale.dive"), 2F, 1F);
    }

    /** Strikes whoever the Gale passed over this tick, so a blow lands when its body does. */
    private void sweep(double fromX, double fromZ) {
        double dx = boss.getX() - fromX, dz = boss.getZ() - fromZ, len = Math.max(.1, Math.hypot(dx, dz));
        dx /= len; dz /= len;
        for (ServerPlayer p : List.copyOf(participants)) {
            if (segmentDistance(p.getX(), p.getZ(), fromX, fromZ, dx, dz, len) > DIVE_WIDTH || p.getY() > feetY + 3) continue;
            if (!diveHit.add(p.getUUID())) continue;
            hurt(p, DIVE_DAMAGE);
            p.push(-dz * .9, .35, dx * .9);
            p.hurtMarked = true;
        }
    }

    // ---- Gusts ----

    private int gustCycle() {
        return switch (phase) { case SIGHTING -> 220; case EYE -> 200; default -> 160; };
    }

    private void gusts() {
        if (gustTelegraph > 0) {
            gustTelegraph--;
            if (gustTelegraph % 2 == 0)
                for (int i = 0; i < 6; i++) {
                    double side = (random.nextDouble() * 2 - 1) * edge, sx = cx - gustX * (edge + 2) - gustZ * side, sz = cz - gustZ * (edge + 2) + gustX * side;
                    level.sendParticles(ParticleTypes.CLOUD, sx, feetY + .5 + random.nextDouble() * 2, sz, 0, gustX, 0, gustZ, .6);
                }
            if (gustTelegraph == 0) gust();
            return;
        }
        // No gust keeps anyone from reaching it on the rim, and none blows them off just as it leaves.
        if (perched > 0) {
            gustTimer = Math.max(gustTimer, 40);
            return;
        }
        if (--gustTimer > 0 || diveTelegraph > 0 || diving > 0) return;
        gustTimer = gustCycle();
        double a = random.nextDouble() * Math.PI * 2;
        gustX = Math.cos(a);
        gustZ = Math.sin(a);
        gustTelegraph = GUST_TELEGRAPH;
        for (int[] o : shelters()) zones.mark(DangerZone.lane(DangerZone.Kind.SAFE, cx + o[0], feetY, cz + o[1], a, SHELTER_LENGTH, SunwardenFight.SHADE, GUST_TELEGRAPH));
        sound(cx, feetY + 2, cz, AgarthaSounds.cue("entity.gale.gust_warn"), 1.5F, 1F);
    }

    /** The windbreaks still standing, as offsets from the centre. */
    private List<int[]> shelters() {
        List<int[]> out = new ArrayList<>();
        for (int degrees : BREAK_ANGLES) {
            int[] o = around(degrees, BREAK_RADIUS);
            if (!level.getBlockState(centreBlock().offset(o[0], 1, o[1])).isAir()) out.add(o);
        }
        return out;
    }

    /** Whether a windbreak at (bx, bz) shelters a point from a wind along the unit vector (wx, wz). */
    static boolean sheltered(double x, double z, double bx, double bz, double wx, double wz) {
        return SunwardenFight.shaded(x - wx * 30, z - wz * 30, x, z, bx, bz) && Math.hypot(x - bx, z - bz) < SHELTER_LENGTH;
    }

    private void gust() {
        sound(cx, feetY + 2, cz, AgarthaSounds.cue("entity.gale.gust"), 2F, 1F);
        for (ServerPlayer p : participants) {
            // The wind comes from far upwind: a windbreak between shelters.
            boolean sheltered = false;
            for (int[] o : shelters()) sheltered |= sheltered(p.getX(), p.getZ(), cx + o[0], cz + o[1], gustX, gustZ);
            double strength = push(p.isShiftKeyDown(), sheltered);
            if (strength <= 0) continue;
            if (CROSSWINDS.equals(phase) && !p.isShiftKeyDown()) hurt(p, GUST_DAMAGE);
            p.push(gustX * strength, .25, gustZ * strength);
            p.hurtMarked = true;
        }
    }

    // ---- The Sighting ----

    private int heading(int i) {
        BlockState state = level.getBlockState(post(i));
        if (!state.is(AgarthaBlocks.SUN_TEMPLE_MIRROR.get())) return -1;
        return MirrorHeadings.heading(state.getValue(SunOpticBlock.FACING), state.getValue(SunOpticBlock.DIAGONAL));
    }

    private void setMarker(int i, int heading) {
        level.setBlock(post(i), AgarthaBlocks.SUN_TEMPLE_MIRROR.get().defaultBlockState()
                .setValue(SunOpticBlock.FACING, MirrorHeadings.headingFacing(heading))
                .setValue(SunOpticBlock.DIAGONAL, MirrorHeadings.headingDiagonal(heading)), Block.UPDATE_ALL);
    }

    /** For the validator: turns every marker to where the Gale will be in {@code ticks}, the way a player does. */
    void aimAhead(ServerPlayer player, int ticks) {
        double a = angle + DRIFT_SPEED * ticks, x = cx + Math.cos(a) * DRIFT, z = cz + Math.sin(a) * DRIFT;
        for (int i = 0; i < POST_ANGLES.length; i++)
            for (int turns = 0; turns < 8 && !aimed(post(i).getX() + .5, post(i).getZ() + .5, heading(i), x, z); turns++) use(player, post(i), false);
    }

    private void clearMarkers() {
        for (int i = 0; i < POST_ANGLES.length; i++)
            if (level.getBlockState(post(i)).is(AgarthaBlocks.SUN_TEMPLE_MIRROR.get())) level.setBlock(post(i), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }

    /** Pinned to the ring, until it tears free. */
    private void held() {
        fly(cx + Math.cos(angle) * 8, feetY, cz + Math.sin(angle) * 8, PIN_SPEED);
        turn(cx, cz);
        if (--pinned == 0) {
            sound(boss.getX(), boss.getY(), boss.getZ(), AgarthaSounds.cue("entity.gale.thunder"), 1.5F, 1.15F);
            for (int i = 0; i < POST_ANGLES.length; i++) { setMarker(i, random.nextInt(8)); locked[i] = 0; }
        } else if (pinned % 8 == 0) {
            particle(ParticleTypes.ELECTRIC_SPARK, boss.getX(), boss.getY() + 1, boss.getZ(), 4, .6, .4, .6, .1);
        }
    }

    private void sighting() {
        if (pinned > 0) {
            held();
            strikes();
            return;
        }
        angle += DRIFT_SPEED;
        circle(DRIFT, feetY + DRIFT_HEIGHT + Math.sin(age * .04));
        // A wisp behind it, no more: it has to be seen to be sighted.
        if (age % 10 == 0) particle(ParticleTypes.CLOUD, boss.getX() - Math.cos(angle + Math.PI / 2) * 4, boss.getY() + .5, boss.getZ() - Math.sin(angle + Math.PI / 2) * 4, 2, .8, .3, .8, .01);
        int lockedCount = 0;
        for (int i = 0; i < POST_ANGLES.length; i++) {
            BlockPos post = post(i);
            int heading = heading(i);
            double mx = post.getX() + .5, mz = post.getZ() + .5;
            if (heading >= 0 && aimed(mx, mz, heading, boss.getX(), boss.getZ())) {
                if (locked[i] == 0) sound(mx, post.getY(), mz, AgarthaSounds.cue("entity.gale.lock"), 1.5F, 1F);
                locked[i] = LOCK;
            }
            if (locked[i] > 0) {
                locked[i]--;
                lockedCount++;
                if (age % 5 == 0) {
                    // Ends short of the Gale, so that three of them don't cover it.
                    double share = Math.max(0, 1 - BEAM_GAP / Math.max(1, Math.hypot(boss.getX() - mx, boss.getZ() - mz)));
                    line(ParticleTypes.END_ROD, mx, post.getY() + .6, mz, mx + (boss.getX() - mx) * share,
                            post.getY() + .6 + (boss.getY() + 1 - post.getY() - .6) * share, mz + (boss.getZ() - mz) * share, 2);
                }
            } else if (heading >= 0 && age % 6 == 0) {
                // Up to where the Gale will pass, so that a marker can be set ahead of it.
                double[] d = MirrorHeadings.headingVector(heading);
                double reach = toCircle(mx - cx, mz - cz, d[0], d[1], DRIFT);
                line(ParticleTypes.WAX_OFF, mx, post.getY() + .6, mz, mx + d[0] * reach, feetY + DRIFT_HEIGHT + 1, mz + d[1] * reach, 1.5);
            }
        }
        if (lockedCount == POST_ANGLES.length) {
            pinned = PINNED;
            angle = Math.atan2(boss.getZ() - cz, boss.getX() - cx);
            sound(boss.getX(), boss.getY(), boss.getZ(), AgarthaSounds.cue("entity.gale.exposed"), 2F, 1F);
            return;
        }
        strikes();
    }

    private void strikes() {
        if (strikeTelegraph > 0) {
            strikeTelegraph--;
            if (strikeTelegraph % 3 == 0)
                for (double[] s : strikes) ring(ParticleTypes.ELECTRIC_SPARK, s[0], feetY + .1, s[1], STRIKE_RADIUS);
            if (strikeTelegraph > 0) return;
            for (double[] s : strikes) {
                LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level, EntitySpawnReason.EVENT);
                if (bolt != null) {
                    bolt.setVisualOnly(true);
                    bolt.snapTo(s[0], feetY, s[1], 0, 0);
                    level.addFreshEntity(bolt);
                }
                for (ServerPlayer p : participants)
                    if (Math.hypot(p.getX() - s[0], p.getZ() - s[1]) <= STRIKE_RADIUS && p.getY() < feetY + 4) hurtMagic(p, STRIKE_DAMAGE);
            }
            strikes.clear();
            return;
        }
        if (--strikeTimer > 0) return;
        strikeTimer = STRIKE_CYCLE;
        for (ServerPlayer p : participants) strikes.add(new double[]{p.getX(), p.getZ()});
        for (int i = 0; i < (pinned > 0 ? 1 : NEAR_BOLTS); i++) {
            ServerPlayer near = randomParticipant();
            if (near != null) bolt(near.getX(), near.getZ(), STRIKE_RADIUS * 1.75 + random.nextDouble() * 3);
        }
        for (int i = 0; i < (pinned > 0 ? 1 : STRAY_BOLTS); i++) bolt(cx, cz, Math.sqrt(random.nextDouble()) * (edge - 2));
        strikeTelegraph = STRIKE_TELEGRAPH;
        for (double[] s : strikes) zones.mark(DangerZone.disc(DangerZone.Kind.DANGER, s[0], feetY, s[1], STRIKE_RADIUS, STRIKE_TELEGRAPH));
        sound(cx, feetY + 4, cz, AgarthaSounds.cue("entity.gale.strike_warn"), 1F, 1F);
    }

    /** Another bolt, somewhere at this distance from (x, z), if that is on the ring. */
    private void bolt(double x, double z, double distance) {
        double a = random.nextDouble() * Math.PI * 2;
        x += Math.cos(a) * distance;
        z += Math.sin(a) * distance;
        if (Math.hypot(x - cx, z - cz) < edge) strikes.add(new double[]{x, z});
    }

    // ---- The Eye ----

    private void eye() {
        fly(cx + Math.cos(age * .06) * EYE_CIRCLE, feetY + 1.5 + Math.sin(age * .1) * .5, cz + Math.sin(age * .06) * EYE_CIRCLE, FLY_SPEED);
        watchNearest();
        if (age % 2 == 0) {
            double a = age * .3;
            particle(ParticleTypes.CLOUD, cx + Math.cos(a) * 2, feetY + 1, cz + Math.sin(a) * 2, 2, .2, .6, .2, .02);
        }
        // The rim breaks away, one band at a time, down to the inner floor.
        if (edge > MIN_RING) {
            if (crumbleTimer == CRUMBLE_TELEGRAPH) {
                zones.mark(DangerZone.ring(DangerZone.Kind.DANGER, cx, feetY, cz, edge - .5, edge + .5, CRUMBLE_TELEGRAPH));
                sound(cx, feetY, cz, AgarthaSounds.cue("entity.gale.crumble_warn"), 1.5F, 1F);
            }
            if (crumbleTimer <= CRUMBLE_TELEGRAPH && crumbleTimer % 4 == 0) {
                BlockParticleOption dust = new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.CRACKED_STONE_BRICKS.defaultBlockState());
                ring(dust, cx, feetY + .2, cz, edge - .3);
            }
            if (--crumbleTimer <= 0) {
                crumbleTimer = CRUMBLE_EVERY;
                crumble();
            }
        }
        // Shockwaves roll out from the eye.
        if (wave >= 0) {
            wave += WAVE_SPEED;
            ring(ParticleTypes.CLOUD, cx, feetY + .3, cz, wave);
            for (ServerPlayer p : participants) {
                double d = Math.hypot(p.getX() - cx, p.getZ() - cz);
                if (waveHit.contains(p.getUUID()) || !waveHits(wave, d, p.onGround())) continue;
                waveHit.add(p.getUUID());
                hurt(p, WAVE_DAMAGE);
                if (d > .1) { p.push((p.getX() - cx) / d * .8, .3, (p.getZ() - cz) / d * .8); p.hurtMarked = true; }
            }
            if (wave > edge + 1) wave = -1;
            return;
        }
        if (waveTelegraph > 0) {
            if (--waveTelegraph % 4 == 0) particle(ParticleTypes.CLOUD, cx, feetY + 1, cz, 10, 1, .5, 1, .1);
            if (waveTelegraph == 0) {
                wave = 1;
                zones.mark(DangerZone.ring(DangerZone.Kind.JUMP, cx, feetY, cz, wave - WAVE_WIDTH, wave + WAVE_WIDTH, 0)
                        .rolling(WAVE_SPEED, (int) Math.ceil((edge + 1 - wave) / WAVE_SPEED)));
                waveHit.clear();
                sound(cx, feetY, cz, AgarthaSounds.cue("entity.gale.shockwave"), 2F, 1F);
            }
            return;
        }
        if (--waveTimer > 0) return;
        waveTimer = WAVE_CYCLE;
        waveTelegraph = WAVE_TELEGRAPH;
        zones.mark(DangerZone.disc(DangerZone.Kind.JUMP, cx, feetY, cz, 1 + WAVE_WIDTH, WAVE_TELEGRAPH));
        sound(cx, feetY + 1, cz, AgarthaSounds.cue("entity.gale.inhale"), 2F, 1F);
    }

    private void crumble() {
        int old = edge--;
        BlockPos c = centreBlock();
        for (int dx = -old; dx <= old; dx++)
            for (int dz = -old; dz <= old; dz++) {
                double r = Math.hypot(dx, dz);
                if (r <= edge + .5 || r > old + .5) continue;
                for (int y = -BREAK_DEPTH; y <= BREAK_HEIGHT; y++) {
                    BlockPos pos = c.offset(dx, y, dz);
                    BlockState state = level.getBlockState(pos);
                    if (state.isAir() || state.is(AgarthaBlocks.SUN_TEMPLE_MIRROR.get())) continue;
                    if (y == 0 && random.nextInt(3) == 0) level.levelEvent(2001, pos, Block.getId(state));
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        sound(cx, feetY, cz, AgarthaSounds.cue("entity.gale.crumble"), 2F, 1F);
    }

    @Override protected void finish(boolean victory) {
        clearMarkers();
        if (victory && boss != null) {
            particle(ParticleTypes.CLOUD, boss.getX(), boss.getY() + 1, boss.getZ(), 80, 2, 1, 2, .2);
            sound(boss.getX(), boss.getY(), boss.getZ(), AgarthaSounds.cue("entity.gale.defeat"), 2F, 1F);
        } else if (boss != null) {
            // Off it goes.
            particle(ParticleTypes.CLOUD, boss.getX(), boss.getY() + 1, boss.getZ(), 60, 2, 1, 2, .1);
            sound(boss.getX(), boss.getY(), boss.getZ(), AgarthaSounds.cue("entity.gale.flap"), 2F, .8F);
        }
    }

    public int edge() { return edge; }
}
