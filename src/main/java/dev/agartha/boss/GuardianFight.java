package dev.agartha.boss;

import dev.agartha.registry.AgarthaSounds;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import java.util.ArrayList;
import java.util.List;

/** Server-side, solo prototype. The session manager owns transfer and outcome settlement. */
public final class GuardianFight {
    private static final String ASTRAL = "astral_trials", FORMS = "guardian_forms", FINAL = "collapsing_threshold";
    /** Ticks over which the collapsing threshold's safe ring shrinks to its smallest size. */
    private static final int COLLAPSE_SHRINK_TICKS = 2400;
    private static final int PHASE_EXPOSURE_TICKS=110;
    static final int PHASE_EXPOSURE_TICKS_FOR_TEST=PHASE_EXPOSURE_TICKS;
    private static final double ASTRAL_CURRENT_PUSH=.10;
    /** All Guardian damage to the player is scaled by this. */
    static final float DAMAGE_SCALE=.85F;
    /** Added to every attack hit after scaling: half a heart, the same on every difficulty. */
    static final float BONUS_DAMAGE=1F;
    private static final int FLOOR_FIRE_RADIUS=29;
    /** 438 until 2.0.5.2, raised by 70% when spells began to cost Vril in the fight again. */
    static final float MAX_HEALTH=1000;
    /** Every landed hit is divided by this, so the Guardian lasts as long as 1,150 health would:
     *  Minecraft caps the real pool at 1,024. */
    static final float TOUGHNESS=1.15F;
    /** Astral runs from full health to 75%, the forms to 45%, the collapsing threshold to the end. */
    static final float FORMS_START=.75F, FINAL_START=.45F;
    /** At or below these shares of health the threshold volleys mix 1–2, then 2–3 random spells. Each is
     *  also a threshold a hit can't pass: the hit stops there and the exposure window ends. */
    static final float DESPERATE=.30F, LAST_STAND=.12F;
    /** Attack cycle lengths and telegraph durations, in ticks. */
    static final int ASTRAL_CYCLE=80, FORMS_CYCLE=45, COLLAPSE_CYCLE=65;
    static final int TELEGRAPH=22, FORMS_TELEGRAPH=22;
    /** A five-block slam still needs room to sprint clear after reacting. */
    static final int SENTINEL_TELEGRAPH=25, WATER_VOLLEY_TELEGRAPH=26;
    /** The astral current channels a little longer than the other attacks. */
    static final int ASTRAL_TELEGRAPH=25;
    /** Collapsing water (rain) winds up longer and repeats less often than the other forms. */
    static final int WATER_FORM_CYCLE=60, WATER_FORM_TELEGRAPH=31;
    /** Radius of one astral current, and how far extra currents sit from the first. */
    static final double ASTRAL_RADIUS=3.0, ASTRAL_EXTRA_MIN=5.0, ASTRAL_EXTRA_MAX=7.0;
    /** Telegraph looks; each attack reads differently. */
    /** How often the Guardian intones. */
    private static final int VOICE_TICKS=340;
    enum Style { ASTRAL, SENTINEL, REFLECTION, WATER, COLLAPSE }
    static final int PLATFORM_LIFETIME=180, PLATFORM_GRACE=240;
    /** After the intro the Guardian holds still this long before its first attack (3 s). */
    static final int START_GRACE=60;
    private int graceTicks=START_GRACE;
    private final UUID owner;
    private final BlockPos origin;
    private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.empty(),
            BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
    private String phase;
    private ServerLevel level;
    private Mob guardian;
    private DangerZones zones;
    private final List<BlockPos> platforms = new ArrayList<>();
    private final List<BlockPos> floorFire = new ArrayList<>();
    private boolean floorBurning;
    private UUID guardianId;
    private int age, dodges, formsSeen, phaseDodges, vulnerabilityTicks, requiredDodges;
    private int platformAge, ticksWithoutPlatform;
    private boolean exposureHit;
    private double markedX, markedZ;
    private final double[][] currents=new double[3][2];
    private int currentCount;
    private String outcome = "";

    public GuardianFight(ServerPlayer owner, BlockPos origin, String startingPhase) {
        this.owner = owner.getUUID();
        this.origin = origin.immutable();
        this.phase = normalize(startingPhase);
    }

    private static String normalize(String value) {
        return FORMS.equals(value) || FINAL.equals(value) ? value : ASTRAL;
    }

    // Pure mechanics hooks, kept package-visible for focused boundary tests.
    static float phaseHealth(String phase) {
        return FINAL.equals(phase) ? MAX_HEALTH*FINAL_START : FORMS.equals(phase) ? MAX_HEALTH*FORMS_START : MAX_HEALTH;
    }

    static String nextPhase(String phase, float health, int dodges, int formsSeen) {
        if (ASTRAL.equals(phase) && health <= phaseHealth(FORMS) && dodges >= 3) return FORMS;
        if (FORMS.equals(phase) && health <= phaseHealth(FINAL) && (formsSeen & 7) == 7) return FINAL;
        return "";
    }

    static int visualPhase(String phase,int age) {
        if(ASTRAL.equals(phase)) return 1;
        if(FORMS.equals(phase)) return 2+(age/180)%3;
        return 4;
    }

    static boolean dodgeGated(String phase) { return ASTRAL.equals(phase) || FORMS.equals(phase) || FINAL.equals(phase); }
    static boolean attacksPaused(String phase,int vulnerabilityTicks) {
        return dodgeGated(phase) && vulnerabilityTicks>0;
    }
    static boolean phaseDamageAllowed(String phase,int vulnerabilityTicks) {
        return !dodgeGated(phase) || vulnerabilityTicks>0;
    }
    static int minimumDodges(String phase) { return FINAL.equals(phase)?4:FORMS.equals(phase)?5:4; }
    static int maximumDodges(String phase) { return FINAL.equals(phase)?7:FORMS.equals(phase)?8:7; }
    static boolean exposureReady(String phase,int successfulDodges,int required) {
        return dodgeGated(phase) && successfulDodges>=required;
    }
    static float facingYaw(double dx,double dz) { return (float)(Math.toDegrees(Math.atan2(dz,dx))-90); }
    static double repulsionStrength(String phase,double distance) {
        if(distance>=4.0 || distance<=0) return 0;
        double base=FINAL.equals(phase)?.012:FORMS.equals(phase)?.011:.005;
        return base*(.5+.5*(1-distance/4.0));
    }
    static double astralCurrentPush(int age) { return age/120%2==0?ASTRAL_CURRENT_PUSH:-ASTRAL_CURRENT_PUSH; }

