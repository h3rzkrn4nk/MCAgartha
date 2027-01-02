package dev.agartha.boss;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.registry.AgarthaParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.core.Rotations;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import dev.agartha.compat.Input;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Server-only trial state. The encounter manager owns deadlines, settlement and safe return. */
public final class DreamTrials implements AutoCloseable {
    public static final String MIRROR_REFLECTION_PREFIX = "agartha_reflection:";
    public static final String MIRROR_SHADOW_PREFIX = "agartha_shadow:";
    // Tuning units are server ticks (20/s), blocks, and degrees. Stable Air rests never expire.
    public static final int MIRROR_TURN_TICKS = 4;
    public static final int MIRROR_RETREAT_TICKS = 16;
    public static final int MIRROR_RESET_MIN_TICKS=240, MIRROR_RESET_MAX_TICKS=480;
    static final double MIRROR_RETREAT_DISTANCE = 1.1;
    public static final float WATER_DOWN_PITCH = 48;
    public static final int WATER_EXPOSURE_LIMIT = 90;
    /**
     * Per-tick push at the start on the strongest axis; with the 0.85 drag it drifts at most ~0.07 blocks/tick, well
     * below swim speed. It grows with distance to {@link #WATER_CURRENT_END} where the calm release begins:
     * a drift of ~0.33 blocks/tick (capped at 0.32), slightly faster than swimming (~0.30).
     */
    static final double WATER_CURRENT_MAX = .010, WATER_CURRENT_END = .05;
    public static final int FIRE_SUMMIT_WAIT = 180;
    private final String stage;
    private final BlockPos origin;
    private int airAssembled=1, airTarget=3, nextAssembly, rearGateZ=-20;
    static final int ROOM_WALL_REFLECTIONS=42, ROOM_ROOF_REFLECTIONS=30;
    private final ArmorStand[] roomReflections=new ArmorStand[ROOM_WALL_REFLECTIONS*2+ROOM_ROOF_REFLECTIONS];
    private int roomReflectionPhase=-1;
    private ArmorStand reflection, silhouette;
    private final int patternSeed=new java.util.Random().nextInt();
    private final int[] airStandingTicks=new int[DreamArena.AIR.length];
    private final int[] airVisualState=new int[DreamArena.AIR.length];
    /** The wear of each platform last heard: whole, cracking or gone. */
    private final int[] airHeard=new int[DreamArena.AIR.length];
    private int mirrorPhase, mirrorTicks;
    private final int normalSide=(patternSeed&1)==0 ? -1 : 1;
    public int mirrorPhase() { return mirrorPhase; }
    public int normalSide() { return normalSide; }
    public boolean shadowAbsent() { return mirrorPhase==2 && mirrorShadowAbsent(mirrorTicks,patternSeed); }
    public static final int WATER_RELEASE_Z=DreamArena.WATER_PORTAL_Z-28, WATER_GOAL_Z=DreamArena.WATER_PORTAL_Z;

    private Vec3 previous;
    private int checkpoint, turnTicks, retreatTicks, exposure, summitTicks;
    private int waterPhase, descentTicks, summitWait;
    private int nextMirrorFootstep, mirrorFootstepsRemaining;
    private int mirrorResetPhase=-1, mirrorResetsRemaining, nextMirrorResetTick;
    private boolean summit, launched, introFinished, fireIgnited, visualEffects=true;
    private boolean waterSurfaceFailArmed, waterStrayWarned;
    private double retreatDistance;
    private int extinguishedFireThrough=-3;
    private int fireIntroIgnitedTo=DreamArena.FIRE_SUMMIT_Z+1;
    private int fireWallRow=Integer.MIN_VALUE;
    private final java.util.List<BlockPos> fireWall=new java.util.ArrayList<>();
    private String result = "";

    public DreamTrials(String stage, BlockPos origin) {
        if (!java.util.Set.of("air","mirror","fire","water","guardian").contains(stage))
            throw new IllegalArgumentException("Unknown dream trial: " + stage);
        this.stage=stage;
        this.origin=origin.immutable();
        java.util.Arrays.fill(airVisualState,-1);
    }

    public void setVisualEffects(boolean enabled) { visualEffects=enabled; }

    /** Elapsed intro ticks. Manager owns camera orientation. */
    public void intro(ServerLevel level, int ticks) { intro(level,ticks,null); }
    public void intro(ServerLevel level, int ticks, ServerPlayer viewer) {
        // Every tick, so the route lights up in a sweep from the summit towards the player.
        if(stage.equals("fire") && fireIntroLookingAtPath(viewer,ticks)) igniteFireIntro(level,fireIntroIgnitionNear(ticks));
        if(ticks%5==0) {
            if(stage.equals("air")) {
                int gate=-20-Math.min(8,ticks*2/15);
                if(gate!=rearGateZ) DreamArena.fill(level,origin,-2,1,rearGateZ,2,5,rearGateZ,Blocks.AIR);
                rearGateZ=gate;
                DreamArena.doorway(level,origin,0,1,gate);
                int seal=Math.min(5,Math.max(0,(ticks-20)/11));
                if(seal>0) DreamArena.fill(level,origin,-1,1,gate,1,seal,gate,Blocks.TINTED_GLASS);
                if(ticks>=60) {
                    int edge=Math.min(-2,-32+(ticks-60)*6/5);
                    DreamArena.fill(level,origin,-2,0,-32,2,0,edge,Blocks.AIR);
                }
                for(int i=2;i<=3;i++) if(ticks>=65+i*5 && airAssembled<i) {
                    DreamArena.airPlatform(level,origin,i,airSafe(i,patternSeed) ? Blocks.SMOOTH_QUARTZ : Blocks.LIGHT_BLUE_STAINED_GLASS);
                    airAssembled=i;
                    sound(level,origin,AgarthaSounds.cue("dream.intro.assemble"),1.2F,1F);
                }
                if(visualEffects) level.sendParticles(ParticleTypes.CLOUD,origin.getX()+.5,origin.getY()+2,origin.getZ()+gate,
                    45,3,2,2,.08);
                if(ticks%40==0) sound(level,origin,AgarthaSounds.cue("dream.air.wind"),1.7F,1F);
            } else {
                if(stage.equals("fire")) {
                    DreamArena.doorway(level,origin,0,1,-24);
                    int fireFront=fireIntroFrontZ(ticks);
                    advanceFireWall(level,fireFront);
                    for(int dx=-3;dx<=3;dx++) for(int height=1;height<=5;height++)
                        level.sendParticles(ParticleTypes.FLAME,origin.getX()+DreamArena.fireCenterX(fireFront)+dx+.5,
                                origin.getY()+height,origin.getZ()+fireFront+.5,1,.08,.08,.08,.005);
                } else {
                    int height=Math.min(4,ticks/10);
                    DreamArena.fill(level,origin,-1,1,-5,1,1+height,-5,
                            stage.equals("water") ? Blocks.BLUE_STAINED_GLASS : Blocks.TINTED_GLASS);
                    if(stage.equals("mirror"))
                        DreamArena.mirrorPanel(level,origin,-4,3,0,Math.min(6,ticks*6/40),24,0);
                    if(stage.equals("water") && ticks>=20) {
                        if(ticks>=40) DreamArena.fill(level,origin,-2,0,-2,2,0,2,Blocks.WATER);
                        DreamArena.fill(level,origin,-10,1,-5,10,Math.min(6,1+(ticks-20)/4),-5,Blocks.BLUE_STAINED_GLASS);
                        sound(level,origin,AgarthaSounds.cue("dream.water.wall"),1,1F);
                    }
                }
                if(visualEffects) level.sendParticles(ParticleTypes.REVERSE_PORTAL,origin.getX()+.5,origin.getY()+2,origin.getZ()-4.5,
                    stage.equals("fire") || stage.equals("mirror") ? 8 : 25,2,2,.2,.04);
            }
        }
        if(ticks>=DreamArena.introTicks(stage)) introFinished=true;
    }
    public void tickIntro(ServerLevel level,int ticks) { intro(level,ticks); }

