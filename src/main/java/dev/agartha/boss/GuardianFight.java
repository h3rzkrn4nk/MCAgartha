package dev.agartha.boss;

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
import net.minecraft.world.level.block.Blocks;
import java.util.ArrayList;
import java.util.List;

/** Server-side, solo prototype. The session manager owns transfer and outcome settlement. */
public final class GuardianFight {
    private static final String ASTRAL = "astral_trials", FORMS = "guardian_forms", FINAL = "collapsing_threshold";
    private static final int FINAL_LIMIT = 2400;
    private static final int PHASE_EXPOSURE_TICKS=110;
    static final int PHASE_EXPOSURE_TICKS_FOR_TEST=PHASE_EXPOSURE_TICKS;
    private static final double ASTRAL_CURRENT_PUSH=.10;
    /** All Guardian damage to the player is scaled by this. */
    static final float DAMAGE_SCALE=.85F;
    private static final int FLOOR_FIRE_RADIUS=29;
    /** Each of the three phases holds this much health (+160% over the original 56). */
    static final float PHASE_HEALTH=146, MAX_HEALTH=PHASE_HEALTH*3;
    /** Attack cycle lengths and telegraph durations, in ticks. */
    static final int ASTRAL_CYCLE=65, FORMS_CYCLE=45, COLLAPSE_CYCLE=65, TELEGRAPH=22, FORMS_TELEGRAPH=20;
    static final int PLATFORM_LIFETIME=180, PLATFORM_GRACE=240;
    private final UUID owner;
    private final BlockPos origin;
    private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.empty(),
            BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
    private String phase;
    private ServerLevel level;
    private Mob guardian;
    private final List<BlockPos> platforms = new ArrayList<>();
    private final List<BlockPos> floorFire = new ArrayList<>();
    private boolean floorBurning;
    private UUID guardianId;
    private int age, dodges, formsSeen, phaseDodges, vulnerabilityTicks, requiredDodges;
    private int platformAge, ticksWithoutPlatform;
    private boolean exposureHit;
    private double markedX, markedZ;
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
        return FINAL.equals(phase) ? PHASE_HEALTH : FORMS.equals(phase) ? PHASE_HEALTH*2 : MAX_HEALTH;
    }

    static String nextPhase(String phase, float health, int dodges, int formsSeen) {
        if (ASTRAL.equals(phase) && health <= PHASE_HEALTH*2 && dodges >= 3) return FORMS;
        if (FORMS.equals(phase) && health <= PHASE_HEALTH && (formsSeen & 7) == 7) return FINAL;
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
        double base=FINAL.equals(phase)?.018:FORMS.equals(phase)?.011:.005;
        return base*(.5+.5*(1-distance/4.0));
    }
    static double astralCurrentPush(int age) { return age/120%2==0?ASTRAL_CURRENT_PUSH:-ASTRAL_CURRENT_PUSH; }

    static float limitPhaseDamage(String phase, float health, float amount) {
        float floor = ASTRAL.equals(phase) ? PHASE_HEALTH*2 : FORMS.equals(phase) ? PHASE_HEALTH : 0;
        return Math.max(0, Math.min(amount, health - floor));
    }

    public float limitedDamage(Entity entity, float amount) {
        if (!owns(entity) || guardian == null) return amount;
        if(!phaseDamageAllowed(phase,vulnerabilityTicks)) return 0;
        if(amount>0) exposureHit=true;
        return limitPhaseDamage(phase, guardian.getHealth(), amount);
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
        mob.setInvulnerable(FINAL.equals(phase)||dodgeGated(phase));
        if (!level.addFreshEntity(mob)) return false;
        guardian = mob;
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
        ticksWithoutPlatform=platformAge=0;
        outcome = "";
        extinguishFloor();
        clearPlatforms();
        if (guardian != null) guardian.discard();
        guardian = null;
        guardianId = null;
        if (!spawn()) { outcome = "guardian_spawn_failed"; return; }
        bar.addPlayer(player);
        announce(player);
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
            if (FINAL.equals(phase)) return outcome = "success";
            return outcome = "guardian_lost";
        }
        if (guardian.isRemoved()) return outcome = "guardian_lost";
        age++;
        if(age%300==0 && vulnerabilityTicks==0) teleportGuardian(player,FINAL.equals(phase) ? Math.max(4,collapseSafeRadius(age)-3) : 25);
        if(!platforms.isEmpty() && ++platformAge>=PLATFORM_LIFETIME) clearPlatforms();
        if(age%20==0 && DreamEncounterManager.visualEffectsEnabled(player)) floorFog(player);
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
        vulnerabilityTicks--;
        if(vulnerabilityTicks==0 && !exposureHit) {
            vulnerabilityTicks=40;
            player.sendSystemMessage(Component.literal("The core remains exposed — land one strike!"),true);
            return;
        }
        if(vulnerabilityTicks==0) {
            phaseDodges=0;
            rollDodgeRequirement();
            guardian.setInvulnerable(true);
            player.sendSystemMessage(Component.literal("The Guardian recovers its guard!"),true);
        }
    }

    private void countDodge(ServerPlayer player) {
        if(vulnerabilityTicks>0) return;
        phaseDodges++;
        if(!exposureReady(phase,phaseDodges,requiredDodges)) return;
        phaseDodges=0;
        vulnerabilityTicks=PHASE_EXPOSURE_TICKS;
        exposureHit=false;
        guardian.setDeltaMovement(0,0,0);
        guardian.setInvulnerable(false);
        if(ASTRAL.equals(phase)) makeVulnerabilityPlatform();
        player.sendSystemMessage(Component.literal("The Guardian staggers! Strike while its core is exposed!"),true);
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
            player.sendSystemMessage(Component.literal("The astral floor burns — reach a glass platform!"),true);
        }
        // Halfway to the burn, embers appear all over the floor; then the whole floor ignites.
        if(!overdue && ticksWithoutPlatform>PLATFORM_GRACE/2 && age%3==0
                && DreamEncounterManager.visualEffectsEnabled(player)) floorEmbers();
        if(attacksPaused(phase,vulnerabilityTicks)) return;
        int cycle = age % ASTRAL_CYCLE;
        if (cycle == 1) {
            if(platforms.isEmpty()) makePlatforms(player);
            markedX = player.getX(); markedZ = player.getZ();
            player.sendSystemMessage(Component.literal("Astral current gathers beneath you — move away!"), true);
        }
        if (cycle > 0 && cycle <= TELEGRAPH && cycle % 4 == 0) ring(markedX, markedZ, 3.0);
        if (cycle == TELEGRAPH) {
            double distance = Math.hypot(player.getX() - markedX, player.getZ() - markedZ);
            if (distance < 3.0) strike(player, 6.0F, markedX, markedZ);
            else {
                dodges++;
                player.sendSystemMessage(Component.literal("Current avoided: " + (phaseDodges+1) + "/"+requiredDodges), true);
                countDodge(player);
            }
        }
        // Alternating currents are announced before they push; ordinary movement counters them.
        if (cycle == 32) player.sendSystemMessage(Component.literal("The astral current reverses!"), true);
        if (cycle >= 40 && cycle < 60 && age % 4 == 0 && !supported) push(player,astralCurrentPush(age),0);
        String next = nextPhase(phase, guardian.getHealth(), dodges, formsSeen);
        if (!next.isEmpty()) phase(player, next);
    }

    private void forms(ServerPlayer player) {
        if(attacksPaused(phase,vulnerabilityTicks)) return;
        int form = (age / 180) % 3, cycle = age % FORMS_CYCLE;
        String name = form == 0 ? "Sentinel" : form == 1 ? "Reflection" : "Collapsing water";
        if (age % 180 == 1) player.sendSystemMessage(Component.literal("Guardian form: " + name), true);
        if (cycle == 1) {
            markedX = player.getX(); markedZ = player.getZ();
            player.sendSystemMessage(Component.literal(name + (form == 0 ? " winds up — keep your distance!" : form == 1 ? " aims at your position — move!" : " gathers water — leave the ring!")), true);
        }
        if (cycle > 0 && cycle <= FORMS_TELEGRAPH && cycle % 4 == 0) ring(form == 0 ? guardian.getX() : markedX, form == 0 ? guardian.getZ() : markedZ, form == 2 ? 4 : 3);
        if (cycle == FORMS_TELEGRAPH) {
            formsSeen |= 1 << form;
            double x = form == 0 ? guardian.getX() : markedX, z = form == 0 ? guardian.getZ() : markedZ;
            if (Math.hypot(player.getX() - x, player.getZ() - z) < (form == 2 ? 4 : 3))
                strike(player, form == 0 ? 9 : 7.5F, x, z);
            else countDodge(player);
        }
        String next = nextPhase(phase, guardian.getHealth(), dodges, formsSeen);
        if (!next.isEmpty()) phase(player, next);
    }

    private void collapse(ServerPlayer player, double radius) {
        if (age >= FINAL_LIMIT) { outcome = "threshold_timeout"; return; }
        double safe = collapseSafeRadius(age);
        int cycle = age % COLLAPSE_CYCLE;
        if(attacksPaused(phase,vulnerabilityTicks)) return;
        if (cycle == 1) {
            markedX = player.getX(); markedZ = player.getZ();
            player.sendSystemMessage(Component.literal("The threshold contracts — dodge, then strike the exposed core!"), true);
        }
        if (cycle > 0 && cycle <= TELEGRAPH && cycle % 4 == 0) ring(markedX, markedZ, 4);
        if (cycle == TELEGRAPH) {
            if(Math.hypot(player.getX() - markedX, player.getZ() - markedZ) < 4) strike(player, 9, markedX, markedZ);
            else countDodge(player);
        }
        if (age % 10 == 0) {
            ring(origin.getX() + 0.5, origin.getZ() + 0.5, safe);
            // Outside the threshold you are burned and pulled back in, never pushed further out.
            if (radius > safe + .5) zoneBurn(player, radius);
        }
    }

    private void rollDodgeRequirement() {
        requiredDodges=rollDodgeRequirement(phase,level.getRandom());
    }

    static int rollDodgeRequirement(String phase,net.minecraft.util.RandomSource random) {
        return minimumDodges(phase)+random.nextInt(maximumDodges(phase)-minimumDodges(phase)+1);
    }

    static boolean platformOverdue(int ticks) { return ticks>PLATFORM_GRACE; }

    private void floorFog(ServerPlayer player) {
        // Keep the dense layer at ankle height so attack telegraphs stay readable.
        level.sendParticles(ParticleTypes.CLOUD,player.getX(),origin.getY()-.35,player.getZ(),
            24,10,.22,10,.002);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,origin.getX()+.5,origin.getY()-.7,
            origin.getZ()+.5,12,16,.12,16,.001);
    }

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
            level.setBlock(pos,fire,DreamArena.SCRIPTED_FLAGS);
            floorFire.add(pos);
        }
        floorBurning=true;
        level.playSound(null,origin.getX()+.5,origin.getY()+1,origin.getZ()+.5,
                net.minecraft.sounds.SoundEvents.FIRECHARGE_USE,net.minecraft.sounds.SoundSource.AMBIENT,2F,.6F);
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
        double cx=guardian.getX()-origin.getX()-0.5,cz=guardian.getZ()-origin.getZ()-0.5;
        int centerX=(int)Math.round(cx), centerZ=(int)Math.round(cz);
        for(int x=-1;x<=1;x++) for(int z=-1;z<=1;z++) {
            BlockPos pos=origin.offset(centerX+x,1,centerZ+z);
            if(freeCell(pos)) { level.setBlockAndUpdate(pos,Blocks.GLASS.defaultBlockState()); platforms.add(pos); }
        }
    }

    private void makePlatforms(ServerPlayer player) {
        clearPlatforms();
        platformAge=0;
        // Three nearby choices remain reachable even after a current carries the player outward.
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
        }
    }

    private void teleportGuardian(ServerPlayer player,double maxRadius) {
        for(int attempt=0;attempt<12;attempt++) {
            double x=origin.getX()+.5+level.getRandom().nextInt(-22,23);
            double z=origin.getZ()+.5+level.getRandom().nextInt(-22,23);
            if(Math.hypot(x-origin.getX()-.5,z-origin.getZ()-.5)>maxRadius
                    || Math.hypot(x-player.getX(),z-player.getZ())<6) continue;
            guardian.setPos(x,origin.getY()+1,z);
            double dx=player.getX()-x,dz=player.getZ()-z;
            float yaw=facingYaw(dx,dz);
            guardian.setYRot(yaw);guardian.setYHeadRot(yaw);guardian.setYBodyRot(yaw);
            level.sendParticles(ParticleTypes.REVERSE_PORTAL,x,origin.getY()+2,z,24,.5,1,.5,.05);
            return;
        }
    }

    private void clearPlatforms() {
        if (level != null) for (BlockPos pos : platforms) {
            if (level.getBlockState(pos).is(Blocks.GLASS)) level.removeBlock(pos, false);
        }
        platforms.clear();
    }

    private void strike(ServerPlayer player, float damage, double x, double z) {
        player.hurtServer(level, level.damageSources().magic(), damage*DAMAGE_SCALE);
        if(player.level()!=level) return; // A defeat may already have returned the player home.
        double dx = player.getX() - x, dz = player.getZ() - z, len = Math.max(0.1, Math.hypot(dx, dz));
        push(player, dx / len * 0.35, dz / len * 0.35);
    }

    private void push(ServerPlayer player, double x, double z) {
        player.setDeltaMovement(player.getDeltaMovement().add(x, 0.04, z));
        player.hurtMarked = true;
    }

    /** Safe radius of the collapsing threshold, shrinking from the arena edge to 8 blocks. */
    static double collapseSafeRadius(int age) {
        return Math.max(8, DreamArena.GUARDIAN_RADIUS - 24.0 * age / FINAL_LIMIT);
    }

    private void zoneBurn(ServerPlayer player, double radius) {
        player.hurtServer(level, level.damageSources().magic(), 3 * DAMAGE_SCALE);
        if(player.level()!=level) return;
        double dx = player.getX() - (origin.getX() + .5), dz = player.getZ() - (origin.getZ() + .5);
        double len = Math.max(.1, radius);
        push(player, -dx / len * .3, -dz / len * .3);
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
        bar.setName(Component.literal("Guardian of the Threshold — " + phase.replace('_', ' ')));
        bar.setProgress(phaseHealth(phase) / MAX_HEALTH);
        player.sendSystemMessage(Component.literal("Guardian phase: " + phase.replace('_', ' ')
                + " — evade "+minimumDodges(phase)+"–"+maximumDodges(phase)+" attacks to expose its core."
                + (ASTRAL.equals(phase) ? " Visit glass platforms to resist the floor and currents." : "")));
    }

    public void cleanup(ServerLevel level) {
        bar.removeAllPlayers();
        extinguishFloor();
        clearPlatforms();
        if (guardian != null && guardian.level() == level) guardian.discard();
        guardian = null;
        guardianId = null;
        this.level = null;
    }
}