    /** The health a hit can't take the Guardian below in this phase: the next phase's start, or in the
     *  collapsing threshold the next of the desperate and last-stand thresholds, then 0. */
    static float phaseFloor(String phase, float health) {
        if (ASTRAL.equals(phase)) return phaseHealth(FORMS);
        if (FORMS.equals(phase)) return phaseHealth(FINAL);
        for (float share : new float[] {DESPERATE, LAST_STAND}) {
            if (health > MAX_HEALTH * share + .01F) return MAX_HEALTH * share;
        }
        return 0;
    }

    static float limitPhaseDamage(String phase, float health, float amount) {
        return Math.max(0, Math.min(amount, health - phaseFloor(phase, health)));
    }

    /** Whether a hit of {@code amount} reaches the next threshold (no overkill: it stops there). */
    static boolean reachesThreshold(String phase, float health, float amount) {
        float floor = phaseFloor(phase, health);
        return floor > 0 && amount >= health - floor;
    }

    /** Whether the Guardian is guarded right now: spells then pass it by entirely. */
    public boolean shielded() { return guardian != null && !phaseDamageAllowed(phase, vulnerabilityTicks); }

    public float limitedDamage(Entity entity, float amount) {
        if (!owns(entity) || guardian == null) return amount;
        if(!phaseDamageAllowed(phase,vulnerabilityTicks)) return 0;
        amount /= TOUGHNESS;
        float health = guardian.getHealth();
        float dealt = limitPhaseDamage(phase, health, amount);
        if(dealt>0) exposureHit=true;
        // Reaching a threshold ends the exposure at once: the next stretch needs its own dodges.
        if(dealt>0 && dodgeGated(phase) && reachesThreshold(phase, health, amount)) endExposure();
        return dealt;
    }

    private int lastDeflect=-100;