    /** Lights rows between {@code near} and the previously ignited row, on the same lattice the run uses. */
    private void igniteFireIntro(ServerLevel level,int near) {
        for(int at=Math.max(0,near);at<fireIntroIgnitedTo;at++) {
            if(at%3!=0) continue;
            int cx=DreamArena.fireCenterX(at),floor=DreamArena.fireHeight(at),half=DreamArena.firePathHalfWidth(at);
            for(int side=-half;side<=half;side+=2)
                if(!DreamArena.firePitCell(cx+side,at))
                    DreamArena.block(level,origin,cx+side,floor+1,at,AgarthaBlocks.DREAM_FIRE.get());
        }
        fireIntroIgnitedTo=Math.min(fireIntroIgnitedTo,Math.max(0,near));
    }

    /** Empty means running; terminal results remain latched until this runtime is discarded. */
    public String tick(ServerPlayer p, int runTicks) {
        if(!result.isEmpty()) return result;
        if(!introFinished) { intro(p.serverLevel(),DreamArena.introTicks(stage)); introFinished=true; }
        double x=p.getX()-origin.getX()-0.5, y=p.getY()-origin.getY(), z=p.getZ()-origin.getZ()-0.5;
        double xLimit=stage.equals("water") ? DreamArena.WATER_HALF_WIDTH+2 : DreamArena.BOUNDS;
        double zLimit=stage.equals("water") ? DreamArena.WATER_END_Z : DreamArena.BOUNDS;
        if(Math.abs(x)>xLimit || Math.abs(z)>zLimit || y>55)
            return finish("You left the dream arena.");
        if(!stage.equals("water") && y < -29) return finish("You fell into the dream's depths.");
        Vec3 now=p.position();
        Vec3 movement=previous==null ? Vec3.ZERO : now.subtract(previous);
        previous=now;
        String outcome = switch(stage) {
            case "air" -> air(p,runTicks,x,y,z);
            case "mirror" -> mirror(p,x,y,z,movement);
            case "fire" -> fire(p,runTicks,x,y,z,movement);
            case "water" -> water(p,runTicks,x,y,z,movement);
            default -> "";
        };
        return outcome.isEmpty() ? "" : finish(outcome);
    }

    private String air(ServerPlayer p,int tick,double x,double y,double z) {
        if(y < -8) return "You fell between the platforms.";
        for(int i=0;i<=airAssembled;i++) {
            int[] a=DreamArena.AIR[i];
            boolean landed=p.onGround() && Math.abs(x-a[0])<=1.5 && Math.abs(z-a[2])<=1.5
                    && Math.abs(y-a[1]-1)<.3;
            if(!landed) continue;
            airStandingTicks[i]++;
            if(i>checkpoint+1) return "You skipped part of the platform route.";
            if(i==checkpoint+1) checkpoint=i;
            if(airSafe(i,patternSeed) && airNextSafe(i,patternSeed)>airTarget) {
                airTarget=airNextSafe(i,patternSeed);nextAssembly=tick+8;
            }
        }
        if(airAssembled<airTarget && tick>=nextAssembly) {
            airAssembled++;
            int visualState=airVisualPhase(airAssembled,airStandingTicks[airAssembled],patternSeed,tick);
            DreamArena.airPlatform(p.serverLevel(),origin,airAssembled,airMaterialForPhase(airAssembled,visualState,patternSeed));
            airVisualState[airAssembled]=visualState;
            int[] a=DreamArena.AIR[airAssembled];
            if(visualEffects) p.serverLevel().sendParticles(ParticleTypes.END_ROD,origin.getX()+a[0]+.5,origin.getY()+a[1]+1,
                    origin.getZ()+a[2]+.5,35,1,.3,1,.04);
            nextAssembly=tick+10;
            if(airAssembled==DreamArena.AIR.length-1)
                DreamArena.doorway(p.serverLevel(),origin,0,DreamArena.AIR[airAssembled][1]+1,DreamArena.AIR[airAssembled][2]+1);
        }
        for(int i=1;i<=airAssembled;i++) if(!airSafe(i,patternSeed)) {
            int wear=airPlatformPhase(i,airStandingTicks[i],patternSeed);
            if(wear!=airHeard[i]) {
                airHeard[i]=wear;
                if(wear>0) sound(p.serverLevel(),p.blockPosition(),AgarthaSounds.cue(
                        wear==1 ? "dream.air.platform_warn" : "dream.air.platform_crumble"),1F,1F);
            }
            int visualState=airVisualPhase(i,airStandingTicks[i],patternSeed,tick);
            if(visualState!=airVisualState[i]) {
                DreamArena.airPlatform(p.serverLevel(),origin,i,airMaterialForPhase(i,visualState,patternSeed));
                airVisualState[i]=visualState;
            }
        }
        float wind=windStrength(tick);
        if(tick%40==0) sound(p.serverLevel(),p.blockPosition(),AgarthaSounds.cue("dream.air.wind"),.7F+wind*1.6F, 1.1F-wind*.3F);
        Vec3 lateralWind=airWindImpulse(tick,Input.last(p),p.getYRot(),p.onGround());
        if(lateralWind!=Vec3.ZERO) push(p,lateralWind.x,0,lateralWind.z);
        if(tick%65==0) sound(p.serverLevel(),p.blockPosition(),AgarthaSounds.cue("dream.air.wind"),1.3F, .8F);
        if(visualEffects && tick%5==0) p.serverLevel().sendParticles(ParticleTypes.CLOUD,p.getX()-3,p.getY()+.5,p.getZ(),
                16,2,.5,3,.1);
        // Only accumulated contact time can warn and collapse an intermediate platform.
        int[] last=DreamArena.AIR[DreamArena.AIR.length-1];
        return checkpoint==DreamArena.AIR.length-1 && z>=last[2]-.8 && y>last[1] && Math.abs(x)<1.6 ? "success" : "";
    }
    static float windStrength(int ticks) { return Math.min(1,Math.max(0,ticks/1800F)); }
    static Vec3 airWindImpulse(int ticks,Input input,float yaw,boolean grounded) {
        int strafe=(input.right()?1:0)-(input.left()?1:0);
        if(strafe==0) return Vec3.ZERO;
        int gust=Math.floorMod(ticks,160);
        if(gust<30 || gust>=110) return Vec3.ZERO;
        double magnitude=Math.sin(ticks/100.0)*windStrength(ticks)*(grounded?.002:.012)*strafe;
        double radians=Math.toRadians(yaw);
        return new Vec3(Math.cos(radians)*magnitude,0,Math.sin(radians)*magnitude);
    }
    static boolean airInvisible(int index,int ticks) { return airInvisible(index,ticks,0); }
    static boolean airInvisible(int index,int ticks,int seed) {
        return airPlatformPhase(index,ticks,seed)==2;
    }
    static int airPlatformPhase(int index,int ticks,int seed) {
        if(airSafe(index,seed)) return 0;
        int lifetime=airPlatformLifetime(index,seed);
        return ticks>=lifetime ? 2 : ticks>=lifetime-airWarningTicks() ? 1 : 0;
    }
    static int airPlatformLifetime(int index,int seed) { return 26+Math.floorMod(index*7349+seed,9); }
    static int airWarningTicks() { return 10; }
    /** Safe rests: the first is platform 4, then every 4 to 6 platforms. */
    static int airNextSafe(int index,int seed) {
        int next=index==0 ? 4 : index;
        if(index>0) next+=4+Math.floorMod(seed+index*31,3);
        return Math.min(next,DreamArena.AIR.length-1);
    }
    static boolean airSafe(int index,int seed) {
        if(index==0 || index==DreamArena.AIR.length-1) return true;
        int safe=4;
        while(safe<index) safe=airNextSafe(safe,seed);
        return safe==index;
    }
    /** Ticks an intermediate platform shows itself in each of its cycles; the rest of the time it is unseen. */
    static final int AIR_GLIMPSE_TICKS=12;
    /** Each intermediate platform's own cycle, 50 to 80 ticks. */
    static int airGlimpsePeriod(int index,int seed) { return 50+Math.floorMod(seed+index*17,31); }
    /**
     * An intermediate platform is solid but unseen (barrier) most of the time and glimpsed only
     * briefly in each cycle; safe rests stay visible.
     */
    static int airVisualPhase(int index,int standingTicks,int seed,int worldTicks) {
        int physical=airPlatformPhase(index,standingTicks,seed);
        if(physical!=0 || airSafe(index,seed)) return physical;
        return Math.floorMod(worldTicks+index*71+seed,airGlimpsePeriod(index,seed))<AIR_GLIMPSE_TICKS ? 0 : 3;
    }

