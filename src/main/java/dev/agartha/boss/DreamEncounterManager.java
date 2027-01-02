package dev.agartha.boss;

import dev.agartha.Agartha;
import dev.agartha.crossing.AgarthaAttachments;
import dev.agartha.network.DreamStatePayload;
import dev.agartha.quest.QuestEvents;
import dev.agartha.registry.AgarthaItems;
import dev.agartha.vril.Spells;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Solo, server-authoritative dream lifecycle. No client-reported completion is accepted. */
public final class DreamEncounterManager {
    public static final ResourceKey<Level> ASTRAL = ResourceKey.create(Registries.DIMENSION,
            Identifier.fromNamespaceAndPath(Agartha.MOD_ID,"agartha_astral_real"));
    private static final UUID NONE = new UUID(0,0);
    private static final Identifier FIRE_FATIGUE=Identifier.fromNamespaceAndPath(Agartha.MOD_ID,"dream_fire_fatigue");
    private static final Identifier MIRROR_CREEP=Identifier.fromNamespaceAndPath(Agartha.MOD_ID,"dream_mirror_creep");
    /** Walking speed in the Mirror, as a fraction of normal: a careful walk, a little faster than sneaking (0.3). */
    static final double MIRROR_SPEED=.45;
    private static final ResourceKey<Level> AGARTHA=ResourceKey.create(Registries.DIMENSION,
            Identifier.fromNamespaceAndPath(Agartha.MOD_ID,"agartha"));
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private static final Map<UUID, Options> OPTIONS = new HashMap<>();
    private static final Map<UUID, Long> STATUS_AT = new HashMap<>();
    private static final Set<UUID> SLEEPING = new HashSet<>();
    private static final Map<UUID, UUID> FACTION_OFFERS = new HashMap<>();
    private static final class Options { boolean chance=true, conditions=true, lessonChance=true, lessonConditions=true, visualEffects=true; }
    private static final class Session {
        final UUID id = UUID.randomUUID();
        final String stage;
        final boolean debug;
        String state="sleeping", phase="";
        int ticks, slot=-1, chunkIndex;
        /** The arena is already built in its slot (staged while the offer was open). */
        boolean built, arrived, clientReady;
        long arrivalNanos, introStartNanos;
        boolean lessonNeedsFocus;
        boolean visualEffects=true;
        String originDimension="";
        net.minecraft.world.phys.Vec3 anchor;
        DreamTrials trials;
        GuardianFight fight;
        /** A lesson dream ({@link DreamLessons}) rather than a trial or the Guardian. */
        final boolean lesson;
        /** The night recorded before this sleep's roll, restored when the sleep is interrupted. */
        long previousSleep=Long.MIN_VALUE;
        Session(String stage, boolean debug) { this.stage=stage; this.debug=debug; lesson=DreamLessons.isLesson(stage); }
    }
    private DreamEncounterManager() {}
    public static DreamProgress progress(ServerPlayer p) { return p.getData(AgarthaAttachments.DREAM); }
    /** Read-only diagnostic token; possession never bypasses player/session ownership checks. */
    public static UUID sessionId(ServerPlayer p) {
        Session s=SESSIONS.get(p.getUUID());return s==null?NONE:s.id;
    }
    /** Server-only inspection for diagnostics/validation; never authorizes client progression. */
    public record MirrorInspection(int phase,int normalSide,boolean shadowAbsent) {}
    public static Optional<MirrorInspection> inspectMirror(ServerPlayer p) {
        Session s=SESSIONS.get(p.getUUID());
        return s!=null && s.trials!=null && s.stage.equals("mirror")
                ? Optional.of(new MirrorInspection(s.trials.mirrorPhase(),s.trials.normalSide(),s.trials.shadowAbsent()))
                : Optional.empty();
    }
    private static Options options(ServerPlayer p) { return OPTIONS.computeIfAbsent(p.getUUID(), x->new Options()); }
    public static boolean inDream(ServerPlayer p) { return p.level().dimension().equals(ASTRAL); }
    public static boolean isDebug(ServerPlayer p) {
        Session s=SESSIONS.get(p.getUUID()); return s!=null && s.debug && inDream(p);
    }
    /** The stage of the player's running dream, or "" outside a running dream. */
    public static String runningStage(ServerPlayer p) {
        Session s=SESSIONS.get(p.getUUID());
        return s!=null && inDream(p) && "running".equals(s.state) ? s.stage : "";
    }
    public static boolean restricted(ServerPlayer p) {
        Session s=SESSIONS.get(p.getUUID());
        return inDream(p) && (s==null || !s.stage.equals("guardian") || !s.state.equals("running"));
    }
    public static boolean canCastSpell(ServerPlayer p, List<Identifier> ids) {
        if(!inDream(p)) return true;
        Session s=SESSIONS.get(p.getUUID());
        if(s!=null && s.lesson) return "running".equals(s.state) && DreamLessons.allows(s.stage,ids);
        String effect=ids.size()>1 ? ids.get(1).getPath() : "";
        return s!=null && spellAllowed(s.stage,s.state,effect);
    }
    /** Spells in the Guardian fight cost this share of their waking-world Vril (1.3 in 2.0.5.2). */
    public static final float GUARDIAN_VRIL_COST=0.3F;
    /**
     * What a spell costs here, as a factor of its usual Vril: 1 outside a dream, {@link #GUARDIAN_VRIL_COST}
     * against the Guardian, and 0 in the trials (where only Dash is allowed, and free).
     */
    public static float spellCostFactor(ServerPlayer p) {
        if(!inDream(p)) return 1F;
        Session s=SESSIONS.get(p.getUUID());
        return s!=null && "guardian".equals(s.stage) ? GUARDIAN_VRIL_COST : 0F;
    }
    static boolean spellAllowed(String stage,String state,String effect) {
        if(!"running".equals(state)) return false;
        if("guardian".equals(stage)) return true;
        return ("air".equals(stage) || "water".equals(stage)) && "dash".equals(effect);
    }
    public static void register() {
        NeoForge.EVENT_BUS.addListener(DreamEncounterManager::tick);
        // Last of all, so the Guardian's phase limit caps the hit after every bonus has been applied.
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, DreamEncounterManager::damage);
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent.class,e->{
            if(e.getLevel() instanceof ServerLevel level && level.dimension().equals(ASTRAL)
                    && e.getSpawnType()!=net.minecraft.world.entity.EntitySpawnReason.COMMAND) e.setSpawnCancelled(true);
        });
        NeoForge.EVENT_BUS.addListener(LivingDeathEvent.class, e->{
            if(e.getEntity() instanceof ServerPlayer p && inDream(p)) {
                e.setCanceled(true); p.setHealth(1); finish(p,false,"You were unable to overcome the threshold.",false);
            }
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, e->{
            if(e.getEntity() instanceof ServerPlayer p) {
                if(progress(p).active()||inDream(p)) recover(p);
                else { releaseStaleChunks(p); returnDroppedItems(p); DreamLessons.end(p); }
            }
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,
                net.neoforged.neoforge.event.entity.item.ItemTossEvent.class,e->{
            if(e.getPlayer() instanceof ServerPlayer p && inDream(p)) {
                ItemStack stack=e.getEntity().getItem();
                if(!stack.isEmpty()) progress(p).pendingDrops.add(stack.copy());
                // Toss already removed the stack from inventory; cancelling alone would destroy it.
                e.setCanceled(true); e.getEntity().discard();
            }
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e->{
            if(e.getEntity() instanceof ServerPlayer p) {
                Session s=SESSIONS.remove(p.getUUID());
                if(s!=null) cleanup(p,s);
                SLEEPING.remove(p.getUUID()); STATUS_AT.remove(p.getUUID()); FACTION_OFFERS.remove(p.getUUID());
            }
        });
        NeoForge.EVENT_BUS.addListener(AttackEntityEvent.class,e->{
            if(e.getEntity() instanceof ServerPlayer p && inDream(p)) {
                Session s=SESSIONS.get(p.getUUID());
                if(s==null || s.fight==null || !s.fight.owns(e.getTarget())) {
                    e.setCanceled(true); if(s!=null && s.trials!=null) s.trials.attacked();
                }
            }
        });
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickBlock.class,e->{
            if(e.getEntity() instanceof ServerPlayer p && inDream(p)) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.LeftClickBlock.class,e->{
            if(e.getEntity() instanceof ServerPlayer p && inDream(p)) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.level.block.BreakBlockEvent.class,e->{
            if(e.getPlayer() instanceof ServerPlayer p && inDream(p)) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickItem.class,e->{
            if(e.getEntity() instanceof ServerPlayer p && inDream(p) &&
                ((restricted(p) && !(p.getItemInHand(e.getHand()).is(dev.agartha.registry.AgarthaMagic.VRIL_FOCUS)
                    && canCastSpell(p,Spells.data(p).prepared(dev.agartha.item.VrilFocusItem.slotKind(p)))))
                || p.getItemInHand(e.getHand()).is(net.minecraft.world.item.Items.TRIDENT)
                    || p.getItemInHand(e.getHand()).is(net.minecraft.world.item.Items.ENDER_PEARL)
                    || p.getItemInHand(e.getHand()).is(net.minecraft.world.item.Items.CHORUS_FRUIT)
                    || p.getItemInHand(e.getHand()).is(dev.agartha.registry.AgarthaEntities.SPIRIT_SKIFF_ITEM.get())))
                e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(EntityTeleportEvent.class,e->{
            if(e.getEntity() instanceof ServerPlayer p && inDream(p)) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(EntityMountEvent.class,e->{
            if(e.getEntity() instanceof ServerPlayer p && inDream(p) && e.isMounting()) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class,e->{
            SESSIONS.clear(); OPTIONS.clear(); STATUS_AT.clear(); SLEEPING.clear(); FACTION_OFFERS.clear();
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.server.ServerStoppingEvent.class,e->{
            for(ServerPlayer p:List.copyOf(e.getServer().getPlayerList().getPlayers())) {
                Session s=SESSIONS.get(p.getUUID());
                if(s!=null) { finish(p,false,"The server is stopping; your progress is safe.",true);close(p,s); }
            }
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent.class,e->{
            if(e.getEntity().entityTags().contains("agartha_dream_guardian")) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.living.LivingDropsEvent.class,e->{
            if(e.getEntity().entityTags().contains("agartha_dream_guardian")) e.setCanceled(true);
        });
    }

    private static boolean eligible(ServerPlayer p) {
        var d=Spells.data(p);
        return !progress(p).victory && (!options(p).conditions ||
                ((progress(p).route || advancement(p,"beyond_threshold/astral_route"))
                && d.vril()>=DreamBalance.ENTRY_VRIL && d.availableAttunement()>=DreamBalance.ENTRY_ATTUNEMENT));
    }
    private static boolean advancement(ServerPlayer p,String path) {
        var a=p.level().getServer().getAdvancements().get(Identifier.fromNamespaceAndPath(Agartha.MOD_ID,path));
        return a!=null && p.getAdvancements().getOrStartProgress(a).isDone();
    }
    /** The Astral road: read in the drowned observatory under Atlantis's Pantheon (its seal or its Star Lens). */
    public static void unlock(ServerPlayer p) {
        if(progress(p).route) return;
        progress(p).route=true;
        QuestEvents.fire(p,"guardian_route");
        p.sendSystemMessage(Component.translatable("story.agartha.guardian.route"));
    }
    public static void tick(PlayerTickEvent.Post e) {
        if(!(e.getEntity() instanceof ServerPlayer p)) return;
        Session s=SESSIONS.get(p.getUUID());
        if(!inDream(p) && !progress(p).active() && p.tickCount%20==0) {
            clearDreamMovement(p); returnDroppedItems(p);
        }
        if(s==null && progress(p).active()) { recover(p); return; }
        if(s==null && inDream(p)) { recover(p); return; }
        if(s!=null && inDream(p)) {
            if(!s.stage.equals("water")) p.setShiftKeyDown(false);
            if(p.containerMenu!=p.inventoryMenu) p.closeContainer();
        }
        if(s==null) {
            if(!p.isSleeping()) { SLEEPING.remove(p.getUUID()); return; }
            if(!SLEEPING.add(p.getUUID()) || !dreamSleepDimension(p.level().dimension())) return;
            DreamProgress d=progress(p);
            long night=p.level().getOverworldClockTime()/24000;
            Options settings=options(p);
            boolean alreadySlept=d.lastSleep==night;
            // With lesson conditions disabled, allow repeated attempts, including already learned lessons.
            DreamLessons.Lesson lesson=(!alreadySlept || !settings.lessonConditions)
                    ? DreamLessons.pick(p,settings.lessonConditions) : null;
            boolean trial=!alreadySlept && eligible(p);
            if(lesson==null && !trial) return;
            long previousSleep=d.lastSleep;
            d.lastSleep=night;
            String stage=null;
            if(lesson!=null && (!settings.chance || !settings.lessonChance
                    || p.getRandom().nextDouble()<lessonDreamChance(p))) stage=lesson.stage();
            else if(trial && (!options(p).chance || p.getRandom().nextDouble()<dreamChance(p))) stage=d.next();
            if(stage==null) return;
            s=new Session(stage,DreamLessons.isLesson(stage)
                    ? !settings.chance || !settings.lessonChance || !settings.lessonConditions
                    : !settings.chance || !settings.conditions);
            s.lessonNeedsFocus=s.lesson && settings.lessonConditions;
            s.visualEffects=options(p).visualEffects;
            BlockPos bed=p.getSleepingPos().orElse(p.blockPosition());
            s.anchor=new net.minecraft.world.phys.Vec3(bed.getX()+.5,bed.getY(),bed.getZ()+.5);
            s.originDimension=p.level().dimension().identifier().toString();
            s.previousSleep=previousSleep;
            SESSIONS.put(p.getUUID(),s);
        }
        // An expensive arena build can leave the integrated server several seconds behind.
        // Never burn through the opening during its burst of catch-up ticks.
        if (s.state.equals("intro") && s.clientReady
                && System.nanoTime()-s.introStartNanos < (s.ticks+1)*50_000_000L) {
            freezeSurvival(p);
            return;
        }
        s.ticks++;
        try {
            switch(s.state) {
                case "sleeping" -> {
                    // Let vanilla complete its sleep/morning transition; an interrupted sleep is not an entry.
                    if(!p.isSleeping()) {
                        if(p.getSleepTimer()<100) {
                            // Not an entry, and not the night's roll either: sleeping again tonight may dream.
                            progress(p).lastSleep=s.previousSleep;
                            SESSIONS.remove(p.getUUID()); break;
                        }
                        offer(p,s);
                    }
                }
                case "offer" -> {
                    if(s.ticks>DreamBalance.OFFER_LIMIT) decline(p,s);
                    // Ready the dream while the player reads the offer; accepting then only has to enter it.
                    else if(s.slot>=0 && !s.built) stageArena(p,s);
                }
                case "preparing" -> prepare(p,s);
                case "intro" -> {
                    hold(p,s);
                    if(s.stage.equals("guardian") && s.visualEffects && s.ticks%2==0) {
                        BlockPos o=DreamArena.origin(s.slot);
                        double radius=4*(1-s.ticks/(double)DreamBalance.INTRO_TICKS);
                        for(int i=0;i<16;i++) {
                            double angle=i*Math.PI/8+s.ticks*.08;
                            p.level().sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                                    o.getX()+.5+radius*Math.cos(angle),o.getY()+3+radius*Math.sin(angle),
                                    o.getZ()+8.5,1,0,0,0,.005);
                        }
                    }
                    if(s.trials!=null) { s.trials.intro(p.level(),s.ticks,p); s.trials.present(p); }
                    if(s.ticks>=DreamArena.introTicks(s.stage)) {
                        s.state="running"; s.ticks=0;
                        if(s.lesson) resendArenaLight(p,s);
                        if(s.stage.equals("guardian")) {
                            s.fight=new GuardianFight(p,DreamArena.origin(s.slot),s.phase);
                            if(!s.fight.start(p.level())) { finish(p,false,"Guardian loading failed.",true); break; }
                        }
                    }
                    if(s.ticks%10==0) send(p,s,"The memory closes behind you.");
                }
                case "running" -> {
                    if(!inDream(p)) { finish(p,false,"Dream interrupted by a dimension change.",true); break; }
                    if(s.lesson && s.ticks==40) resendArenaLight(p,s);
                    freezeSurvival(p,freezeHunger(s.stage));
                    trialMovement(p,s);
                    if(p.getAbilities().flying || p.getAbilities().mayfly) {
                        p.getAbilities().flying=false; p.getAbilities().mayfly=false; p.onUpdateAbilities();
                    }
                    if(p.isFallFlying()) p.stopFallFlying();
                    if(p.isPassenger()) p.stopRiding();
                    String result=s.lesson?LessonArenas.tick(p,DreamArena.origin(s.slot),s.stage)
                            :s.trials!=null?s.trials.tick(p,s.ticks):s.fight.tick(p,s.ticks);
                    if(!result.isEmpty()) {
                        boolean passed=result.equals("success");
                        String shown=result;
                        if(!passed && s.lesson) shown="The lesson slipped away. It will come to you again.";
                        else if(!passed && s.trials!=null) {
                            // The player only learns that the trial failed, never which rule broke it.
                            Agartha.LOGGER.debug("Dream trial {} failed for {}: {}",s.stage,p.getUUID(),result);
                            shown=DreamTrials.failureText(s.stage)+(s.debug?" (Debug: "+result+")":"");
                        }
                        finish(p,passed,shown,false); break;
                    }
                    if(s.lesson && s.ticks>DreamLessons.TIME_LIMIT) {
                        finish(p,false,"The lesson faded before you found the way. It will come to you again.",false); break;
                    }
                    if(s.trials!=null && DreamTrials.hasTimeLimit(s.stage) && s.ticks>DreamBalance.TRIAL_LIMIT) {
                        finish(p,false,"The memory faded before you passed.",false); break;
                    }
                    if(s.ticks%10==0) send(p,s,s.stage.equals("guardian")?s.fight.phase()
                            :s.lesson?LessonArenas.hint(s.stage):"Follow the dream forward.");
                }
                case "result" -> {
                    if(s.ticks>=60) { close(p,s); if(progress(p).victory && progress(p).faction.isEmpty()) requestStatus(p); }
                }
                default -> finish(p,false,"Invalid dream state.",true);
            }
        } catch(Exception failure) {
            Agartha.LOGGER.error("Dream session {} failed for {}",s.id,p.getUUID(),failure);
            finish(p,false,"The dream could not continue. No penalty was applied.",true);
        }
    }
    private static void offer(ServerPlayer p,Session s) {
        if(s.anchor==null) { s.anchor=p.position();s.originDimension=p.level().dimension().identifier().toString(); }
        s.state="offer"; s.ticks=0;
        send(p,s,offerText(s));
        reserveSlot(p,s);
    }
    /** Claims a free arena slot for this offer, or leaves it to be claimed on acceptance. */
    private static void reserveSlot(ServerPlayer p,Session s) {
        if(s.slot>=0 || SESSIONS.values().stream().filter(a->a.slot>=0).count()>=DreamBalance.MAX_SESSIONS) return;
        int slot=0;
        while(true) { final int candidate=slot; if(SESSIONS.values().stream().noneMatch(a->a.slot==candidate)) break; slot++; }
        s.slot=slot; s.chunkIndex=0; s.built=false;
        releaseStaleChunks(p);
    }
    private static String offerText(Session s) {
        if(s.lesson) return DreamLessons.of(s.stage).map(l->"A lesson of the "+pathName(l.path())
                +" stirs in your sleep. Follow it, or wake up? Failing it costs nothing.").orElse("");
        return s.stage.equals("guardian")?"Face your fears, or wake up?":
                "You feel yourself drifting off to some other place. Follow the dream, or force yourself back to consciousness?";
    }
    private static String pathName(dev.agartha.vril.VrilPath path) {
        return switch(path) { case KEEPER->"Keepers"; case HOLLOW->"Hollowed"; case WAYFARER->"Wayfarers"; case SEEKER->"Seekers"; default->"Vril"; };
    }
    public static void choose(ServerPlayer p,UUID id,int choice) {
        if(choice>=2 && choice<=5) {
            Session running=SESSIONS.get(p.getUUID());
            if(running!=null && !running.state.equals("result")) return;
            if(!id.equals(FACTION_OFFERS.get(p.getUUID())) || !progress(p).victory || !progress(p).faction.isEmpty()) return;
            progress(p).faction=new String[]{"keeper","hollow","wayfarer","seeker"}[choice-2];
            FACTION_OFFERS.remove(p.getUUID()); QuestEvents.fire(p,"guardian_faction",choice-1);
            p.sendSystemMessage(Component.translatable("message.agartha.faction.chosen",
                    Component.translatable("screen.agartha.wayshrine.path."+progress(p).faction)));
            // The faction's own glyph (Dawn, Void Collapse, Rift or Hindsight) comes with the choice.
            dev.agartha.vril.Spells.grantUnlocked(p);
            snapshot(p,NONE,"closed","guardian","",0,false); return;
        }
        Session s=SESSIONS.get(p.getUUID());
        if(s==null || !s.id.equals(id) || !s.state.equals("offer")) {
            if(choice==1) rejectAccept(p,id,s);
            return;
        }
        if(choice==0) { decline(p,s); return; }
        if(!s.debug && (!options(p).chance || (s.lesson
                ? !options(p).lessonChance || !options(p).lessonConditions : !options(p).conditions))) {
            p.sendSystemMessage(Component.literal("Debug settings changed after this offer. Close it and start a debug attempt instead."));
            decline(p,s);return;
        }
        if(choice!=1) return;
        if(s.lessonNeedsFocus && !dev.agartha.item.VrilFocusItem.inHotbar(p)) {
            p.sendSystemMessage(Component.literal("A focus is required in your hotbar to enter the lesson."));
            decline(p,s);return;
        }
        if(s.lesson && !s.debug && !DreamLessons.of(s.stage).map(l->DreamLessons.open(p,l)).orElse(false)) {
            p.sendSystemMessage(Component.literal("That lesson has nothing left to teach you."));
            decline(p,s);return;
        }
        if(!s.lesson && !s.debug && !eligible(p)) {
            p.sendSystemMessage(Component.literal("You no longer meet the dream's entry requirements. Recover your Vril/attunement and try another night."));
            decline(p,s);return;
        }
        reserveSlot(p,s);
        if(s.slot<0) {
            p.sendSystemMessage(Component.literal("The dream is full. Try another night.")); decline(p,s); return;
        }
        int slot=s.slot;
        DreamProgress d=progress(p);
        d.session=s.id.toString(); d.originDimension=s.originDimension;
        d.x=s.anchor.x; d.y=s.anchor.y; d.z=s.anchor.z; d.yaw=p.getYRot(); d.pitch=p.getXRot();
        d.health=p.getHealth(); d.food=p.getFoodData().getFoodLevel(); d.saturation=p.getFoodData().getSaturationLevel();
        d.air=p.getAirSupply(); d.flying=p.getAbilities().flying; d.mayfly=p.getAbilities().mayfly; d.noGravity=p.isNoGravity();
        d.slot=slot; d.arenaStage=s.stage; d.outcome="";
        s.state="preparing"; s.ticks=0; send(p,s,"Preparing the Astral Realm…"); cue(p,"dream.enter");
    }
    static String acceptRejectionState(String currentState) { return "offer".equals(currentState)?"offer":"closed"; }
    private static void rejectAccept(ServerPlayer p,UUID requestedId,Session active) {
        if(acceptRejectionState(active==null?null:active.state).equals("offer")) {
            // Re-open the canonical offer without extending its expiry or accepting the stale token.
            send(p,active,offerText(active));
            return;
        }
        snapshot(p,requestedId,"closed",active==null?"":active.stage,"That dream offer is no longer active.",0,
                active!=null && active.debug);
        // A duplicate/stale accept must not cancel a valid entry already loading or a running dream.
        // Re-send its authoritative state after acknowledging rejection; preparing retains blackout legitimately.
        if(active!=null && Set.of("preparing","intro","running","result").contains(active.state))
            send(p,active,active.state.equals("result")?"The dream has already ended.":"The dream is already in progress.");
    }
    /**
     * Loads one arena chunk per tick, then builds the arena once all are loaded. Returns true once
     * the arena stands. Runs during the offer and, if the player accepts sooner, during preparing.
     */
    private static boolean stageArena(ServerPlayer p,Session s) {
        if(s.built) return true;
        ServerLevel level=p.level().getServer().getLevel(ASTRAL);
        if(level==null) return false;
        BlockPos o=DreamArena.origin(s.slot);
        // Spread synchronous chunk acquisition across ticks; never build into unloaded chunks.
        int[] chunks=arenaChunks(o,s.stage);
        int minX=chunks[0], minZ=chunks[1];
        int width=chunks[2]-minX+1, depth=chunks[3]-minZ+1;
        if(s.chunkIndex<width*depth) {
            int cx=minX+s.chunkIndex%width, cz=minZ+s.chunkIndex/width;
            long key=net.minecraft.world.level.ChunkPos.pack(cx,cz);
            if(!level.getForceLoadedChunks().contains(key)) {
                level.setChunkForced(cx,cz,true); progress(p).forcedChunks.add(key);
            }
            level.getChunk(cx,cz); s.chunkIndex++; return false;
        }
        // A crash can leave a previous occupant's boss in a reused cell. Slots are exclusive here.
        level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
                AABB.encapsulatingFullBlocks(o.offset(-100,-40,-100),o.offset(100,59,100)),
                mob->mob.entityTags().contains("agartha_dream_guardian")).forEach(Entity::discard);
        DreamArena.build(level,s.slot,s.stage);
        s.built=true;
        return true;
    }
    public static void clientReady(ServerPlayer p, UUID session) {
        Session s = SESSIONS.get(p.getUUID());
        if (s != null && s.id.equals(session) && s.arrived && s.state.equals("preparing") && inDream(p))
            s.clientReady = true;
    }

    private static void prepare(ServerPlayer p,Session s) {
        freezeSurvival(p);
        ServerLevel level=p.level().getServer().getLevel(ASTRAL);
        if(level==null) { finish(p,false,"Astral dimension unavailable.",true); return; }
        BlockPos o=DreamArena.origin(s.slot);
        if(s.arrived) {
            // Let the dimension loading screen clear before advancing the camera or arena.
            // A large arena build can leave the server catching up dozens of ticks at once.
            if(!s.clientReady && System.nanoTime()-s.arrivalNanos < 10_000_000_000L && p.connection!=null
                    && !(p instanceof net.neoforged.neoforge.common.util.FakePlayer)) return;
            s.introStartNanos=System.nanoTime();
            s.state="intro"; s.ticks=0; send(p,s,"The memory closes behind you."); cue(p,"dream.intro.seal");
            return;
        }
        if(!stageArena(p,s)) return;
        if(!p.teleportTo(level,o.getX()+.5,o.getY()+1,o.getZ()+.5,Set.of(),s.stage.equals("guardian")?0:180,0,true)) {
            finish(p,false,"Could not enter the dream.",true); return;
        }
        p.stopRiding(); p.setNoGravity(false); p.getAbilities().flying=false; p.getAbilities().mayfly=false; p.onUpdateAbilities();
        p.resetFallDistance();
        DreamProgress saved=progress(p);
        saved.suspendedEffects.clear();
        for(var effect:List.of(net.minecraft.world.effect.MobEffects.SPEED,net.minecraft.world.effect.MobEffects.JUMP_BOOST,
                net.minecraft.world.effect.MobEffects.SLOW_FALLING,net.minecraft.world.effect.MobEffects.LEVITATION,
                net.minecraft.world.effect.MobEffects.DOLPHINS_GRACE,dev.agartha.registry.AgarthaMagic.GLIDE)) {
            var instance=p.getEffect(effect);
            if(instance!=null) { saved.suspendedEffects.add(new net.minecraft.world.effect.MobEffectInstance(instance));p.removeEffect(effect); }
        }
        if(s.lesson) DreamLessons.of(s.stage).ifPresent(l->DreamLessons.begin(p,l));
        else if(!s.stage.equals("guardian")) {
            s.trials=new DreamTrials(s.stage,o);
            s.trials.setVisualEffects(s.visualEffects);
            s.trials.intro(level,0);
        }
        s.arrived=true; s.arrivalNanos=System.nanoTime(); s.ticks=0;
    }
    private static void hold(ServerPlayer p,Session s) {
        freezeSurvival(p); BlockPos o=DreamArena.origin(s.slot);
        float yaw=DreamArena.introYaw(s.stage,s.ticks);
        p.teleportTo(p.level(),o.getX()+.5,o.getY()+1,o.getZ()+.5,Set.of(),yaw,0,true);
        p.setDeltaMovement(0,0,0); p.resetFallDistance();
    }
    private static void freezeSurvival(ServerPlayer p) {
        freezeSurvival(p,true);
    }
    private static void freezeSurvival(ServerPlayer p, boolean preserveFood) {
        DreamProgress d=progress(p);
        if (preserveFood) {
            p.getFoodData().setFoodLevel(Math.max(d.food,7));
            p.getFoodData().setSaturation(d.saturation);
        }
        p.setAirSupply(p.getMaxAirSupply());
        p.clearFire(); p.setSharedFlagOnFire(false);
        p.resetFallDistance();
    }
    static boolean freezeHunger(String stage) { return !"guardian".equals(stage); }
    private static void trialMovement(ServerPlayer p,Session s) {
        if(s.stage.equals("water")) p.setSprinting(false);
        if(s.stage.equals("mirror")) {
            p.setSprinting(false);
            p.setShiftKeyDown(false);
        }
        var speed=p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        if(speed==null) return;
        if(s.stage.equals("fire")) {
            double fatigue=-fireFatigue(s.ticks);
            speed.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                    FIRE_FATIGUE,fatigue,net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        } else speed.removeModifier(FIRE_FATIGUE);
        if(s.stage.equals("mirror"))
            speed.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                    MIRROR_CREEP,MIRROR_SPEED-1,net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        else speed.removeModifier(MIRROR_CREEP);
    }
    private static void clearDreamMovement(ServerPlayer p) {
        var speed=p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        if(speed!=null) { speed.removeModifier(FIRE_FATIGUE); speed.removeModifier(MIRROR_CREEP); }
    }
    static double fireFatigue(int ticks) { return .45*Math.clamp(ticks/1800.0,0,1); }
    /** Tonight's dream chance: the configured base, raised by meditating on recent days. */
    public static double dreamChance(ServerPlayer p) {
        return dreamChance(p, dev.agartha.config.AgarthaConfig.DREAM_CHANCE.get());
    }

    /** Lesson dreams receive the same meditation bonus as Guardian trials. */
    public static double lessonDreamChance(ServerPlayer p) {
        return dreamChance(p, dev.agartha.config.AgarthaConfig.LESSON_DREAM_CHANCE.get());
    }

    private static double dreamChance(ServerPlayer p, double base) {
        ServerLevel overworld = p.level().getServer().overworld();
        long dayTime = overworld.getOverworldClockTime();
        var data = dev.agartha.vril.Spells.data(p);
        data.useOverworldMeditationClock(dayTime, overworld.getGameTime());
        long today = dev.agartha.vril.VrilData.meditationDay(dayTime);
        int days = data.meditationDaysWithin(today, dev.agartha.vril.VrilBalance.DREAM_MEDITATION_WINDOW);
        return dev.agartha.vril.VrilBalance.dreamChance(base, days);
    }
    static boolean dreamSleepDimension(ResourceKey<Level> dimension) {
        return dimension.equals(Level.OVERWORLD) || dimension.equals(AGARTHA);
    }
    private static void returnDroppedItems(ServerPlayer p) {
        if(inDream(p) || progress(p).active()) return;
        var drops=progress(p).pendingDrops;
        for(var iterator=drops.iterator();iterator.hasNext();) {
            ItemStack stack=iterator.next();
            p.getInventory().add(stack);
            if(stack.isEmpty()) iterator.remove();
        }
        // A full inventory leaves exact remainders saved, retried when space becomes available.
    }
    /** Whether {@code e} is a dream boss that is guarded right now. */
    public static boolean shielded(Entity e) {
        for (Session s : SESSIONS.values()) if (s.fight != null && s.fight.owns(e)) return s.fight.shielded();
        return false;
    }

    private static void damage(LivingIncomingDamageEvent e) {
        if(e.getEntity() instanceof ServerPlayer preparing) {
            Session loading=SESSIONS.get(preparing.getUUID());
            if(loading!=null && loading.state.equals("preparing")) { e.setCanceled(true); return; }
        }
        if(e.getEntity() instanceof ServerPlayer p && inDream(p) && restricted(p)) {
            // Trial hazards are scripted; fire/lava supply audio, never survival damage or hurt animation.
            e.setCanceled(true);
            return;
        }
        if(e.getEntity() instanceof ServerPlayer burning && inDream(burning)
                && e.getSource().is(net.minecraft.tags.DamageTypeTags.IS_FIRE)) { e.setCanceled(true); return; }
        // Only the owning participant (including their spell projectile) can hurt their boss.
        for(var entry:SESSIONS.entrySet()) {
            Session s=entry.getValue();
            if(s.fight!=null && s.fight.owns(e.getEntity())) {
                // Burning never hurts the Guardian (fire aspect, flame arrows, the floor fire).
                if(e.getSource().is(net.minecraft.tags.DamageTypeTags.IS_FIRE)) {
                    e.setCanceled(true); e.getEntity().clearFire(); return;
                }
                Entity attacker=e.getSource().getEntity();
                if(attacker==null || !attacker.getUUID().equals(entry.getKey())) { e.setCanceled(true); return; }
                float amount=s.fight.limitedDamage(e.getEntity(),e.getAmount());
                // Guarded hits are refused visibly; real hits get a clear impact and the red flash.
                if(amount<=0) { e.setCanceled(true); s.fight.deflected(e.getSource()); }
                else { e.setAmount(amount); s.fight.wounded(amount); }
                return;
            }
        }
    }
    /** A sound for the dreamer alone, wherever they are about to be. */
    private static void cue(ServerPlayer p,String name) {
        if(p.connection==null) return;
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(dev.agartha.registry.AgarthaSounds.cue(name)),
                net.minecraft.sounds.SoundSource.AMBIENT,p.getX(),p.getEyeY(),p.getZ(),1F,1F,p.getRandom().nextLong()));
    }
    private static void finish(ServerPlayer p,boolean success,String reason,boolean abort) {
        Session s=SESSIONS.get(p.getUUID());
        if(s==null || s.state.equals("result")) return;
        DreamProgress d=progress(p);
        String summary=abort?reason:success?"Dream passed: "+s.stage:reason;
        if(s.lesson) {
            // Lessons teach even when started for testing, and never cost anything.
            if(success && !abort) {
                var learned=DreamLessons.of(s.stage).map(l->DreamLessons.teach(p,l)).orElse(List.of());
                summary=learned.isEmpty()?"The lesson is over.":"The lesson stays with you as you wake.";
            }
            cleanup(p,s); returnHome(p); cue(p,"dream.wake");
            s.state="result"; s.ticks=0; send(p,s,summary); p.sendSystemMessage(Component.literal(summary));
            return;
        }
        if(!s.debug && !abort && d.outcome.isEmpty()) {
            // Both attachments serialize together in player data; these main-thread mutations cannot interleave with a save.
            d.outcome=success?"success":"failure";
            if(success) {
                if(s.stage.equals("guardian")) {
                    d.victory=true;
                    QuestEvents.fire(p,"guardian_victory");
                    p.sendSystemMessage(Component.translatable("story.agartha.witness.question"));
                }
                else {
                    int i=TRIALS.indexOf(s.stage);
                    d.completed|=1<<i; QuestEvents.fire(p,"guardian_trial",i+1);
                }
            } else {
                var vril=Spells.data(p); float drain=vril.vril()*dev.agartha.config.AgarthaConfig.DREAM_VRIL_COST.get().floatValue();
                int cost=Math.min(dev.agartha.config.AgarthaConfig.DREAM_ATTUNEMENT_COST.get(),vril.availableAttunement());
                float before=vril.corruption();
                vril.setVril(vril.vril()-drain); vril.spendAttunement(cost);
                vril.addCorruption(dev.agartha.config.AgarthaConfig.DREAM_CORRUPTION_COST.get().floatValue());
                Spells.sync(p); summary+=String.format(java.util.Locale.ROOT," — lost %.1f Vril, %d attunement; +%.1f%% corruption.",drain,cost,(vril.corruption()-before)*100);
            }
        }
        if(s.debug) summary+=" (Debug: progression and costs not saved.)";
        cleanup(p,s); returnHome(p);
        cue(p,abort ? "dream.wake" : !success ? "dream.trial.fail" : s.stage.equals("guardian") ? "dream.guardian.victory" : "dream.trial.pass");
        if(d.victory && !s.debug) claimCore(p);
        s.state="result"; s.ticks=0; send(p,s,summary); p.sendSystemMessage(Component.literal(summary));
    }
    private static void claimCore(ServerPlayer p) {
        DreamProgress d=progress(p);
        if(d.victory && !d.coreClaimed) {
            ItemStack stack=new ItemStack(AgarthaItems.ASTRAL_CORE.get());
            if(p.getInventory().add(stack)) d.coreClaimed=true;
            else p.sendSystemMessage(Component.literal("Your Astral Core is waiting. Make inventory space and reopen Dream status."));
        }
        // The Threshold Verse (given again if lost: the Guardian can't be fought twice) and the Ward.
        if(d.victory) BossRewards.grant(p,BossRewards.Boss.GUARDIAN);
    }
    private static void cleanup(ServerPlayer p,Session s) {
        clearDreamMovement(p);
        if(s.trials!=null) { s.trials.close(); s.trials=null; }
        ServerLevel level=p.level().getServer().getLevel(ASTRAL);
        if(level!=null && s.slot>=0) {
            if(s.fight!=null) { s.fight.cleanup(level); s.fight=null; }
            // An offer that never finished staging has nothing built to clear.
            if(s.built) DreamArena.clear(level,s.slot,s.stage);
            releaseChunks(level,progress(p));
        }
    }
    private static void returnHome(ServerPlayer p) {
        DreamProgress d=progress(p); if(!d.active() && !inDream(p)) return;
        ServerLevel level=null;
        try { level=p.level().getServer().getLevel(ResourceKey.create(Registries.DIMENSION,Identifier.parse(d.originDimension))); }
        catch(Exception ignored) {}
        if(level==null || level.dimension().equals(ASTRAL)) level=p.level().getServer().overworld();
        // Prefer ground at or below where the player left (a debug start can be mid-air), then
        // their own respawn point, then the world spawn. Each search loads its chunks first: an
        // unloaded chunk reads as empty and once returned players into the void.
        BlockPos safe=landing(level,BlockPos.containing(d.x,d.y,d.z));
        if(safe==null) {
            var respawn=p.getRespawnConfig();
            ServerLevel bed=respawn==null ? null : p.level().getServer().getLevel(respawn.respawnData().dimension());
            if(bed!=null && !bed.dimension().equals(ASTRAL)) {
                BlockPos at=landing(bed,respawn.respawnData().pos());
                if(at!=null) { level=bed; safe=at; }
            }
        }
        if(safe==null) {
            ServerLevel overworld=p.level().getServer().overworld();
            BlockPos spawn=overworld.getRespawnData().pos(); BlockPos at=landing(overworld,spawn);
            if(at==null) {
                overworld.getChunk(spawn.getX()>>4,spawn.getZ()>>4);
                at=overworld.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,spawn);
            }
            level=overworld; safe=at;
        }
        if(!p.teleportTo(level,safe.getX()+.5,safe.getY(),safe.getZ()+.5,Set.of(),d.yaw,d.pitch,true)) return;
        // Never carry dream/spell flight home. Creative/spectator retain only their native permission.
        p.getAbilities().mayfly=p.isCreative() || p.isSpectator(); p.getAbilities().flying=false;
        p.setNoGravity(false); p.stopFallFlying(); p.setDeltaMovement(0,0,0);
        p.removeEffect(dev.agartha.registry.AgarthaMagic.GLIDE); p.onUpdateAbilities();
        p.setHealth(Math.max(1,Math.min(p.getMaxHealth(),d.health))); p.getFoodData().setFoodLevel(d.food);
        p.getFoodData().setSaturation(d.saturation); p.setAirSupply(d.air); p.clearFire(); p.resetFallDistance();
        for(var effect:d.suspendedEffects)
            if(!effect.getEffect().equals(dev.agartha.registry.AgarthaMagic.GLIDE))
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(effect));
        d.suspendedEffects.clear();
        DreamLessons.end(p);
        d.session=""; d.slot=-1;
        clearDreamMovement(p); returnDroppedItems(p);
        if(!d.pendingDrops.isEmpty()) p.sendSystemMessage(Component.literal(
                "Your dropped dream items are safe. Make inventory space to receive the remaining stacks."));
    }
    private static BlockPos landing(ServerLevel level,BlockPos start) {
        return landing(at -> { level.getChunkAt(at); return safe(level,at); },start,level.getMinY(),level.getMaxY());
    }
    /**
     * Where to put a returning player: a standing spot next to the saved position (a bed), else
     * the first ground below it in the surrounding columns, else the first ground above it.
     * Null when the area has no ground at all.
     */
    static BlockPos landing(java.util.function.Predicate<BlockPos> safe,BlockPos start,int minY,int maxY) {
        for(int r=0;r<=4;r++) for(int dx=-r;dx<=r;dx++) for(int dz=-r;dz<=r;dz++) {
            if(Math.max(Math.abs(dx),Math.abs(dz))!=r) continue;
            for(int dy=2;dy>=-2;dy--) { BlockPos at=start.offset(dx,dy,dz); if(at.getY()>minY && at.getY()<maxY-1 && safe.test(at)) return at; }
        }
        int top=Math.min(start.getY(),maxY-2);
        for(int r=0;r<=2;r++) for(int dx=-r;dx<=r;dx++) for(int dz=-r;dz<=r;dz++) {
            if(Math.max(Math.abs(dx),Math.abs(dz))!=r) continue;
            for(int y=top;y>minY;y--) { BlockPos at=new BlockPos(start.getX()+dx,y,start.getZ()+dz); if(safe.test(at)) return at; }
        }
        for(int r=0;r<=2;r++) for(int dx=-r;dx<=r;dx++) for(int dz=-r;dz<=r;dz++) {
            if(Math.max(Math.abs(dx),Math.abs(dz))!=r) continue;
            for(int y=Math.max(top+1,minY+1);y<maxY-1;y++) { BlockPos at=new BlockPos(start.getX()+dx,y,start.getZ()+dz); if(safe.test(at)) return at; }
        }
        return null;
    }
    private static boolean safe(ServerLevel l,BlockPos at) {
        return l.getBlockState(at.below()).isFaceSturdy(l,at.below(),net.minecraft.core.Direction.UP)
                && l.getBlockState(at).getCollisionShape(l,at).isEmpty()
                && l.getBlockState(at.above()).getCollisionShape(l,at.above()).isEmpty()
                && l.getFluidState(at).isEmpty() && l.getFluidState(at.above()).isEmpty()
                && !l.getBlockState(at.below()).is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK);
    }
    private static void recover(ServerPlayer p) {
        DreamProgress d=progress(p);
        if(d.slot>=0 && !d.arenaStage.isEmpty() && SESSIONS.values().stream().noneMatch(s->s.slot==d.slot)) {
            ServerLevel astral=p.level().getServer().getLevel(ASTRAL);
            if(astral!=null) {
                BlockPos o=DreamArena.origin(d.slot);
                astral.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
                        AABB.encapsulatingFullBlocks(o.offset(-100,-40,-100),o.offset(100,59,100)),
                        mob->mob.entityTags().contains("agartha_dream_owner_"+p.getUUID())).forEach(Entity::discard);
                DreamArena.clear(astral,d.slot,d.arenaStage);
                releaseChunks(astral,d);
            }
        }
        if(!d.active()) {
            d.session=UUID.randomUUID().toString(); d.originDimension=Level.OVERWORLD.identifier().toString();
            BlockPos pos=p.level().getServer().overworld().getRespawnData().pos(); d.x=pos.getX();d.y=pos.getY();d.z=pos.getZ();
            d.health=p.getHealth();d.food=p.getFoodData().getFoodLevel();d.saturation=p.getFoodData().getSaturationLevel();d.air=300;
        }
        returnHome(p); claimCore(p);
        snapshot(p,NONE,"closed","","",0,false);
        p.sendSystemMessage(Component.literal("The interrupted dream released you safely. Completed trials were kept; no new penalty was charged."));
    }
    /**
     * The arena's light, sent again to the dreamer. The client got the arena's chunks before the
     * server finished lighting them, and vanilla sends light corrections only to players at the
     * edge of their view, so the dark labyrinths kept full sky light on the client. Vanilla
     * rendering never showed it (the lessons turn sky light off), but shader packs read it.
     */
    private static void resendArenaLight(ServerPlayer p,Session s) {
        if(!(p.level() instanceof ServerLevel level) || s.slot<0) return;
        int[] c=arenaChunks(DreamArena.origin(s.slot),s.stage);
        var light=level.getChunkSource().getLightEngine();
        for(int x=c[0];x<=c[2];x++) for(int z=c[1];z<=c[3];z++) {
            if(level.getChunkSource().getChunkNow(x,z)==null) continue;
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundLightUpdatePacket(
                    new net.minecraft.world.level.ChunkPos(x,z),light,null,null));
        }
    }
    /** Inclusive chunk envelope; scenery, animation and cleanup share the same residency. */
    static int[] arenaChunks(BlockPos origin,String stage) {
        int[] bounds=DreamArena.bounds(stage);
        return new int[]{(origin.getX()+bounds[0])>>4,(origin.getZ()+bounds[2])>>4,
                (origin.getX()+bounds[3])>>4,(origin.getZ()+bounds[5])>>4};
    }
    /** Chunks still recorded from a dream or offer cut short by a crash, outside any dream. */
    private static void releaseStaleChunks(ServerPlayer p) {
        DreamProgress d=progress(p);
        if(d.active() || d.forcedChunks.isEmpty()) return;
        ServerLevel astral=p.level().getServer().getLevel(ASTRAL);
        if(astral!=null) releaseChunks(astral,d); else d.forcedChunks.clear();
    }
    private static void releaseChunks(ServerLevel level,DreamProgress progress) {
        for(long key:progress.forcedChunks)
            level.setChunkForced(net.minecraft.world.level.ChunkPos.getX(key),net.minecraft.world.level.ChunkPos.getZ(key),false);
        progress.forcedChunks.clear();
    }
    private static void decline(ServerPlayer p,Session s) {
        // An offer that was turned down or expired gives back the arena it was readying.
        if(s.slot>=0 && s.state.equals("offer")) {
            cleanup(p,s); s.slot=-1; s.built=false;
        }
        close(p,s);
    }
    private static void close(ServerPlayer p,Session s) {
        SESSIONS.remove(p.getUUID()); snapshot(p,s.id,"closed",s.stage,"",0,s.debug);
    }
    private static void send(ServerPlayer p,Session s,String text) {
        float exposure=s.trials==null?0:s.trials.exposure();
        var d=progress(p);
        int phase=s.trials!=null && s.stage.equals("mirror") ? s.trials.mirrorPhase()
                : s.fight!=null ? s.fight.visualPhase() : 0;
        PacketDistributor.sendToPlayer(p,new DreamStatePayload(s.id,s.state,s.stage,text,s.ticks,phase,exposure,
            s.debug,s.visualEffects,d.completed,d.victory,d.faction));
    }
    private static void snapshot(ServerPlayer p,UUID id,String state,String stage,String text,int ticks,boolean debug) {
        var d=progress(p);PacketDistributor.sendToPlayer(p,new DreamStatePayload(id,state,stage,text,ticks,0,0,debug,
            options(p).visualEffects,d.completed,d.victory,d.faction));
    }
    public static String status(ServerPlayer p) {
        var d=progress(p); var o=options(p); Session s=SESSIONS.get(p.getUUID());
        return "Guardian of the Threshold\nTrials: "+Integer.bitCount(d.completed)+"/4; next: "+d.next()
                +"\nSaved dropped stacks: "+d.pendingDrops.size()
                +"\nRoute: "+d.route+"; needs 140 current Vril / 30 available attunement"
                +"\nVictory: "+d.victory+"; Core claimed: "+d.coreClaimed+"; faction: "+(d.faction.isEmpty()?"pending":d.faction)
                +"\nRandom chance "+(o.chance?"ON ("+Math.round(dreamChance(p)*100)+"% tonight, meditation included)":"OFF (guaranteed offer)")+"; conditions "+(o.conditions?"ON":"OFF")
                +"\nLesson chance "+(o.lessonChance?("ON ("+Math.round(lessonDreamChance(p)*100)+"% tonight, meditation included)"):"OFF (guaranteed offer)")+"; lesson conditions "+(o.lessonConditions?"ON":"OFF")
                +"; dream effects "+(o.visualEffects?"ON":"OFF")
                +"\nSession: "+(s==null?"none":s.id+" / "+s.stage+" / "+s.state+" / debug="+s.debug+(s.fight==null?"":" / "+s.fight.phase()));
    }
    public static void requestStatus(ServerPlayer p) {
        returnDroppedItems(p);
        long now=p.level().getGameTime(), last=STATUS_AT.getOrDefault(p.getUUID(),Long.MIN_VALUE/2);
        if(now-last<10) return; STATUS_AT.put(p.getUUID(),now);
        Session active=SESSIONS.get(p.getUUID());
        if(active!=null && !active.state.equals("result")) { send(p,active,status(p)); return; }
        claimCore(p); DreamProgress d=progress(p);
        UUID offer=UUID.randomUUID();FACTION_OFFERS.put(p.getUUID(),offer);
        snapshot(p,offer,d.victory&&d.faction.isEmpty()?"faction":"status",d.next(),status(p),0,false);
    }
    public static void debugStart(ServerPlayer p,String stage) {
        if(!Set.of("air","mirror","fire","water","guardian").contains(stage) && DreamLessons.of(stage).isEmpty()) return;
        Session old=SESSIONS.get(p.getUUID());
        if(old!=null) { p.sendSystemMessage(Component.literal("Finish or stop the active dream first.")); return; }
        if(inDream(p)) { recover(p); return; }
        Session s=new Session(stage,true);s.visualEffects=options(p).visualEffects;SESSIONS.put(p.getUUID(),s);offer(p,s);
    }
    public static void debugPhase(ServerPlayer p,String phase) {
        if(!Set.of("astral_trials","guardian_forms","collapsing_threshold").contains(phase)) return;
        Session s=SESSIONS.get(p.getUUID());
        if(s!=null) {
            if(!s.debug || !s.stage.equals("guardian") || s.fight==null) {
                p.sendSystemMessage(Component.literal("Cannot replace an active normal encounter or unfinished intro."));return;
            }
            s.fight.phase(p,phase);s.ticks=0;return;
        }
        debugStart(p,"guardian");s=SESSIONS.get(p.getUUID());if(s!=null)s.phase=phase;
    }
    public static void setLessonChance(ServerPlayer p,boolean value) { options(p).lessonChance=value; logOptions(p); }
    public static void setLessonConditions(ServerPlayer p,boolean value) { options(p).lessonConditions=value; logOptions(p); }
    public static void setChance(ServerPlayer p,boolean value) { options(p).chance=value; logOptions(p); }
    public static void setConditions(ServerPlayer p,boolean value) { options(p).conditions=value;logOptions(p); }
    public static void setVisualEffects(ServerPlayer p,boolean enabled) {
        Options settings=options(p);settings.visualEffects=enabled;
        Session s=SESSIONS.get(p.getUUID());
        if(s!=null) {
            s.visualEffects=enabled;
            if(s.trials!=null) s.trials.setVisualEffects(enabled);
            send(p,s,"Dream visual effects "+(enabled?"enabled.":"disabled."));
        } else p.sendSystemMessage(Component.literal("Dream visual effects "+(enabled?"enabled.":"disabled.")
                +" for your next dream."));
        logOptions(p);
    }
    public static boolean visualEffectsEnabled(ServerPlayer p) { return options(p).visualEffects; }
    private static void logOptions(ServerPlayer p) {
        Agartha.LOGGER.info("Dream debug options for {}: chance={}, conditions={}, lessonChance={}, lessonConditions={}, visualEffects={}",
                p.getUUID(),options(p).chance,options(p).conditions,options(p).lessonChance,options(p).lessonConditions,options(p).visualEffects);
    }
    public static void stopDebug(ServerPlayer p) {
        Session s=SESSIONS.get(p.getUUID());
        if(s!=null && s.debug) { finish(p,false,"Debug attempt stopped.",true);close(p,s); }
    }
    /** The four trials in dream order; bit {@code i} of {@link DreamProgress#completed} is trial {@code i}. */
    public static final List<String> TRIALS=List.of("air","mirror","fire","water");
    /** Debug: marks the trials in {@code mask} passed, with the advancements a real pass awards. */
    public static void debugPassTrials(ServerPlayer p,int mask) {
        DreamProgress d=progress(p);
        for(int i=0;i<TRIALS.size();i++) if((mask&1<<i)!=0) {
            d.completed|=1<<i; QuestEvents.fire(p,"guardian_trial",i+1);
        }
    }
    /** Debug: marks every trial unpassed again and takes back the trial advancements. */
    public static void debugResetTrials(ServerPlayer p) {
        progress(p).completed=0;
        for(String path:List.of("keepers/guardian_air","keepers/guardian_mirror","keepers/guardian_fire",
                "keepers/guardian_water","keepers/empedocles")) {
            var a=p.level().getServer().getAdvancements().get(Identifier.fromNamespaceAndPath(Agartha.MOD_ID,path));
            if(a==null) continue;
            var progress=p.getAdvancements().getOrStartProgress(a);
            for(String criterion:progress.getCompletedCriteria()) p.getAdvancements().revoke(a,criterion);
        }
    }
    public static void clearDebug(ServerPlayer p) { stopDebug(p);OPTIONS.remove(p.getUUID());logOptions(p); }
}