    /** A hit while guarded: sparks where it landed, a shell flash around the Guardian and a dull clang. */
    public void deflected(net.minecraft.world.damagesource.DamageSource source) {
        if(level==null || guardian==null || age-lastDeflect<4) return;
        lastDeflect=age;
        net.minecraft.world.phys.Vec3 from=source.getSourcePosition();
        double gx=guardian.getX(),gy=guardian.getY()+1.4,gz=guardian.getZ();
        double hx=gx,hz=gz;
        if(from!=null) {
            double dx=from.x-gx,dz=from.z-gz,len=Math.max(.01,Math.hypot(dx,dz));
            hx=gx+dx/len*1.1; hz=gz+dz/len*1.1;
        }
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK,hx,gy,hz,18,.15,.35,.15,.25);
        for(int i=0;i<16;i++) {
            double a=i*Math.PI/8;
            level.sendParticles(ParticleTypes.END_ROD,gx+Math.cos(a)*1.3,gy+(i%2)*.8-.2,gz+Math.sin(a)*1.3,1,0,0,0,0);
        }
        level.playSound(null,hx,gy,hz,AgarthaSounds.cue("entity.boss.deflect"),net.minecraft.sounds.SoundSource.HOSTILE,.5F,1F);
    }

    /** A hit that hurt: a burst from the core, damage hearts scaled to the damage, and a crack. */
    public void wounded(float amount) {
        if(level==null || guardian==null) return;
        double x=guardian.getX(),y=guardian.getY()+1.6,z=guardian.getZ();
        level.sendParticles(ParticleTypes.DAMAGE_INDICATOR,x,y,z,Math.clamp(Math.round(amount/2),2,12),.4,.4,.4,.2);
        level.sendParticles(ParticleTypes.CRIT,x,y,z,24,.4,.5,.4,.4);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,x,y,z,10,.3,.3,.3,.08);
        level.playSound(null,x,y,z,voice("hurt"),net.minecraft.sounds.SoundSource.HOSTILE,1.6F,1F);
        level.playSound(null,x,y,z,net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_CRIT,net.minecraft.sounds.SoundSource.PLAYERS,1F,.9F);
    }

    public String phase() { return phase; }
    /** Texture phase 1–4, sent to the owner's client in the dream state. */
    public int visualPhase() { return visualPhase(phase,age); }
    public UUID ownerId() { return owner; }

    public boolean start(ServerLevel level) {
        if (this.level != null) return false;
        this.level = level;
        if (!spawn()) { this.level = null; return false; }
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(owner);
        if (player != null && player.level() == level) {
            bar.addPlayer(player);
            announce(player);
        }
        return true;
    }

    private boolean spawn() {
        Mob mob = EntityType.IRON_GOLEM.create(level, EntitySpawnReason.COMMAND);
        if (mob == null) return false;
        mob.setPos(origin.getX() + 0.5, origin.getY() + 1, origin.getZ() + (FINAL.equals(phase) ? 0.5 : 8.5));
        ServerPlayer player=level.getServer().getPlayerList().getPlayer(owner);
        if(player!=null) {
            double dx=player.getX()-mob.getX(),dz=player.getZ()-mob.getZ();
            float yaw=facingYaw(dx,dz);
            mob.setYRot(yaw);mob.setYHeadRot(yaw);mob.setYBodyRot(yaw);mob.yRotO=yaw;
        } else {
            mob.setYRot(180);mob.setYHeadRot(180);mob.setYBodyRot(180);mob.yRotO=180;
        }
        mob.setNoAi(true);
        mob.setSilent(true);
        mob.setPersistenceRequired();
        mob.addTag("agartha_dream_guardian");
        mob.addTag("agartha_dream_owner_" + owner);
        mob.setCustomName(Component.empty());
        mob.setCustomNameVisible(false);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(MAX_HEALTH);
        mob.setHealth(phaseHealth(phase));
        // Never flagged invulnerable: guarded hits must reach the damage event so they can be deflected visibly.
        mob.setInvulnerable(false);
        if (!level.addFreshEntity(mob)) return false;
        guardian = mob;
        zones = new DangerZones(level, mob.getId());
        guardianId = mob.getUUID();
        rollDodgeRequirement();
        return true;
    }

    /** Resets the selected phase, including its health and all attack timers. */
    public void phase(ServerPlayer player, String selected) {
        if (!owner.equals(player.getUUID()) || level == null || player.level() != level) return;
        phase = normalize(selected);
        age = dodges = formsSeen = 0;
        phaseDodges=vulnerabilityTicks=0;
        // age restarts, so the deflect throttle must too, or guarded hits stay silent for a while.
        lastDeflect=-100;
        ticksWithoutPlatform=platformAge=0;
        outcome = "";
        extinguishFloor();
        clearPlatforms();
        if (zones != null) zones.clear();
        if (guardian != null) guardian.discard();
        guardian = null;
        guardianId = null;
        if (!spawn()) { outcome = "guardian_spawn_failed"; return; }
        bar.addPlayer(player);
        announce(player);
        sound(guardian.getX(),guardian.getZ(),voice("phase"),1.8F,1F);
    }

    public boolean owns(Entity entity) {
        return entity != null && guardianId != null && guardianId.equals(entity.getUUID());
    }

    public String tick(ServerPlayer player, int runTicks) {
        if (!outcome.isEmpty()) return outcome;
        if (level == null || !owner.equals(player.getUUID()) || player.level() != level) return "invalid_session";
        if (!player.isAlive()) return outcome = "defeated";
        double dx = player.getX() - (origin.getX() + 0.5), dz = player.getZ() - (origin.getZ() + 0.5);
        double radius = Math.sqrt(dx * dx + dz * dz);
        if (player.getY() < origin.getY() - 5 || radius > DreamArena.GUARDIAN_RADIUS+.5 || player.getY() > origin.getY() + 24)
            return outcome = "left_arena";
        if (guardian == null) return outcome = "guardian_lost";
        if (!guardian.isAlive() && guardian.getHealth() <= 0) {
            if (FINAL.equals(phase)) {
                sound(guardian.getX(),guardian.getZ(),voice("death"),2F,1F);
                return outcome = "success";
            }
            return outcome = "guardian_lost";
        }
        if (guardian.isRemoved()) return outcome = "guardian_lost";
        // The Guardian never burns: not from the floor fire, fire-aspect blades or flame arrows.
        if(guardian.getRemainingFireTicks()>0 || guardian.isOnFire()) guardian.clearFire();
        glow(runTicks);
        if(vanished>0 && --vanished==0) guardian.setInvisible(false);
        // Between its casts it turns to watch the player.
        if(BossPose.of(guardian)!=BossPose.CHARGE && vulnerabilityTicks==0) ArenaBossFight.turn(guardian,player.getX(),player.getZ());
        if(graceTicks>0) {
            // A short calm after the intro: the Guardian only turns to watch, the floor timer does not run.
            graceTicks--;
            face(player.getX(),player.getZ());
            syncAppearance();
            bar.setProgress(Math.max(0, Math.min(1, guardian.getHealth() / guardian.getMaxHealth())));
            return outcome;
        }
        age++;
        if(age%VOICE_TICKS==0) sound(guardian.getX(),guardian.getZ(),voice("ambient"),1.2F,1F);
        if(FINAL.equals(phase)) holdCenter(player);
        // The Sentinel form teleports itself, between casts (see forms).
        else if(age%300==0 && vulnerabilityTicks==0 && !sentinelForm()) teleportGuardian(player,25);
        if(!platforms.isEmpty() && ++platformAge>=PLATFORM_LIFETIME) clearPlatforms();
        syncAppearance();
        updateVulnerability(player);
        bar.setProgress(Math.max(0, Math.min(1, guardian.getHealth() / guardian.getMaxHealth())));
        if (ASTRAL.equals(phase)) astral(player);
        else if (FORMS.equals(phase)) forms(player);
        else collapse(player, radius);
        if(outcome.isEmpty() && level!=null && player.level()==level) repelPlayer(player);
        return outcome;
    }

    private void updateVulnerability(ServerPlayer player) {
        if(!dodgeGated(phase) || vulnerabilityTicks<=0) return;
        // An exposed core glows in the Guardian's chest for the whole window.
        if(vulnerabilityTicks%3==0)
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,guardian.getX(),guardian.getY()+1.7,guardian.getZ(),5,.25,.3,.25,.02);
        vulnerabilityTicks--;
        if(vulnerabilityTicks==0 && !exposureHit) {
            vulnerabilityTicks=40;
            return;
        }
        if(vulnerabilityTicks==0) closeExposure();
    }

    /** Ends the exposure window now (a hit reached a threshold). */
    private void endExposure() {
        if(vulnerabilityTicks<=0) return;
        vulnerabilityTicks=0;
        closeExposure();
    }

    /** The Guardian guards again: dodges count from zero toward a new requirement. */
    private void closeExposure() {
        BossPose.IDLE.apply(guardian);
        phaseDodges=0;
        rollDodgeRequirement();
        sound(guardian.getX(),guardian.getZ(),voice("form_shift"),1.6F,1F);
        level.sendParticles(ParticleTypes.END_ROD,guardian.getX(),guardian.getY()+1.4,guardian.getZ(),40,.9,1.2,.9,.08);
    }

    private void countDodge(ServerPlayer player) {
        if(vulnerabilityTicks>0) return;
        phaseDodges++;
        if(!exposureReady(phase,phaseDodges,requiredDodges)) return;
        phaseDodges=0;
        vulnerabilityTicks=PHASE_EXPOSURE_TICKS;
        BossPose.DOWN.apply(guardian);
        exposureHit=false;
        guardian.setDeltaMovement(0,0,0);
        sound(guardian.getX(),guardian.getZ(),voice("core_exposed"),2F,1F);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,guardian.getX(),guardian.getY()+1.6,guardian.getZ(),40,.5,.6,.5,.12);
        if(ASTRAL.equals(phase)) makeVulnerabilityPlatform();
    }

    private void repelPlayer(ServerPlayer player) {
        double dx=player.getX()-guardian.getX(),dz=player.getZ()-guardian.getZ();
        double distance=Math.hypot(dx,dz),strength=repulsionStrength(phase,distance);
        if(strength==0) return;
        player.setDeltaMovement(player.getDeltaMovement().add(dx/distance*strength,0,dz/distance*strength));
        player.hurtMarked=true;
    }

    private void syncAppearance() {
        // An empty name keeps HUD mods (Jade) from printing anything under the boss bar.
        if(guardian.getCustomName()==null || !guardian.getCustomName().getString().isEmpty())
            guardian.setCustomName(Component.empty());
        guardian.setCustomNameVisible(false);
    }

    private void astral(ServerPlayer player) {
        boolean supported=player.onGround() && platforms.contains(player.blockPosition().below());
        ticksWithoutPlatform=supported?0:ticksWithoutPlatform+1;
        boolean overdue=platformOverdue(ticksWithoutPlatform);
        if(supported && floorBurning) extinguishFloor();
        if(overdue && !floorBurning) igniteFloor();
        if(overdue && age%40==0) {
            player.hurtServer(level,level.damageSources().magic(),4.5F*DAMAGE_SCALE);
            if(level==null || player.level()!=level) return;
        }
        // Halfway to the burn, embers appear all over the floor; then the whole floor ignites.
        if(!overdue && ticksWithoutPlatform>PLATFORM_GRACE/2 && age%3==0
                && DreamEncounterManager.visualEffectsEnabled(player)) floorEmbers();
        if(needsRescuePlatform(floorBurning,vulnerabilityTicks,nearestPlatform(player))) addPlatformsNear(player);
        if(attacksPaused(phase,vulnerabilityTicks)) return;
        int cycle = age % ASTRAL_CYCLE;
        if (cycle == 1) {
            if(platforms.isEmpty()) makePlatforms(player);
            currentCount=1+level.getRandom().nextInt(3);
            placeCurrents(player.getX(),player.getZ(),currentCount,level.getRandom(),currents);
            for(int i=0;i<currentCount;i++) mark(currents[i][0],currents[i][1],ASTRAL_RADIUS,ASTRAL_TELEGRAPH);
            cast(player.getX(),player.getZ());
        }
        if (cycle > 0 && cycle <= ASTRAL_TELEGRAPH)
            for(int i=0;i<currentCount;i++)
                telegraph(Style.ASTRAL,currents[i][0],currents[i][1],ASTRAL_RADIUS,cycle,ASTRAL_TELEGRAPH);
        if (cycle == ASTRAL_TELEGRAPH) {
            boolean hit=false;
            for(int i=0;i<currentCount;i++) {
                release(Style.ASTRAL,currents[i][0],currents[i][1],ASTRAL_RADIUS);
                if(Math.hypot(player.getX()-currents[i][0],player.getZ()-currents[i][1])<ASTRAL_RADIUS && !hit) {
                    hit=true;
                    strike(player,6.0F,currents[i][0],currents[i][1]);
                    if(level==null || player.level()!=level) return;
                }
            }
            if(!hit) {
                dodges++;
                countDodge(player);
            }
        }
        // Alternating currents push the unsupported player; ordinary movement counters them.
        if (cycle >= 40 && cycle < 60 && age % 4 == 0 && !supported) push(player,astralCurrentPush(age),0);
        String next = nextPhase(phase, guardian.getHealth(), dodges, formsSeen);
        if (!next.isEmpty()) phase(player, next);
    }

    private void forms(ServerPlayer player) {
        if(attacksPaused(phase,vulnerabilityTicks)) return;
        int form = (age / 180) % 3;
        // The Sentinel closes in: before most slams it reappears a few blocks from the player.
        if (form == 0 && age % FORMS_CYCLE == 0 && level.getRandom().nextFloat() < SENTINEL_CLOSE_TELEPORT_CHANCE)
            teleportNear(player);
        int cycleLength = form == 2 ? WATER_FORM_CYCLE : FORMS_CYCLE;
        int telegraph = formTelegraph(form);
        int cycle = age % cycleLength;
        Style style = form == 0 ? Style.SENTINEL : form == 1 ? Style.REFLECTION : Style.WATER;
        if (cycle == 1) {
            markedX = player.getX(); markedZ = player.getZ();
            mark(form == 0 ? guardian.getX() : markedX, form == 0 ? guardian.getZ() : markedZ, formRadius(form), telegraph);
            cast(markedX, markedZ);
        }
        if (cycle > 0 && cycle <= telegraph)
            telegraph(style, form == 0 ? guardian.getX() : markedX, form == 0 ? guardian.getZ() : markedZ, formRadius(form), cycle, telegraph);
        if (cycle == telegraph) {
            formsSeen |= 1 << form;
            double x = form == 0 ? guardian.getX() : markedX, z = form == 0 ? guardian.getZ() : markedZ;
            release(style, x, z, formRadius(form));
            if (Math.hypot(player.getX() - x, player.getZ() - z) < formRadius(form))
                strike(player, form == 0 ? 9 : 7.5F, x, z);
            else countDodge(player);
        }
        String next = nextPhase(phase, guardian.getHealth(), dodges, formsSeen);
        if (!next.isEmpty()) phase(player, next);
    }

    private void collapse(ServerPlayer player, double radius) {
        double safe = collapseSafeRadius(age);
        int cycle = age % COLLAPSE_CYCLE;
        if(attacksPaused(phase,vulnerabilityTicks)) return;
        if (cycle == 1) {
            // Low on health the Guardian grows desperate: each volley mixes random spells, the
            // first on the player and the rest a few blocks away, so there is always a way out.
            int spells=volleySpells(guardian.getHealth()/MAX_HEALTH,level.getRandom());
            volleyCount=Math.max(1,spells);
            placeCurrents(player.getX(),player.getZ(),volleyCount,level.getRandom(),volley);
            Style[] all=Style.values();
            for(int i=0;i<volleyCount;i++) volleyStyles[i]=spells==0 ? Style.COLLAPSE : all[level.getRandom().nextInt(all.length)];
            volleyImpact = 0;
            for (int i=0; i<volleyCount; i++)
                volleyImpact = Math.max(volleyImpact, volleyTelegraph(volleyStyles[i]));
            cast(player.getX(), player.getZ());
        }
        // Stagger the warnings so even a mixed volley lands together and counts as one dodge.
        if (cycle > 0 && cycle <= volleyImpact) {
            for (int i=0; i<volleyCount; i++) {
                Style style = volleyStyles[i];
                int length = volleyTelegraph(style);
                int tick = cycle - (volleyImpact - length);
                if (tick <= 0) continue;
                if (tick == 1) mark(volley[i][0], volley[i][1], spellRadius(style), length);
                telegraph(style, volley[i][0], volley[i][1], spellRadius(style), tick, length);
            }
        }
        if (cycle > 0 && cycle == volleyImpact) {
            boolean hit=false;
            for(int i=0;i<volleyCount;i++) {
                Style style=volleyStyles[i];
                release(style, volley[i][0], volley[i][1], spellRadius(style));
                if(!hit && Math.hypot(player.getX()-volley[i][0], player.getZ()-volley[i][1]) < spellRadius(style)) {
                    hit=true;
                    strike(player, spellDamage(style), volley[i][0], volley[i][1]);
                    if(level==null || player.level()!=level) return;
                }
            }
            if(!hit) countDodge(player);
        }
        if (age % 10 == 0) {
            ring(origin.getX() + 0.5, origin.getZ() + 0.5, safe);
            // The closing threshold: a burning band where the safe floor ends.
            zones.set(0, DangerZone.ring(DangerZone.Kind.DANGER, origin.getX() + .5, origin.getY() + 1, origin.getZ() + .5, safe + .5, safe + 2, 0).holding(14));
            // Outside the threshold you are burned and pulled back in, never pushed further out.
            if (radius > safe + .5) zoneBurn(player, radius);
        }
    }

    private final double[][] volley=new double[3][2];
    private final Style[] volleyStyles=new Style[3];
    private int volleyCount, volleyImpact;

    static int formTelegraph(int form) {
        return form == 0 ? SENTINEL_TELEGRAPH : form == 2 ? WATER_FORM_TELEGRAPH : FORMS_TELEGRAPH;
    }

    static int volleyTelegraph(Style style) {
        return switch (style) {
            case WATER -> WATER_VOLLEY_TELEGRAPH;
            case SENTINEL -> SENTINEL_TELEGRAPH;
            default -> TELEGRAPH;
        };
    }

    private void rollDodgeRequirement() {
        requiredDodges=rollDodgeRequirement(phase,level.getRandom());
    }

    static int rollDodgeRequirement(String phase,net.minecraft.util.RandomSource random) {
        return minimumDodges(phase)+random.nextInt(maximumDodges(phase)-minimumDodges(phase)+1);
    }

    static boolean platformOverdue(int ticks) { return ticks>PLATFORM_GRACE; }

    private void floorEmbers() {
        for(int i=0;i<12;i++) {
            double angle=level.getRandom().nextDouble()*Math.PI*2;
            double distance=FLOOR_FIRE_RADIUS*Math.sqrt(level.getRandom().nextDouble());
            level.sendParticles(ParticleTypes.FLAME,origin.getX()+.5+Math.cos(angle)*distance,origin.getY()+1.05,
                    origin.getZ()+.5+Math.sin(angle)*distance,2,.6,.05,.6,.005);
        }
    }

    /** Ignites every free floor cell with smokeless spirit fire; it is scripted, never damaging by contact. */
    private void igniteFloor() {
        var fire=dev.agartha.registry.AgarthaBlocks.DREAM_FIRE.get().defaultBlockState().setValue(DreamFireBlock.SMOKE,false);
        for(int x=-FLOOR_FIRE_RADIUS;x<=FLOOR_FIRE_RADIUS;x++) for(int z=-FLOOR_FIRE_RADIUS;z<=FLOOR_FIRE_RADIUS;z++) {
            if(x*x+z*z>FLOOR_FIRE_RADIUS*FLOOR_FIRE_RADIUS) continue;
            BlockPos pos=origin.offset(x,1,z);
            if(!level.isEmptyBlock(pos)) continue;
            // Keep a ring of floor free of flames around the Guardian's feet.
            if(guardian!=null && Math.hypot(pos.getX()+.5-guardian.getX(),pos.getZ()+.5-guardian.getZ())<2.5) continue;
            level.setBlock(pos,fire,DreamArena.SCRIPTED_FLAGS);
            floorFire.add(pos);
        }
        floorBurning=true;
        level.playSound(null,origin.getX()+.5,origin.getY()+1,origin.getZ()+.5,
                AgarthaSounds.cue("dream.fire.close"),net.minecraft.sounds.SoundSource.AMBIENT,2F,1F);
    }

    private void extinguishFloor() {
        if(level!=null) for(BlockPos pos:floorFire)
            if(level.getBlockState(pos).is(dev.agartha.registry.AgarthaBlocks.DREAM_FIRE.get()))
                level.setBlock(pos,Blocks.AIR.defaultBlockState(),DreamArena.SCRIPTED_FLAGS);
        floorFire.clear();
        floorBurning=false;
    }

    private boolean freeCell(BlockPos pos) {
        return level.isEmptyBlock(pos) || level.getBlockState(pos).is(dev.agartha.registry.AgarthaBlocks.DREAM_FIRE.get());
    }

    private void makeVulnerabilityPlatform() {
        clearPlatforms();
        platformAge=0;
        ServerPlayer player=level.getServer().getPlayerList().getPlayer(owner);
        double gx=guardian.getX()-origin.getX()-0.5,gz=guardian.getZ()-origin.getZ()-0.5;
        double[] beside=besideGuardian(gx,gz,player==null ? gx : player.getX()-origin.getX()-.5,
                player==null ? gz-1 : player.getZ()-origin.getZ()-.5);
        int centerX=(int)Math.round(beside[0]), centerZ=(int)Math.round(beside[1]);
        for(int x=-1;x<=1;x++) for(int z=-1;z<=1;z++) {
            BlockPos pos=origin.offset(centerX+x,1,centerZ+z);
            if(freeCell(pos)) { level.setBlockAndUpdate(pos,Blocks.GLASS.defaultBlockState()); platforms.add(pos); }
        }
        lightPlatform(origin.offset(centerX,1,centerZ));
    }

    private void makePlatforms(ServerPlayer player) {
        clearPlatforms();
        addPlatformsNear(player);
    }

    /** Distance from the player to the nearest platform block, or infinity without platforms. */
    private double nearestPlatform(ServerPlayer player) {
        double best=Double.POSITIVE_INFINITY;
        for(BlockPos pos:platforms) best=Math.min(best,Math.hypot(pos.getX()+.5-player.getX(),pos.getZ()+.5-player.getZ()));
        return best;
    }

    /** While the core is exposed on a burning floor, the player still needs a platform within reach. */
    static boolean needsRescuePlatform(boolean floorBurning,int vulnerabilityTicks,double nearestPlatform) {
        return floorBurning && vulnerabilityTicks>0 && nearestPlatform>RESCUE_PLATFORM_REACH;
    }
    static final double RESCUE_PLATFORM_REACH=8;

    /** Adds two 3×3 glass platforms 4–8 blocks from the player, keeping any existing ones. */
    private void addPlatformsNear(ServerPlayer player) {
        platformAge=0;
        // Nearby choices remain reachable even after a current carries the player outward.
        for(int attempt=0,placed=0;attempt<12 && placed<2;attempt++) {
            double angle=level.getRandom().nextDouble()*Math.PI*2;
            double distance=4+level.getRandom().nextDouble()*4;
            int centerX=(int)Math.round(Math.clamp(player.getX()-origin.getX()+Math.cos(angle)*distance,-26,26));
            int centerZ=(int)Math.round(Math.clamp(player.getZ()-origin.getZ()+Math.sin(angle)*distance,-26,26));
            if(Math.hypot(centerX,centerZ)>28) { centerX/=2; centerZ/=2; }
            if(Math.hypot(origin.getX()+centerX+.5-guardian.getX(),origin.getZ()+centerZ+.5-guardian.getZ())<5) continue;
            placed++;
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                BlockPos pos = origin.offset(centerX+x, 1, centerZ+z);
                if (freeCell(pos)) {
                    level.setBlockAndUpdate(pos, Blocks.GLASS.defaultBlockState());
                    platforms.add(pos);
                }
            }
            lightPlatform(origin.offset(centerX,1,centerZ));
        }
    }

    /** Sentinel slams around the Guardian itself, Reflection and water at the marked spot. */
    static final double SENTINEL_RADIUS=5, REFLECTION_RADIUS=3, WATER_RADIUS=4;
    static double formRadius(int form) { return form==0 ? SENTINEL_RADIUS : form==1 ? REFLECTION_RADIUS : WATER_RADIUS; }
    static final float SENTINEL_CLOSE_TELEPORT_CHANCE=.6F;
    static final double SENTINEL_CLOSE_MIN=4, SENTINEL_CLOSE_MAX=7;
    private boolean sentinelForm() { return FORMS.equals(phase) && (age/180)%3==0; }

    /** Reappears 4 to 7 blocks from the player, inside the arena, so the next slam threatens them. */
    private void teleportNear(ServerPlayer player) {
        if(vulnerabilityTicks>0) return;
        for(int attempt=0;attempt<12;attempt++) {
            double angle=level.getRandom().nextDouble()*Math.PI*2;
            double distance=SENTINEL_CLOSE_MIN+level.getRandom().nextDouble()*(SENTINEL_CLOSE_MAX-SENTINEL_CLOSE_MIN);
            double x=player.getX()+Math.cos(angle)*distance, z=player.getZ()+Math.sin(angle)*distance;
            if(Math.hypot(x-origin.getX()-.5,z-origin.getZ()-.5)>DreamArena.GUARDIAN_RADIUS-4) continue;
            placeGuardian(player,x,z);
            return;
        }
    }

    private int vanished;

    /** Unseen until the player's game has carried it to its new place, so it never slides across the floor. */
    private void vanish() {
        guardian.setInvisible(true);
        vanished=ArenaBossFight.VANISHED;
    }

    private void placeGuardian(ServerPlayer player,double x,double z) {
        guardian.setPos(x,origin.getY()+1,z);
        vanish();
        double dx=player.getX()-x,dz=player.getZ()-z;
        float yaw=facingYaw(dx,dz);
        guardian.setYRot(yaw);guardian.setYHeadRot(yaw);guardian.setYBodyRot(yaw);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL,x,origin.getY()+2,z,24,.5,1,.5,.05);
    }

    private void teleportGuardian(ServerPlayer player,double maxRadius) {
        for(int attempt=0;attempt<12;attempt++) {
            double x=origin.getX()+.5+level.getRandom().nextInt(-22,23);
            double z=origin.getZ()+.5+level.getRandom().nextInt(-22,23);
            if(Math.hypot(x-origin.getX()-.5,z-origin.getZ()-.5)>maxRadius
                    || Math.hypot(x-player.getX(),z-player.getZ())<6) continue;
            placeGuardian(player,x,z);
            return;
        }
    }

    private void clearPlatforms() {
        if (level != null) for (BlockPos pos : platforms) {
            if (level.getBlockState(pos).is(Blocks.GLASS)) level.removeBlock(pos, false);
        }
        platforms.clear();
        if (level != null) for (BlockPos pos : platformLights) {
            if (level.getBlockState(pos).is(Blocks.LIGHT)) level.removeBlock(pos, false);
        }
        platformLights.clear();
    }

    /** Light level of the soft glow above each platform, so it can be found in the dark arena. */
    static final int PLATFORM_LIGHT=8;
    private final List<BlockPos> platformLights=new ArrayList<>();

    /** An invisible light just above the platform's center makes the glass and its edge glow slightly. */
    private void lightPlatform(BlockPos center) {
        if(!level.getBlockState(center).is(Blocks.GLASS)) return;
        BlockPos above=center.above();
        if(!level.getBlockState(above).isAir()) return;
        level.setBlock(above,Blocks.LIGHT.defaultBlockState()
                .setValue(net.minecraft.world.level.block.LightBlock.LEVEL,PLATFORM_LIGHT),Block.UPDATE_ALL);
        platformLights.add(above);
    }

    private void strike(ServerPlayer player, float damage, double x, double z) {
        player.hurtServer(level, level.damageSources().magic(), hitDamage(damage));
        if(player.level()!=level) return; // A defeat may already have returned the player home.
        double dx = player.getX() - x, dz = player.getZ() - z, len = Math.max(0.1, Math.hypot(dx, dz));
        push(player, dx / len * 0.35, dz / len * 0.35);
    }

    static float hitDamage(float base) { return base*DAMAGE_SCALE+BONUS_DAMAGE; }

    /** How many spells one threshold volley casts at this share of health; 0 means the plain collapse mark. */
    static int volleySpells(float healthShare,net.minecraft.util.RandomSource random) {
        if(healthShare<=LAST_STAND) return 2+random.nextInt(2);
        if(healthShare<=DESPERATE) return 1+random.nextInt(2);
        return 0;
    }
    static double spellRadius(Style style) {
        return switch(style) { case ASTRAL -> ASTRAL_RADIUS; case SENTINEL -> SENTINEL_RADIUS;
            case REFLECTION -> REFLECTION_RADIUS; case WATER -> WATER_RADIUS; case COLLAPSE -> 4; };
    }
    static float spellDamage(Style style) {
        return switch(style) { case ASTRAL -> 6F; case SENTINEL, COLLAPSE -> 9F; case REFLECTION, WATER -> 7.5F; };
    }

    private void push(ServerPlayer player, double x, double z) {
        player.setDeltaMovement(player.getDeltaMovement().add(x, 0.04, z));
        player.hurtMarked = true;
    }

    /** Safe radius of the collapsing threshold, shrinking from the arena edge to 8 blocks. */
    static double collapseSafeRadius(int age) {
        return Math.max(8, DreamArena.GUARDIAN_RADIUS - 24.0 * age / COLLAPSE_SHRINK_TICKS);
    }

    private void zoneBurn(ServerPlayer player, double radius) {
        player.hurtServer(level, level.damageSources().magic(), 3 * DAMAGE_SCALE);
        if(player.level()!=level) return;
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, player.getX(), player.getY() + .3, player.getZ(), 14, .4, .5, .4, .02);
        double dx = player.getX() - (origin.getX() + .5), dz = player.getZ() - (origin.getZ() + .5);
        double len = Math.max(.1, radius);
        push(player, -dx / len * .3, -dz / len * .3);
    }

    /** 1–3 current centers: the first under the player, extras 5–7 blocks out on well-separated bearings. */
    static void placeCurrents(double px,double pz,int count,net.minecraft.util.RandomSource random,double[][] out) {
        out[0][0]=px; out[0][1]=pz;
        double base=random.nextDouble()*Math.PI*2;
        for(int i=1;i<count;i++) {
            double angle=base+(i-1)*Math.toRadians(120+random.nextInt(61));
            double distance=ASTRAL_EXTRA_MIN+random.nextDouble()*(ASTRAL_EXTRA_MAX-ASTRAL_EXTRA_MIN);
            out[i][0]=px+Math.cos(angle)*distance;
            out[i][1]=pz+Math.sin(angle)*distance;
        }
    }

    /** Center of the 3×3 vulnerability platform: three blocks beside the guardian, toward the player. */
    static double[] besideGuardian(double gx,double gz,double px,double pz) {
        double dx=px-gx,dz=pz-gz,len=Math.hypot(dx,dz);
        if(len<.01) { dx=0; dz=-1; len=1; }
        double x=gx+dx/len*3,z=gz+dz/len*3;
        // Keep it inside the floor; if the edge is in the way, use the opposite side.
        if(Math.hypot(x,z)>DreamArena.GUARDIAN_RADIUS-4) { x=gx-dx/len*3; z=gz-dz/len*3; }
        return new double[]{x,z};
    }

    /** In the collapsing threshold the Guardian stands at the center and turns to follow the player. */
    private void holdCenter(ServerPlayer player) {
        double cx=origin.getX()+.5,cz=origin.getZ()+.5;
        if(Math.abs(guardian.getX()-cx)>.01 || Math.abs(guardian.getZ()-cz)>.01) {
            guardian.setPos(cx,origin.getY()+1,cz);
            vanish();
            level.sendParticles(ParticleTypes.REVERSE_PORTAL,cx,origin.getY()+2,cz,24,.5,1,.5,.05);
        }
        face(player.getX(),player.getZ());
    }

    private void face(double x,double z) {
        float yaw=facingYaw(x-guardian.getX(),z-guardian.getZ());
        guardian.setYRot(yaw);guardian.setYHeadRot(yaw);guardian.setYBodyRot(yaw);
    }

    /** The Guardian turns to its target, swings, and a casting cue rises around it. */
    private void cast(double x,double z) {
        BossPose.CHARGE.apply(guardian);
        face(x,z);
        level.broadcastEntityEvent(guardian,(byte)4);
        level.sendParticles(ParticleTypes.ENCHANT,guardian.getX(),guardian.getY()+2.2,guardian.getZ(),30,.8,.6,.8,.6);
        sound(guardian.getX(),guardian.getZ(),voice("telegraph"),1.4F,1F);
    }

    /** Paints a circle that is about to be struck. Called on the first warning tick, so one tick is already gone. */
    private void mark(double x,double z,double radius,int telegraph) {
        zones.mark(DangerZone.disc(DangerZone.Kind.DANGER,x,origin.getY()+1,z,radius,telegraph-1));
    }

    /**
     * Shared telegraph: the outer ring marks the danger, an inner ring grows to it as the strike
     * nears, and each attack adds its own cue.
     */
    private void telegraph(Style style,double x,double z,double radius,int tick,int length) {
        double y=origin.getY()+1.1, progress=tick/(double)length;
        if(tick%4==0) ring(x,z,radius);
        if(tick%2==0) ring(x,z,Math.max(.4,radius*progress),switch(style) {
            case ASTRAL -> ParticleTypes.ELECTRIC_SPARK;
            case SENTINEL -> ParticleTypes.CRIT;
            case REFLECTION -> ParticleTypes.ENCHANTED_HIT;
            case WATER -> ParticleTypes.FALLING_WATER;
            case COLLAPSE -> ParticleTypes.WITCH;
        });
        if(tick%3!=0) return;
        int amount=2+(int)Math.round(progress*6);
        switch(style) {
            case ASTRAL -> level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,x,y,z,amount,radius*.4,.1,radius*.4,.02);
            case SENTINEL -> {
                // Sparks drawn inward to the winding Guardian.
                for(int i=0;i<amount;i++) {
                    double a=level.getRandom().nextDouble()*Math.PI*2;
                    level.sendParticles(ParticleTypes.CRIT,x+Math.cos(a)*radius,y+.8,z+Math.sin(a)*radius,
                            0,-Math.cos(a),0,-Math.sin(a),.35);
                }
            }
            case REFLECTION -> {
                // A beam from the Guardian to the target that thickens as the shot nears.
                double sx=guardian.getX(),sy=guardian.getY()+2,sz=guardian.getZ();
                int dots=(int)Math.ceil(Math.hypot(x-sx,z-sz)*1.5);
                for(int i=0;i<=dots;i+=progress>.6 ? 1 : 2) {
                    double t=i/(double)Math.max(1,dots);
                    level.sendParticles(ParticleTypes.ENCHANTED_HIT,sx+(x-sx)*t,sy+(y+.4-sy)*t,sz+(z-sz)*t,1,0,0,0,0);
                }
            }
            case WATER -> {
                // A heavy curtain of water gathers over the whole circle, thickening as it nears.
                level.sendParticles(ParticleTypes.FALLING_WATER,x,y+5,z,amount*12,radius*.5,1.2,radius*.5,0);
                level.sendParticles(ParticleTypes.DRIPPING_WATER,x,y+7,z,amount*4,radius*.5,.4,radius*.5,0);
                level.sendParticles(ParticleTypes.SPLASH,x,y+.1,z,amount*3,radius*.45,.05,radius*.45,.1);
            }
            case COLLAPSE -> level.sendParticles(ParticleTypes.REVERSE_PORTAL,x,y,z,amount*2,radius*.45,.1,radius*.45,.04);
        }
    }

    /** The moment of the strike, so a dodge or a hit is easy to read. */
    private void release(Style style,double x,double z,double radius) {
        BossPose.IDLE.apply(guardian);
        double y=origin.getY()+1.1;
        level.broadcastEntityEvent(guardian,(byte)4);
        switch(style) {
            case ASTRAL -> {
                level.sendParticles(ParticleTypes.END_ROD,x,y+1.5,z,40,radius*.35,1.5,radius*.35,.05);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK,x,y,z,30,radius*.5,.1,radius*.5,.3);
                sound(x,z,voice("current_reverse"),1.6F,1F);
            }
            case SENTINEL -> {
                ring(x,z,radius,ParticleTypes.SWEEP_ATTACK);
                level.sendParticles(ParticleTypes.EXPLOSION,x,y+.3,z,1,0,0,0,0);
                level.sendParticles(ParticleTypes.CLOUD,x,y,z,30,radius*.5,.1,radius*.5,.15);
                sound(x,z,voice("sentinel_strike"),2F,1F);
            }
            case REFLECTION -> {
                level.sendParticles(ParticleTypes.END_ROD,x,y+.5,z,30,.4,.8,.4,.12);
                level.sendParticles(ParticleTypes.ENCHANTED_HIT,x,y+.5,z,40,radius*.5,.4,radius*.5,.2);
                sound(x,z,voice("reflection_cast"),1.6F,1F);
            }
            case WATER -> {
                level.sendParticles(ParticleTypes.SPLASH,x,y+.2,z,220,radius*.5,.3,radius*.5,.4);
                level.sendParticles(ParticleTypes.FALLING_WATER,x,y+3,z,260,radius*.5,2.5,radius*.5,0);
                level.sendParticles(ParticleTypes.BUBBLE_POP,x,y+.4,z,60,radius*.5,.3,radius*.5,.05);
                sound(x,z,voice("tide_collapse"),1.8F,1F);
            }
            case COLLAPSE -> {
                level.sendParticles(ParticleTypes.REVERSE_PORTAL,x,y+.5,z,60,radius*.5,.6,radius*.5,.3);
                level.sendParticles(ParticleTypes.END_ROD,x,y+1,z,24,radius*.3,1,radius*.3,.08);
                sound(x,z,voice("contract"),1.6F,1F);
            }
        }
    }

    private static net.minecraft.sounds.SoundEvent voice(String name) {
        return dev.agartha.registry.AgarthaSounds.voice("guardian_of_the_threshold",name);
    }

    private void sound(double x,double z,net.minecraft.sounds.SoundEvent sound,float volume,float pitch) {
        level.playSound(null,x,origin.getY()+1.5,z,sound,net.minecraft.sounds.SoundSource.HOSTILE,volume,pitch);
    }

    private void ring(double x, double z, double radius, net.minecraft.core.particles.SimpleParticleType particle) {
        int points = Math.max(12, (int) Math.ceil(radius * 2.5));
        for (int i = 0; i < points; i++) {
            double a = i * Math.PI * 2 / points;
            level.sendParticles(particle, x + Math.cos(a) * radius, origin.getY() + 1.1,
                    z + Math.sin(a) * radius, 1, 0, 0, 0, 0);
        }
    }

    private void ring(double x, double z, double radius) {
        int points = Math.max(16, (int) Math.ceil(radius * 2.5));
        for (int i = 0; i < points; i++) {
            double a = i * Math.PI * 2 / points;
            level.sendParticles(ParticleTypes.END_ROD, x + Math.cos(a) * radius, origin.getY() + 1.1,
                    z + Math.sin(a) * radius, 1, 0, 0, 0, 0);
        }
    }

    private void announce(ServerPlayer player) {
        player.sendSystemMessage(Component.translatable("story.agartha.guardian." + switch (phase) {
            case ASTRAL -> "enter";
            case FORMS -> "mirror";
            default -> "height";
        }));
        bar.setName(Component.literal("Guardian of the Threshold — " + switch (phase) {
            case ASTRAL -> "Astral Trials"; case FORMS -> "Guardian Forms"; default -> "Collapsing Threshold"; }));
        bar.setProgress(phaseHealth(phase) / MAX_HEALTH);
    }

    /** Light level of the faint glow that follows the Guardian through the dark arena. */
    static final int GLOW_LIGHT=10;
    private BlockPos glowPos;

    /**
     * A faint glow around the Guardian: an invisible light block at its chest lights it and the
     * floor around it, and a few soft motes drift off it.
     */
    private void glow(int runTicks) {
        BlockPos at=guardian.blockPosition().above(2);
        if(!at.equals(glowPos)) {
            removeGlow();
            if(level.getBlockState(at).isAir()) {
                level.setBlock(at,Blocks.LIGHT.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.LightBlock.LEVEL,GLOW_LIGHT),Block.UPDATE_ALL);
                glowPos=at;
            }
        }
        if(runTicks%4==0) level.sendParticles(ParticleTypes.END_ROD,guardian.getX(),guardian.getY()+1.4,guardian.getZ(),
                1,.9,1.1,.9,.004);
    }
    private void removeGlow() {
        if(glowPos!=null && level.getBlockState(glowPos).is(Blocks.LIGHT))
            level.setBlock(glowPos,Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);
        glowPos=null;
    }

    public void cleanup(ServerLevel level) {
        if(this.level!=null) removeGlow();
        bar.removeAllPlayers();
        extinguishFloor();
        clearPlatforms();
        if (zones != null) zones.clear();
        if (guardian != null && guardian.level() == level) guardian.discard();
        guardian = null;
        guardianId = null;
        this.level = null;
    }
}