    static net.minecraft.world.level.block.Block airMaterial(int index,int ticks) {
        return airMaterialForPhase(index,airPlatformPhase(index,ticks,0));
    }
    static net.minecraft.world.level.block.Block airMaterial(int index,int ticks,int seed) {
        return airMaterialForPhase(index,airPlatformPhase(index,ticks,seed),seed);
    }
    static net.minecraft.world.level.block.Block airMaterialForPhase(int index,int visualState) {
        return airMaterialForPhase(index,visualState,0);
    }
    static net.minecraft.world.level.block.Block airMaterialForPhase(int index,int visualState,int seed) {
        if(airSafe(index,seed)) return Blocks.SMOOTH_QUARTZ;
        return switch(visualState) {
            case 0 -> Blocks.LIGHT_BLUE_STAINED_GLASS;
            case 1 -> Blocks.RED_STAINED_GLASS;
            case 3 -> Blocks.BARRIER;
            default -> Blocks.AIR;
        };
    }

    /** Creates and updates the current room's actors in intro as well as running. */
    public void present(ServerPlayer p) {
        if(!stage.equals("mirror") || !result.isEmpty()) return;
        ensureActors(p);
        double plane=mirrorPlane(mirrorPhase)+origin.getZ();
        mirrorPose(reflection,p,plane,0,false);
        updateRoomReflections(p);
        boolean absent=mirrorPhase==0 || shadowAbsent();
        double time=p.tickCount*.07;
        if(mirrorPhase==2)
            silhouette.setPos(p.getX()+Math.sin(time)*1.3,p.getY()+Math.sin(time*.7)*.18,
                p.getZ()-2.6+Math.cos(time*.55)*.5);
        else silhouette.setPos(p.getX()+Math.sin(p.tickCount*.04)*.7,p.getY(),p.getZ()-2);
        if(silhouette.isInvisible()!=absent) {
            silhouette.setInvisible(absent);
            sound(p.serverLevel(),silhouette.blockPosition(),AgarthaSounds.cue(
                    absent ? "dream.mirror.exhale" : "dream.mirror.inhale"),.7F,1F);
        }
        identify(silhouette,p,MIRROR_SHADOW_PREFIX,mirrorMetadata(plane,mirrorPhase==1 ? mirrorSplitPaneCenter(-normalSide) : 0,true));
    }
    private void mirrorPose(ArmorStand actor,ServerPlayer p,double plane,double offset,boolean corrupt) {
        actor.setPos(mirrorDisplayX(origin.getX()+.5,p.getX(),offset),p.getY(),2*plane-p.getZ());
        actor.setYRot(180-p.getYRot());actor.setYHeadRot(180-p.getYRot());
        actor.setHeadPose(new Rotations(p.getXRot(),0,0));
        float stride=(float)Math.sin((p.getZ()-origin.getZ())*2)*22;
        actor.setLeftLegPose(new Rotations(stride,0,0));actor.setRightLegPose(new Rotations(-stride,0,0));
        identify(actor,p,MIRROR_REFLECTION_PREFIX,mirrorMetadata(plane,offset,corrupt));
    }
    /** Wall and roof figures are placed once per mirror segment; they never follow the player. */
    private void updateRoomReflections(ServerPlayer p) {
        boolean relayout=roomReflectionPhase!=mirrorPhase;
        double segmentStart=mirrorPhase==0 ? -6 : mirrorPlane(mirrorPhase-1);
        double segmentEnd=mirrorPlane(mirrorPhase);
        double span=segmentEnd-segmentStart-2;
        for(int i=0;i<roomReflections.length;i++) {
            ArmorStand actor=roomReflections[i];
            boolean created=actor==null;
            if(created) {
                actor=roomReflections[i]=actor(p.serverLevel(),Items.LEATHER_CHESTPLATE);
                actor.addTag("agartha_dream_reflection");
                ItemStack head=new ItemStack(Items.PLAYER_HEAD);
                head.set(DataComponents.PROFILE,new ResolvableProfile(p.getGameProfile()));
                actor.setItemSlot(EquipmentSlot.HEAD,head);
            }
            if(!created && !relayout) continue;
            boolean roof=i>=ROOM_WALL_REFLECTIONS*2;
            int lane=roof ? i-ROOM_WALL_REFLECTIONS*2 : i%ROOM_WALL_REFLECTIONS;
            int lanes=roof ? ROOM_ROOF_REFLECTIONS : ROOM_WALL_REFLECTIONS;
            double jitter=Math.floorMod(patternSeed+i*53,100)/100.0-.5;
            double rel=segmentStart+1+Math.clamp((lane+.5+jitter*.8)/lanes,0,1)*span;
            double actorZ=origin.getZ()+rel;
            String surface;
            double plane, actorX, actorY;
            double scale=roomReflectionScale(patternSeed+i*37);
            if(!roof) {
                boolean right=i>=ROOM_WALL_REFLECTIONS;
                surface="x";
                plane=origin.getX()+(right?6.0:-5.0);
                actorX=plane;actorY=origin.getY()+1.4+Math.floorMod(patternSeed+i*19,43)/10.0;
            } else {
                surface="y";
                plane=origin.getY()+7.0;
                actorX=origin.getX()-4.2+Math.floorMod(patternSeed+i*11,84)/10.0;
                actorY=plane;
            }
            actor.setPos(actorX,actorY,actorZ);
            int motionSeed=patternSeed+i*137+1;
            identify(actor,p,MIRROR_REFLECTION_PREFIX,mirrorSurfaceMetadata(surface,plane,scale,motionSeed));
        }
        roomReflectionPhase=mirrorPhase;
    }
    private void clearRoomReflections() {
        for(int i=0;i<roomReflections.length;i++) if(roomReflections[i]!=null) {
            roomReflections[i].discard();
            roomReflections[i]=null;
        }
        roomReflectionPhase=-1;
    }
    static double mirrorDisplayX(double center,double player,double offset) {
        return offset==0 ? player : center+offset+Math.max(-.8,Math.min(.8,player-center));
    }
    static int mirrorParticleCount(int phase) { return switch(phase) {case 0->2;case 1->27;default->58;}; }
    static int mirrorCorruptionParticleCount() { return 2; }
    static int mirrorCorruptionInterval() { return 80; }
    static int mirrorSoundInterval(int phase) { return switch(phase) {case 0->270;case 1->100;default->55;}; }
    static float mirrorSoundVolume(int phase) { return phase==0 ? .14F : .35F+.35F*Math.clamp(phase,0,2); }
    static int mirrorFootstepInterval(int seed,int tick) {
        return 8+Math.floorMod(Integer.rotateLeft(seed^tick*0x45d9f3b,13),153);
    }
    private void mirrorFootstep(ServerPlayer p) {
        double yaw=Math.toRadians(p.getYRot());
        double forwardX=-Math.sin(yaw),forwardZ=Math.cos(yaw);
        double side=(Math.floorMod(patternSeed+mirrorTicks*37,9)-4)*.27;
        double x=p.getX()-forwardX*2.2-forwardZ*side;
        double z=p.getZ()-forwardZ*2.2+forwardX*side;
        var step=AgarthaSounds.cue("dream.mirror.footsteps");
        float volume=.18F+Math.floorMod(patternSeed+mirrorTicks*3,5)*.045F;
        float pitch=.85F+Math.floorMod(patternSeed+mirrorTicks*7,6)*.05F;
        p.serverLevel().playSound(null,x,p.getY(),z,step,SoundSource.AMBIENT,volume,pitch);
    }
    static String mirrorMetadata(double plane,double offset,boolean corrupt) {
        return Double.toString(plane)+":"+Double.toString(offset)+":"+(corrupt?"1":"0");
    }
    /** Wall/roof figure height scale, .55 up to {@link #ROOM_REFLECTION_MAX_SCALE}. */
    public static final double ROOM_REFLECTION_MAX_SCALE=3.2;
    public static double roomReflectionScale(int seed) {
        return .55+Math.floorMod(seed,266)/100.0;
    }
    static String mirrorSurfaceMetadata(String surface,double plane,double scale,int motionSeed) {
        return Double.toString(plane)+":0:0:"+surface+":"+Double.toString(scale)+":"+motionSeed;
    }
    /**
     * Center of a split-mirror window relative to the room center. The left window's glass spans
     * blocks -3..-2 (center -2.5) and the right window's 1..2 (center +1.5); they are not symmetric.
     */
    public static double mirrorSplitPaneCenter(int side) { return side<0 ? -2.5 : 1.5; }
    public static double mirrorPlane(int phase) {
        return switch(phase) {case 0 -> 24.5;case 1 -> 64.5;case 2 -> 112.5;default -> throw new IllegalArgumentException("Mirror phase");};
    }
    static double mirrorPhaseStart(int phase) {
        return phase==0 ? 0 : mirrorPlane(phase-1)+.5;
    }
    static int mirrorResetDelay(net.minecraft.util.RandomSource random) {
        return MIRROR_RESET_MIN_TICKS+random.nextInt(MIRROR_RESET_MAX_TICKS-MIRROR_RESET_MIN_TICKS+1);
    }
    static boolean mirrorShadowAbsent(int ticks,int seed) { return Math.floorMod(ticks+Math.floorMod(seed,200),200)>=140; }
    /**
     * The mirror the player must walk through in the second test. A Hollow-primary player follows
     * the corrupted reflection instead: the Hollow walks with its shadow, not away from it.
     */
    static int mirrorSide(int normalSide,dev.agartha.vril.VrilPath primary) {
        return primary==dev.agartha.vril.VrilPath.HOLLOW ? -normalSide : normalSide;
    }
    /**
     * Whether the last mirror can be crossed now. Normally only while the shadow is away (the gap);
     * a Hollow-primary player crosses only while the shadow walks with them.
     */
    static boolean mirrorCrossingOpen(boolean shadowAbsent,dev.agartha.vril.VrilPath primary) {
        return primary==dev.agartha.vril.VrilPath.HOLLOW ? !shadowAbsent : shadowAbsent;
    }
    static boolean correctMirrorChoice(double x,int side) { return Math.abs(x-side*2.3)<=1.4; }
    static String mirrorCrossing(int phase,double x,double z,int side,boolean absent) {
        double crossing=mirrorPlane(phase)-1.5;
        if(z>crossing+2) return "You skipped a mirror test.";
        if(z<crossing) return "";
        if(phase==1 && !correctMirrorChoice(x,side)) return "You entered the corrupted reflection.";
        if(phase!=1 && Math.abs(x)>2.4) return "You avoided the mirror.";
        return phase==2 ? absent ? "success" : "The shadow crossed with you." : "advance";
    }
    private String mirror(ServerPlayer p,double x,double y,double z,Vec3 movement) {
        mirrorTicks++;
        present(p);
        if(mirrorResetPhase!=mirrorPhase) {
            mirrorResetPhase=mirrorPhase;
            mirrorResetsRemaining=p.serverLevel().getRandom().nextInt(3);
            nextMirrorResetTick=mirrorTicks+mirrorResetDelay(p.serverLevel().getRandom());
        }
        if(mirrorResetsRemaining>0 && mirrorTicks>=nextMirrorResetTick) {
            p.teleportTo(p.serverLevel(),p.getX(),p.getY(),origin.getZ()+mirrorPhaseStart(mirrorPhase)+.5,
                    java.util.Set.of(),p.getYRot(),p.getXRot());
            p.setDeltaMovement(0,0,0);
            p.resetFallDistance();
            previous=p.position();
            retreatTicks=0;
            retreatDistance=0;
            turnTicks=0;
            mirrorResetsRemaining--;
            nextMirrorResetTick=mirrorTicks+mirrorResetDelay(p.serverLevel().getRandom());
            present(p);
            return "";
        }
        dev.agartha.vril.VrilPath primary=dev.agartha.vril.Spells.data(p).primary();
        boolean crossingOpen=mirrorCrossingOpen(shadowAbsent(),primary);
        if(movement.horizontalDistance()<.015 && (mirrorPhase!=2 || !crossingOpen)) {
            if(mirrorTicks>=nextMirrorFootstep) {
                if(mirrorFootstepsRemaining==0) mirrorFootstepsRemaining=1+p.serverLevel().getRandom().nextInt(6);
                mirrorFootstep(p);
                mirrorFootstepsRemaining--;
                nextMirrorFootstep=mirrorTicks+(mirrorFootstepsRemaining>0
                        ? 5+p.serverLevel().getRandom().nextInt(10) : 40+mirrorFootstepInterval(patternSeed,mirrorTicks));
            }
        } else {
            mirrorFootstepsRemaining=0;
            nextMirrorFootstep=mirrorTicks+mirrorFootstepInterval(patternSeed,mirrorTicks);
        }
        turnTicks=mirrorFacing(p.getYRot()) ? Math.max(0,turnTicks-2) : turnTicks+1;
        if(movement.z < -.015) {retreatTicks++;retreatDistance-=movement.z;}
        else if(movement.z>.015) {retreatTicks=Math.max(0,retreatTicks-1);retreatDistance=Math.max(0,retreatDistance-movement.z);}
        if(turnTicks>=MIRROR_TURN_TICKS) return "You looked away from the mirror.";
        if(retreatTicks>=MIRROR_RETREAT_TICKS || retreatDistance>MIRROR_RETREAT_DISTANCE) return "You retreated from your reflection.";
        if(Math.abs(x)>5.2 || z< -2 || y<.5 || y>5.5) return "You left the mirror corridor.";
        double crossing=mirrorPlane(mirrorPhase)-1.5;
        if(z>crossing+2) return "You skipped a mirror test.";
        if(p.swinging && p.getLookAngle().z>.5 && z>crossing-4) return "You attacked your reflection.";
        if(visualEffects) {
            if(p.tickCount%3==0) p.serverLevel().sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                p.getX(),p.getY()+1,p.getZ()+2,mirrorParticleCount(mirrorPhase),4,1.3,4,.015);
                if(mirrorPhase==1 && mirrorTicks%mirrorCorruptionInterval()==0) p.serverLevel().sendParticles(ParticleTypes.WITCH,
                    origin.getX()+.5-normalSide*2.3,p.getY()+1,origin.getZ()+64,
                    mirrorCorruptionParticleCount(),.2,.35,.08,.005);
        }
        int soundInterval=mirrorSoundInterval(mirrorPhase);
        float soundVolume=mirrorSoundVolume(mirrorPhase);
        if(mirrorTicks%soundInterval==0)
            sound(p.serverLevel(),p.blockPosition(),AgarthaSounds.cue("dream.mirror.heartbeat"),soundVolume,1F);
        if(mirrorTicks%(soundInterval+37)==0)
            sound(p.serverLevel(),p.blockPosition(),AgarthaSounds.cue("dream.mirror.lunge"),soundVolume*.8F,1F);
        if(mirrorPhase>0 && mirrorTicks%(soundInterval*2)==0)
            sound(p.serverLevel(),p.blockPosition(),AgarthaSounds.cue("dream.mirror.crack"),soundVolume*.7F, .7F);
        if(z>=crossing && mirrorFacing(p.getYRot())) {
            boolean hollow=primary==dev.agartha.vril.VrilPath.HOLLOW;
            String crossed=mirrorCrossing(mirrorPhase,x,z,mirrorSide(normalSide,primary),crossingOpen);
            if(hollow && crossed.equals("You entered the corrupted reflection."))
                crossed="You turned from your shadow. The Hollow walks through the darkened glass.";
            if(hollow && crossed.equals("The shadow crossed with you."))
                crossed="You crossed without your shadow. The Hollow never leaves it behind.";
            if(!crossed.equals("advance")) return crossed;
            int oldPlane=(int)Math.floor(mirrorPlane(mirrorPhase));
            DreamArena.fill(p.serverLevel(),origin,-4,0,oldPlane,3,6,oldPlane,Blocks.AIR);
            DreamArena.fill(p.serverLevel(),origin,-4,0,oldPlane,3,0,oldPlane,Blocks.BARRIER);
            mirrorPhase++;
            mirrorResetPhase=-1;
            int next=(int)Math.floor(mirrorPlane(mirrorPhase));
            if(mirrorPhase==1) {
                DreamArena.mirrorPanel(p.serverLevel(),origin,-4,-1,0,6,next,-normalSide);
                DreamArena.mirrorPanel(p.serverLevel(),origin,0,3,0,6,next,-normalSide);
            } else DreamArena.mirrorPanel(p.serverLevel(),origin,-3,2,1,5,next,0);
            sound(p.serverLevel(),p.blockPosition(),AgarthaSounds.cue("dream.mirror.crack"),1,1F);
            present(p);
        }
        return "";
    }
    static int fireIntroFrontZ(int ticks) { return -32+Math.min(20,Math.max(0,ticks)/2); }
    static int fireIntroIgnitionFar(int ticks) { return DreamArena.FIRE_SUMMIT_Z; }
    static int fireIntroIgnitionNear(int ticks) {
        int start=DreamArena.introTurnEnd("fire");
        int progress=Math.clamp((ticks-start)*DreamArena.FIRE_SUMMIT_Z/(DreamArena.introTicks("fire")-start),0,DreamArena.FIRE_SUMMIT_Z);
        return DreamArena.FIRE_SUMMIT_Z-progress;
    }
    static boolean fireIntroLookingAtPath(ServerPlayer viewer,int ticks) {
        return viewer==null || (ticks>=DreamArena.introTurnEnd("fire") && viewer.getLookAngle().z>.35);
    }
    static boolean mirrorFacing(float yaw) { return Math.cos(Math.toRadians(yaw))>=Math.cos(Math.PI/4); }

    private String fire(ServerPlayer p,int ticks,double x,double y,double z,Vec3 movement) {
        if(!fireIgnited || ticks%10==0) {
            for(int at=0;at<=DreamArena.FIRE_SUMMIT_Z;at+=3)
                for(int side=-DreamArena.firePathHalfWidth(at);side<=DreamArena.firePathHalfWidth(at);side+=2) {
                    int column=DreamArena.fireCenterX(at)+side;
                    if(at>extinguishedFireThrough && !DreamArena.firePitCell(column,at)
                            && !p.serverLevel().getBlockState(origin.offset(column,DreamArena.fireHeight(at)+1,at))
                                    .is(AgarthaBlocks.DREAM_FIRE.get()))
                        DreamArena.block(p.serverLevel(),origin,column,DreamArena.fireHeight(at)+1,at,AgarthaBlocks.DREAM_FIRE.get());
                }
            fireIgnited=true;
        }
        int density=fireParticleCount(ticks,movement.horizontalDistance());
        double front=fireFront(ticks);
        extinguishFireBehind(p.serverLevel(),front);
        if(visualEffects && ticks%2==0) for(int ahead=0;ahead<=21;ahead+=3) {
            int at=(int)Math.floor(z)+ahead;
            if(at>=0 && at<=DreamArena.FIRE_SUMMIT_Z) {
                int cx=DreamArena.fireCenterX(at), floor=DreamArena.fireHeight(at);
                double spread=Math.max(.7,DreamArena.firePathHalfWidth(at)*.8);
                p.serverLevel().sendParticles(AgarthaParticles.DREAM_FIRE.get(),origin.getX()+cx+.5,origin.getY()+floor+1,
                        origin.getZ()+at+.5,(int)Math.round(density*1.6),spread,.9,.6,.1);
                p.serverLevel().sendParticles(ParticleTypes.LARGE_SMOKE,origin.getX()+cx+.5,origin.getY()+floor+2,
                        origin.getZ()+at+.5,Math.max(9,(int)Math.round(density*2.1)),spread,1.3,1.1,.03);
                p.serverLevel().sendParticles(ParticleTypes.SMOKE,origin.getX()+cx+.5,origin.getY()+floor+1.5,
                        origin.getZ()+at+.5,Math.max(6,density),spread,.8,1,.02);
                if(ticks%4==0) p.serverLevel().sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,origin.getX()+cx+.5,
                        origin.getY()+floor+2.5,origin.getZ()+at+.5,4,spread,.6,.8,.01);
            }
        }
        advanceFireWall(p.serverLevel(),(int)Math.floor(front));
        if(ticks%3==0) for(int dx=-1;dx<=1;dx++)
            p.serverLevel().sendParticles(ParticleTypes.FLAME,
                    origin.getX()+DreamArena.fireCenterX((int)front)+dx+.5,
                    origin.getY()+DreamArena.fireHeight((int)front)+1.4,origin.getZ()+front,density,.3,.8,.4,.03);
        if(ticks%35==0) sound(p.serverLevel(),p.blockPosition(),AgarthaSounds.cue("dream.fire.roar"),1.8F,1F);
        if(ticks%80==0) sound(p.serverLevel(),p.blockPosition(),AgarthaSounds.cue("dream.fire.trees_close"),1.3F,1F);
        if(ticks%(p.isInLava()?20:45)==0)
            sound(p.serverLevel(),p.blockPosition(),SoundEvents.PLAYER_HURT_ON_FIRE,.6F,.9F);
        if(z<front) return "The advancing dream-fire caught you.";
        int end=DreamArena.FIRE_SUMMIT_Z;
        if(z<end+1) {
            double cx=DreamArena.fireCenterX((int)Math.floor(z));
            if(!onFireRoute(x,z)) return onVolcano(x,z) ? "You strayed from the path."
                    : x<cx ? "The dark water pulled you beneath the surface." : "You sought refuge in the intact forest.";
            if(z< -2 || (belowFirePass(y,z) && !inFirePit(x,z))) return "You abandoned the burning pass.";
            if(y>DreamArena.fireHeight((int)Math.ceil(z))+3.5) return "You skipped the volcanic ascent.";
            int reached=0;
            for(int mark:new int[]{20,40,65,90,115,140,160,174}) if(z>=mark) reached++;
            if(reached>checkpoint+1) return "You skipped the burning pass checkpoints.";
            checkpoint=Math.max(checkpoint,reached);
        }
        if(checkpoint==8 && z>=end-2 && z<=end+.8 && y>=20.8 && p.onGround()) summit=true;
        if(summit && !launched) {
            summitWait++;
            if(summitWait%8==0) p.serverLevel().sendParticles(AgarthaParticles.DREAM_FIRE.get(),
                    origin.getX()+.5,origin.getY()+22,origin.getZ()+end+3,24,2,1,2,.06);
            if(summitWait>FIRE_SUMMIT_WAIT) return "You refused the final jump.";
            if(!p.onGround() && movement.y>.05 && z>end-2 && z<end+2 && y>21.1) {launched=true;summitTicks=ticks;}
        }
        if(z>=end+1) {
            if(!launched || !insideFireThroat(x,z)) return "You missed the volcano's open throat.";
            if(ticks%20==0) sound(p.serverLevel(),p.blockPosition(),SoundEvents.PLAYER_HURT_ON_FIRE,.7F,.6F);
            if(fireDescentGoal(y,movement.y) && ticks>summitTicks+8) return "success";
        }
        return "";
    }
    /** Moves the chasing wall (vanilla-looking fire, two rows deep) to {@code row}, putting out what it left. */
    private void advanceFireWall(ServerLevel level,int row) {
        if(row==fireWallRow) return;
        fireWallRow=row;
        for(var it=fireWall.iterator();it.hasNext();) {
            BlockPos pos=it.next();
            if(pos.getZ()-origin.getZ()>=row) continue;
            if(level.getBlockState(pos).is(AgarthaBlocks.DREAM_FIRE.get()))
                level.setBlock(pos,Blocks.AIR.defaultBlockState(),DreamArena.SCRIPTED_FLAGS);
            it.remove();
        }
        var wall=AgarthaBlocks.DREAM_FIRE.get().defaultBlockState().setValue(DreamFireBlock.ORDINARY,true);
        for(int at=row;at<=row+1;at++) {
            int cx=DreamArena.fireCenterX(at),half=DreamArena.firePathHalfWidth(at);
            for(int x=cx-half-2;x<=cx+half+2;x++) {
                if(DreamArena.firePitCell(x,at)) continue;
                BlockPos pos=origin.offset(x,DreamArena.fireHeight(at)+1,at);
                var here=level.getBlockState(pos);
                if(!here.isAir() && !here.is(AgarthaBlocks.DREAM_FIRE.get())) continue;
                if(!level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),net.minecraft.core.Direction.UP)) continue;
                level.setBlock(pos,wall,DreamArena.SCRIPTED_FLAGS);
                fireWall.add(pos);
            }
        }
    }
    private void extinguishFireBehind(ServerLevel level,double front) {
        int through=Math.min(DreamArena.FIRE_SUMMIT_Z,(int)Math.floor(front)-1);
        for(int at=Math.max(0,extinguishedFireThrough+1);at<=through;at++)
            for(int side=-DreamArena.firePathHalfWidth(at);side<=DreamArena.firePathHalfWidth(at);side++) {
                int column=DreamArena.fireCenterX(at)+side;
                if(!DreamArena.firePitCell(column,at))
                    DreamArena.block(level,origin,column,DreamArena.fireHeight(at)+1,at,Blocks.AIR);
            }
        extinguishedFireThrough=Math.max(extinguishedFireThrough,through);
    }
    /** The volcano's flank, where neither the ocean nor the forest borders the route. */
    static boolean onVolcano(double x,double z) { return Math.hypot(x,z-DreamArena.FIRE_CENTER_Z)<49; }
    static boolean onFireRoute(double x,double z) {
        int at=(int)Math.floor(z);
        return Math.abs(x-DreamArena.fireCenterX(at))<=DreamArena.firePathHalfWidth(at)+.35;
    }
    static boolean inFirePit(double x,double z) {
        return DreamArena.firePitCell((int)Math.floor(x+.5),(int)Math.floor(z+.5));
    }
    static boolean belowFirePass(double feetY,double z) { return feetY<DreamArena.fireHeight((int)Math.floor(z))-.1; }
    /** The wall holds behind the start for a short grace, then speeds up until it nearly matches a walk. */
    static final int FIRE_FRONT_GRACE=60, FIRE_FRONT_RAMP=600;
    static final double FIRE_FRONT_START=-10, FIRE_FRONT_MIN_SPEED=.10, FIRE_FRONT_MAX_SPEED=.16;
    static double fireFront(int ticks) {
        double t=Math.max(0,ticks-FIRE_FRONT_GRACE);
        double gain=FIRE_FRONT_MAX_SPEED-FIRE_FRONT_MIN_SPEED;
        if(t<=FIRE_FRONT_RAMP) return FIRE_FRONT_START+FIRE_FRONT_MIN_SPEED*t+gain*t*t/(2*FIRE_FRONT_RAMP);
        return FIRE_FRONT_START+FIRE_FRONT_MIN_SPEED*FIRE_FRONT_RAMP+gain*FIRE_FRONT_RAMP/2
                +FIRE_FRONT_MAX_SPEED*(t-FIRE_FRONT_RAMP);
    }
    static int fireParticleCount(int ticks,double movement) {
        double time=1-.65*Math.min(1,Math.max(0,ticks/1800.0));
        double effort=ticks<80 ? 1 : Math.max(.25,Math.min(1,movement/.14));
        return Math.max(6,(int)Math.round(18*time*effort));
    }
    static boolean insideFireThroat(double x,double z) {
        return x*x+(z-DreamArena.FIRE_CENTER_Z)*(z-DreamArena.FIRE_CENTER_Z)<=8.8*8.8;
    }
    static boolean fireDescentGoal(double y,double dy) {
        return y<=DreamArena.FIRE_LAVA_Y+1.5 && dy<0;
    }
    static boolean hasTimeLimit(String stage) { return !stage.equals("mirror") && !stage.equals("water"); }

    private String water(ServerPlayer p,int ticks,double x,double y,double z,Vec3 movement) {
        p.setSprinting(false);
        ensureActors(p);
        p.setAirSupply(p.getMaxAirSupply());
        if(waterSunk(y)) return "You sank out of the dream's ocean.";
        if(waterOutside(x,y,z)) return "You drifted beyond the silver current.";
        if(touchingWaterPocket(x,y,z)) return "The hollow pocket swallowed your breath.";
        double offPath=waterOffPath(x,y,z);
        if(offPath>WATER_PATH_REACH) return "You strayed from the silver path.";
        warnStraying(p,ticks,x,y,z,offPath);
        if(waterPortalGoal(waterPhase,x,y,z)) return "success";
        if(y<=-2) waterSurfaceFailArmed=true;
        if(waterSurfaceFailure(y,waterSurfaceFailArmed)) return "You reached the surface before the submerged portal.";
        Input input=Input.last(p);
        exposure=nextExposure(exposure,p.getXRot());
        if(waterPhase==0 && z>=WATER_DESCENT_Z) waterPhase=1;
        Vec3 current=z>=WATER_RELEASE_Z || waterPhase>=3 ? Vec3.ZERO : waterCurrent(ticks,patternSeed).scale(waterCurrentScale(z));
        // The first pull downward is the trial's own; the current adds no rise or sink to it.
        if(waterPhase==1) current=new Vec3(current.x,0,current.z);
        if(waterPhase==1) {
            descentTicks++;
            // No hidden depth requirement: the shallow routes must reach an open portal too.
            if(descentTicks>=80) waterPhase=2;
        } else if(waterPhase==2 && z>=WATER_RELEASE_Z && y<=-2) waterPhase=3;
        double drift=waterPhase==1 ? -WATER_DESCENT_PULL : waterVerticalHold(y)*.3;
        p.setDeltaMovement(waterSwimVelocity(p.getDeltaMovement(),input,p.getYRot(),p.getXRot(),current,drift));
        p.hurtMarked=true;
        // The aperture always swirls when you are near, and brightens once it will take you.
        if(ticks%4==0 && z>WATER_GOAL_Z-48) {
            double px=origin.getX()+.5,py=origin.getY()+DreamArena.WATER_PORTAL_Y+.5,pz=origin.getZ()+WATER_GOAL_Z+.5;
            p.serverLevel().sendParticles(ParticleTypes.REVERSE_PORTAL,px,py,pz,waterPhase==3 ? 16 : 8,1.1,2.3,.3,.02);
            if(waterPhase==3) p.serverLevel().sendParticles(ParticleTypes.END_ROD,px,py,pz,4,1.1,2.3,.2,.01);
        }
        if(waterPhase==3 && waterPortalGoal(waterPhase,x,y,z)) return "success";
        if(ticks%45==0) sound(p.serverLevel(),p.blockPosition(),AgarthaSounds.cue("dream.water.current"),.9F,1F);
        if(ticks%100==0) sound(p.serverLevel(),p.blockPosition(),AgarthaSounds.cue("dream.water.deep"),1.1F,1F);
        if(waterPhase==1 && ticks%80==0) sound(p.serverLevel(),p.blockPosition(),SoundEvents.PLAYER_HURT_DROWN,.6F,.8F);
        if(ticks%6==0) {
            if(visualEffects) {
                p.serverLevel().sendParticles(ParticleTypes.SQUID_INK,p.getX(),p.getY()-1,p.getZ()+1,exposure/8,2,1,2,.01);
                for(int[] pocket:DreamArena.WATER_POCKETS) {
                    double dx=x-pocket[0],dy=y-pocket[1],dz=z-pocket[2];
                    if(dx*dx+dy*dy+dz*dz<14*14 && ticks%12==0) {
                        for(int point=0;point<8;point++) {
                            double angle=point*Math.PI/4;
                            p.serverLevel().sendParticles(ParticleTypes.BUBBLE,
                                    origin.getX()+pocket[0]+.5+Math.cos(angle)*(pocket[3]+.1),
                                    origin.getY()+pocket[1]+.5,
                                    origin.getZ()+pocket[2]+.5+Math.sin(angle)*(pocket[3]+.1),4,.04,.04,.04,.01);
                        }
                        for(int side:new int[]{-1,1})
                            p.serverLevel().sendParticles(ParticleTypes.BUBBLE,origin.getX()+pocket[0]+.5,
                                    origin.getY()+pocket[1]+.5+side*(pocket[3]+.1),origin.getZ()+pocket[2]+.5,4,.04,.04,.04,.01);
                    }
                }
                // Bubbles drift ahead of the player in the current's direction.
                Vec3 flow=current.lengthSqr()>1e-8 ? current.normalize().scale(2) : Vec3.ZERO;
                p.serverLevel().sendParticles(ParticleTypes.BUBBLE,p.getX()+flow.x,p.getY()+flow.y,p.getZ()+flow.z,8,1,1,1,.04);
            }
        }
        return "";
    }
    static boolean waterPortalGoal(int phase,double x,double y,double z) {
        return phase==3 && Math.abs(x)<=1.4 && Math.abs(y-DreamArena.WATER_PORTAL_Y)<=3
                && Math.abs(z-WATER_GOAL_Z)<=1.4;
    }
    static boolean waterOutside(double x,double y,double z) {
        return Math.abs(x)>DreamArena.WATER_HALF_WIDTH-.5 || z< -11.5
            || z>DreamArena.WATER_END_Z-.5;
    }
    /**
     * The bubbles wall each path in about 4 blocks from its center line. Wandering well past them,
     * 17 blocks from the nearest path (through a gap, or over or under the tube), ends the attempt;
     * the warning starts 2.5 blocks before that. The start area under the platform and the open
     * water around the portal are exempt.
     */
    static final double WATER_PATH_REACH=17, WATER_PATH_WARNING=14.5, WATER_PORTAL_CHAMBER=11;
    static final double WATER_START_AREA_END_Z=28, WATER_START_AREA_FLOOR=-30;
    /** Distance from the body's center to the nearest path, or 0 in the free start area and portal chamber. */
    static double waterOffPath(double x,double y,double z) {
        // The start area: the whole width of the ocean before the paths begin, where you pick one
        // of the four openings. Distance grows smoothly from its edge, so leaving it also passes
        // through the warning first; past it only the paths are open.
        double sy=Math.max(0,WATER_START_AREA_FLOOR-y),sz=Math.max(0,z-WATER_START_AREA_END_Z);
        double start=Math.sqrt(sy*sy+sz*sz);
        // Only the small chamber around the portal halo is open water.
        double py=y-DreamArena.WATER_PORTAL_Y,pz=z-DreamArena.WATER_PORTAL_Z;
        double portal=Math.max(0,Math.sqrt(x*x+py*py+pz*pz)-WATER_PORTAL_CHAMBER);
        // The body's center, so a player resting at the path's edge is measured fairly.
        return Math.min(Math.min(start,portal),DreamArena.waterPathDistance(x,y+.9,z));
    }
    static boolean waterStrayed(double x,double y,double z) { return waterOffPath(x,y,z)>WATER_PATH_REACH; }
    /** 0 on the path, rising to 1 at the point where straying ends the attempt. */
    static double waterStrayWarning(double offPath) {
        return Math.clamp((offPath-WATER_PATH_WARNING)/(WATER_PATH_REACH-WATER_PATH_WARNING),0,1);
    }
    /** A sound only this player hears, at their position. */
    private static void privateSound(ServerPlayer p,SoundEvent sound,float volume,float pitch) {
        if(p.connection==null) return;
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound),
                net.minecraft.sounds.SoundSource.HOSTILE,p.getX(),p.getY(),p.getZ(),volume,pitch,p.getRandom().nextLong()));
    }
    /**
     * Past the tube wall: a chime that quickens and rises in pitch as you near the limit, and a
     * silver trail pointing back to the nearest path. Not cosmetic, so shown with effects off too.
     */
    private void warnStraying(ServerPlayer p,int ticks,double x,double y,double z,double offPath) {
        double warning=waterStrayWarning(offPath);
        if(warning<=0) { waterStrayWarned=false; return; }
        if(!waterStrayWarned) {
            waterStrayWarned=true;
            privateSound(p,AgarthaSounds.cue("dream.water.stray"),.9F,1F);
        }
        int interval=warning>.6 ? 6 : 12;
        if(ticks%interval==0)
            privateSound(p,AgarthaSounds.cue("dream.water.stray_near"),1F, (float)(.9+warning*.5));
        if(ticks%3==0) {
            double[] back=DreamArena.waterNearestPathPoint(x,y+.9,z);
            double dx=back[0]-x,dy=back[1]-(y+.9),dz=back[2]-z,length=Math.sqrt(dx*dx+dy*dy+dz*dz);
            if(length<.01) return;
            for(int i=1;i<=5;i++) {
                double t=i*.8/length;
                if(t>1) break;
                p.serverLevel().sendParticles(p,ParticleTypes.END_ROD,true,
                        origin.getX()+.5+x+dx*t,origin.getY()+y+.9+dy*t,origin.getZ()+.5+z+dz*t,1,.03,.03,.03,0);
            }
        }
    }
    /** The ocean has no floor: past its bottom you fall out, and a few blocks below that the dream ends. */
    static boolean waterSunk(double y) { return y<DreamArena.WATER_BOTTOM_Y-3; }
    static boolean waterSurfaceFailure(double y,boolean dived) { return dived && y>=0; }
    /**
     * The server sees the swimmer a tick or so after their screen does, and a fast swimmer covers
     * about 0.3 blocks a tick. Contact counts 0.2 blocks before the body box reaches the air, so the
     * attempt ends as the player sees themselves enter it rather than a moment after.
     */
    static final double WATER_POCKET_CONTACT_LEAD=.2;
    /**
     * True as soon as the swimmer's body (feet at y, 1.8 tall, .6 wide) overlaps any air block of a
     * pocket. Exact to the blocks you see, including the stepped edges a sphere test would miss.
     */
    static boolean touchingWaterPocket(double x,double y,double z) {
        double lead=WATER_POCKET_CONTACT_LEAD;
        // Arena-relative x and z are measured from block centers; y from block bottoms.
        int minX=(int)Math.floor(x-.3-lead+.5), maxX=(int)Math.ceil(x+.3+lead+.5)-1;
        int minY=(int)Math.floor(y-lead), maxY=(int)Math.ceil(y+1.8+lead)-1;
        int minZ=(int)Math.floor(z-.3-lead+.5), maxZ=(int)Math.ceil(z+.3+lead+.5)-1;
        for(int[] pocket:DreamArena.WATER_POCKETS) {
            int r=pocket[3];
            if(Math.abs(x-pocket[0])>r+2 || Math.abs(y+.9-pocket[1])>r+3 || Math.abs(z-pocket[2])>r+2) continue;
            for(int bx=minX;bx<=maxX;bx++) for(int by=minY;by<=maxY;by++) for(int bz=minZ;bz<=maxZ;bz++)
                if(DreamArena.waterPocketInterior(bx-pocket[0],by-pocket[1],bz-pocket[2],r)) return true;
        }
        return false;
    }
    private static double square(double value) { return value*value; }
    /** Where the first pull downward begins. */
    static final int WATER_DESCENT_Z=51;
    /** How much stronger the current is at {@code z}: 1 at the start, rising evenly to the release. */
    static double waterCurrentScale(double z) {
        double t=Math.clamp(z/WATER_RELEASE_Z,0,1);
        return 1+t*(WATER_CURRENT_END/WATER_CURRENT_MAX-1);
    }
    static Vec3 waterCurrent(int ticks) { return waterCurrent(ticks,0); }
    /**
     * The current at {@code ticks}, before {@link #waterCurrentScale}: on two of the three axes at
     * once, one clearly faster than the other. Which two, which is faster and which way they flow
     * change every {@link #WATER_CURRENT_SEGMENT_STEPS} steps; strengths change every step, and
     * each step blends smoothly into the next.
     */
    static Vec3 waterCurrent(int ticks,int seed) {
        int step=Math.floorDiv(ticks,WATER_CURRENT_STEP_TICKS);
        double progress=Math.floorMod(ticks,WATER_CURRENT_STEP_TICKS)/(double)WATER_CURRENT_STEP_TICKS;
        progress=progress*progress*(3-2*progress);
        Vec3 from=waterCurrentTarget(step,seed),to=waterCurrentTarget(step+1,seed);
        return from.add(to.subtract(from).scale(progress));
    }
    static final int WATER_CURRENT_STEP_TICKS=18, WATER_CURRENT_SEGMENT_STEPS=4;
    /**
     * How strong each axis can run, as a share of {@link #WATER_CURRENT_MAX}: sideways fully, along
     * the course (forward or back) at 60%, so swimming always makes headway, and up or down at 35%,
     * so it cannot carry a diver to the surface faster than they can swim down.
     */
    static final double[] WATER_CURRENT_AXIS={1,.35,.6};
    /** The faster axis runs at 60-100% of its reach, the slower at 15-40%. */
    static final double WATER_CURRENT_FAST_MIN=.6, WATER_CURRENT_SLOW_MAX=.4, WATER_CURRENT_SLOW_MIN=.15;
    static Vec3 waterCurrentTarget(int step,int seed) {
        long segment=mix((long)seed*31+Math.floorDiv(step,WATER_CURRENT_SEGMENT_STEPS));
        long strength=mix(((long)seed<<20)^step*0x632BE59BD9B4E019L);
        int still=(int)Math.floorMod(segment,3);
        int a=(still+1)%3,b=(still+2)%3;
        // The faster axis is the one with the greater reach, so the two speeds always differ.
        int fast=WATER_CURRENT_AXIS[a]>=WATER_CURRENT_AXIS[b] ? a : b, slow=fast==a ? b : a;
        double fastShare=WATER_CURRENT_FAST_MIN+unit(strength)*(1-WATER_CURRENT_FAST_MIN);
        double slowShare=WATER_CURRENT_SLOW_MIN+unit(strength>>>21)*(WATER_CURRENT_SLOW_MAX-WATER_CURRENT_SLOW_MIN);
        double[] c=new double[3];
        c[fast]=((segment>>>8&1)==0 ? 1 : -1)*fastShare*WATER_CURRENT_AXIS[fast]*WATER_CURRENT_MAX;
        c[slow]=((segment>>>9&1)==0 ? 1 : -1)*slowShare*WATER_CURRENT_AXIS[slow]*WATER_CURRENT_MAX;
        return new Vec3(c[0],c[1],c[2]);
    }
    private static long mix(long value) {
        value+=0x9E3779B97F4A7C15L;
        value=(value^(value>>>30))*0xBF58476D1CE4E5B9L;
        value=(value^(value>>>27))*0x94D049BB133111EBL;
        return value^(value>>>31);
    }
    private static double unit(long value) { return ((value>>>11)&((1L<<21)-1))/(double)(1L<<21); }
    static double waterVerticalHold(double y) {
        return Math.clamp((DreamArena.WATER_PORTAL_Y-y)*.06,-.05,.05);
    }
    static final double WATER_SWIM_ACCEL=.045, WATER_SWIM_DRAG=.85, WATER_SWIM_MAX=.32, WATER_DESCENT_PULL=.02;
    /**
     * One swim stroke: W/S follow the look direction, A/D strafe, jump/sneak rise and sink. The
     * input is normalised first, so every direction accelerates equally; the current and the
     * depth drift are added on top. Terminal speed is about .3 blocks/tick in any direction.
     */
    static Vec3 waterSwimVelocity(Vec3 v,Input input,float yawDeg,float pitchDeg,Vec3 current,double drift) {
        double yaw=Math.toRadians(yawDeg),pitch=Math.toRadians(pitchDeg);
        double fwd=(input.forward()?1:0)-(input.backward()?1:0),side=(input.left()?1:0)-(input.right()?1:0);
        double up=(input.jump()?1:0)-(input.shift()?1:0);
        double sin=Math.sin(yaw),cos=Math.cos(yaw),flat=Math.cos(pitch);
        double dx=fwd*-sin*flat+side*cos,dy=fwd*-Math.sin(pitch)+up,dz=fwd*cos*flat+side*sin;
        double len=Math.sqrt(dx*dx+dy*dy+dz*dz);
        if(len>1) { dx/=len;dy/=len;dz/=len; }
        double x=v.x*WATER_SWIM_DRAG+dx*WATER_SWIM_ACCEL+current.x;
        double y=v.y*WATER_SWIM_DRAG+dy*WATER_SWIM_ACCEL+drift+current.y;
        double nz=v.z*WATER_SWIM_DRAG+dz*WATER_SWIM_ACCEL+current.z;
        double speed=Math.sqrt(x*x+y*y+nz*nz);
        if(speed>WATER_SWIM_MAX) { double k=WATER_SWIM_MAX/speed;x*=k;y*=k;nz*=k; }
        return new Vec3(x,y,nz);
    }

    static int nextExposure(int current,float pitch) {
        return pitch>WATER_DOWN_PITCH ? Math.min(WATER_EXPOSURE_LIMIT,current+1) : Math.max(0,current-2);
    }
    private void ensureActors(ServerPlayer p) {
        if(stage.equals("mirror") && silhouette==null) {
            silhouette=actor(p.serverLevel(),Items.NETHERITE_CHESTPLATE);
            silhouette.setInvisible(true);
            silhouette.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.WITHER_SKELETON_SKULL));
            identify(silhouette,p,MIRROR_SHADOW_PREFIX,"");
            silhouette.addTag("agartha_dream_shadow");
        }
        if(stage.equals("mirror") && reflection==null) {
            reflection=actor(p.serverLevel(),Items.LEATHER_CHESTPLATE);
            reflection.addTag("agartha_dream_reflection");
            identify(reflection,p,MIRROR_REFLECTION_PREFIX,"");
            for(EquipmentSlot slot:new EquipmentSlot[]{EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET})
                if(!p.getItemBySlot(slot).isEmpty()) reflection.setItemSlot(slot,p.getItemBySlot(slot).copy());
            ItemStack head=new ItemStack(Items.PLAYER_HEAD);
            head.set(DataComponents.PROFILE,new ResolvableProfile(p.getGameProfile()));
            reflection.setItemSlot(EquipmentSlot.HEAD,head);
        }
    }
    private static void identify(ArmorStand actor,ServerPlayer owner,String prefix,String suffix) {
        actor.setCustomName(Component.literal(prefix+owner.getUUID()+(suffix.isEmpty() ? "" : ":"+suffix)));
        actor.setCustomNameVisible(false);
        actor.addTag("agartha_dream_owner:"+owner.getUUID());
    }
    private ArmorStand actor(ServerLevel level,net.minecraft.world.item.Item chest) {
        ArmorStand a=new ArmorStand(level,origin.getX()+0.5,origin.getY()+1,origin.getZ()+49) {
            @Override public boolean shouldBeSaved() { return false; }
        };
        a.setNoGravity(true);
        a.setInvulnerable(true);
        a.getEntityData().set(ArmorStand.DATA_CLIENT_FLAGS,
                (byte)(a.getEntityData().get(ArmorStand.DATA_CLIENT_FLAGS) | ArmorStand.CLIENT_FLAG_MARKER));
        // Marker actors have no collisions, equipment interaction, damage, loot or combat target.
        a.setNoBasePlate(true);
        a.setShowArms(true);
        a.addTag("agartha_dream_cosmetic");
        a.setItemSlot(EquipmentSlot.CHEST,new ItemStack(chest));
        a.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.NETHERITE_LEGGINGS));
        level.addFreshEntity(a);
        return a;
    }
    private static void sound(ServerLevel level,BlockPos pos,SoundEvent sound,float volume,float pitch) {
        level.playSound(null,pos,sound,SoundSource.AMBIENT,volume,pitch);
    }
    private static void push(ServerPlayer p,double x,double y,double z) {
        p.setDeltaMovement(p.getDeltaMovement().add(x,y,z));
        p.hurtMarked=true;
    }
    /** Called by the manager only for attacks accepted during the running trial. */
    public void attacked() {
        if(!result.isEmpty()) return;
        if(attackFails(stage)) finish("You attacked your reflection.");
    }
    static boolean attackFails(String stage) { return stage.equals("mirror"); }
    public void cleanup(ServerLevel level) { close(); }
    public float exposure() { return exposure/(float)WATER_EXPOSURE_LIMIT; }
    /**
     * What a player is told when a trial fails: one vague line per trial, so the rules stay theirs
     * to work out. The exact reason is logged, and shown only in debug attempts.
     */
    public static String failureText(String stage) {
        return switch(stage) {
            case "air" -> "The sky gave way beneath you.";
            case "mirror" -> "The mirror would not let you through.";
            case "fire" -> "The fire took the dream from you.";
            case "water" -> "The deep let go of you.";
            default -> "The dream slipped away.";
        };
    }
    private String finish(String outcome) { result=outcome; close(); return result; }
    @Override public void close() {
        if(reflection!=null) reflection.discard();
        if(silhouette!=null) silhouette.discard();
        clearRoomReflections();
        reflection=null;
        silhouette=null;
    }
}
