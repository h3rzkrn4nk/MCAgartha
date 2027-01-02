package dev.agartha.validation;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dev.agartha.boss.DreamBalance;
import dev.agartha.boss.DreamArena;
import dev.agartha.boss.DreamEncounterManager;
import dev.agartha.boss.DreamProgress;
import dev.agartha.boss.LessonArenas;
import dev.agartha.config.AgarthaConfig;
import dev.agartha.vril.Spells;
import dev.agartha.vril.VrilData;
import dev.agartha.vril.VrilPath;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Opt-in simulation for a disposable validation world; does not replace a real-client playtest. */
public final class DreamSessionValidation {
    private static final UUID NONE = new UUID(0, 0);
    private DreamSessionValidation() {}

    private static final class Sleeper extends FakePlayer {
        boolean sleeping;
        int sleepTimer;
        Sleeper(ServerLevel level) {
            super(level, new GameProfile(UUID.randomUUID(), "DreamFixture"));
        }
        @Override public boolean isSleeping() { return sleeping; }
        @Override public int getSleepTimer() { return sleepTimer; }
        @Override public boolean teleportTo(ServerLevel level, double x, double y, double z,
                Set<RelativeMovement> relative, float yaw, float pitch) {
            setServerLevel(level);
            setPos(x, y, z);
            setYRot(yaw);
            setXRot(pitch);
            return true;
        }
        @Override public void teleportTo(double x, double y, double z) { setPos(x, y, z); }
    }

    public static JsonObject run(MinecraftServer server) {
        if (server.getLevel(DreamEncounterManager.ASTRAL) == null)
            throw new IllegalStateException("Astral dimension unavailable");
        double previousChance = AgarthaConfig.DREAM_CHANCE.get();
        ServerLevel astral=server.getLevel(DreamEncounterManager.ASTRAL);
        boolean previouslyForced=astral.getForcedChunks().contains(net.minecraft.world.level.ChunkPos.asLong(0,0));
        List<Sleeper> fixtures = new ArrayList<>();
        JsonObject report = new JsonObject();
        try {
            AgarthaConfig.DREAM_CHANCE.set(1.0);
            Sleeper normal = fixture(server, fixtures);
            VrilData vril = Spells.data(normal);
            DreamProgress progress = DreamEncounterManager.progress(normal);
            float before = vril.vril(), max = vril.maxVril(), corruption = vril.corruption();
            int earned = vril.attunement(), available = vril.availableAttunement();
            acceptedSleep(normal);
            enter(normal);
            fall(normal);
            check(!DreamEncounterManager.inDream(normal) && !progress.active(), "normal failure returned home");
            check(normal.level() == server.overworld(), "normal failure returned to origin dimension");
            near(vril.vril(), before * (1F - AgarthaConfig.DREAM_VRIL_COST.get().floatValue()), "Vril penalty");
            check(vril.attunement() == earned && vril.maxVril() == max, "earned attunement and maximum Vril preserved");
            check(vril.availableAttunement() == available - Math.min(available, AgarthaConfig.DREAM_ATTUNEMENT_COST.get()), "attunement penalty");
            near(vril.corruption(), Math.min(dev.agartha.vril.VrilBalance.CORRUPTION_CAP,
                    corruption + AgarthaConfig.DREAM_CORRUPTION_COST.get().floatValue()), "corruption penalty");
            check(progress.completed == 0 && !progress.victory, "failure did not grant progression");
            float settled = vril.vril(); int spent = vril.availableAttunement(); float afterCorruption = vril.corruption();
            ticks(normal, 65);
            near(vril.vril(), settled, "failure settled once");
            check(vril.availableAttunement() == spent && vril.corruption() == afterCorruption, "failure debits applied once");
            check(DreamEncounterManager.sessionId(normal).equals(NONE), "normal result closed");
            report.addProperty("normal_air_failure_and_settlement", true);

            Sleeper debug = fixture(server, fixtures);
            VrilData debugVril = Spells.data(debug); DreamProgress debugProgress = DreamEncounterManager.progress(debug);
            float debugBefore = debugVril.vril(), debugCorruption = debugVril.corruption();
            int debugAvailable = debugVril.availableAttunement();
            // Stale spell/flight flags must not be re-enabled by the return record.
            debug.getAbilities().mayfly=true; debug.getAbilities().flying=true; debug.setNoGravity(true);
            astral.setChunkForced(0,0,true); // Simulate an existing operator-owned ticket in the cell.
            DreamEncounterManager.debugStart(debug, "air");
            enter(debug);
            fall(debug);
            check(!DreamEncounterManager.inDream(debug) && !debugProgress.active(), "debug failure returned home");
            check(debug.level() == server.overworld(), "debug failure returned to origin dimension");
            check(astral.getForcedChunks().contains(net.minecraft.world.level.ChunkPos.asLong(0,0)),
                    "cleanup preserves pre-existing forced chunks");
            check(!debug.getAbilities().mayfly && !debug.getAbilities().flying && !debug.isNoGravity()
                    && !debug.isFallFlying(), "survival return clears flight and gravity overrides");
            check(debugVril.vril() == debugBefore && debugVril.availableAttunement() == debugAvailable
                    && debugVril.corruption() == debugCorruption, "debug failure has no costs");
            check(debugProgress.completed == 0 && !debugProgress.victory && !debugProgress.coreClaimed
                    && debugProgress.faction.isEmpty(), "debug failure has no progression");
            ticks(debug, 65);
            check(DreamEncounterManager.sessionId(debug).equals(NONE), "debug result closed");
            report.addProperty("debug_air_failure_isolated", true);
            report.addProperty("return_clears_stale_flight", true);
            report.addProperty("cleanup_preserves_existing_tickets", true);

            for(String stage:new String[]{"air","mirror","fire","water"}) {
                Sleeper dropper=fixture(server,fixtures);
                DreamEncounterManager.debugStart(dropper,stage); enter(dropper);
                                if(stage.equals("fire")) {
                                        DreamEncounterManager.setVisualEffects(dropper,false);
                                        check(!DreamEncounterManager.visualEffectsEnabled(dropper),"Fire debug command disables dream visuals");
                                        DreamEncounterManager.setVisualEffects(dropper,true);
                                        check(DreamEncounterManager.visualEffectsEnabled(dropper),"Fire debug command restores dream visuals");
                                }
                                if(stage.equals("mirror")) dropper.setShiftKeyDown(true);
                dropper.setSprinting(true); tick(dropper);
                if(stage.equals("water")) check(!dropper.isSprinting(),"Water disables sprinting on the server");
                if(stage.equals("air")) {
                    var origin=DreamArena.origin(DreamEncounterManager.progress(dropper).slot);
                    int[] first=DreamArena.AIR[1];
                    BlockPos platform=origin.offset(first[0],first[1],first[2]);
                    ticks(dropper,120);
                    check(!dropper.level().getBlockState(platform).getCollisionShape(dropper.level(),platform).isEmpty(),
                            "untouched Air platforms retain collision during visual phasing");
                    dropper.setPos(platform.getX()+.5,platform.getY()+1,platform.getZ()+.5);
                    dropper.setOnGround(true);
                    // Brief contact, well under the shortest platform lifetime (26 ticks).
                    ticks(dropper,15);
                    dropper.setPos(origin.getX()+.5,origin.getY()+1,origin.getZ()+.5);
                    ticks(dropper,120);
                    check(!dropper.level().getBlockState(platform).getCollisionShape(dropper.level(),platform).isEmpty(),
                            "leaving an Air platform pauses its contact timer");
                    dropper.setPos(platform.getX()+.5,platform.getY()+1,platform.getZ()+.5);
                    boolean warned=false;
                    for(int standing=0;standing<100;standing++) {
                        dropper.setOnGround(true);
                        tick(dropper);
                        warned|=dropper.level().getBlockState(platform).is(net.minecraft.world.level.block.Blocks.RED_STAINED_GLASS);
                    }
                    check(warned && dropper.level().getBlockState(platform).isAir(),
                            "prolonged contact warns then removes the actual Air platform");
                    report.addProperty("air_platforms_collapse_only_after_contact",true);
                }
                                if(stage.equals("mirror")) {
                                        var creepId=net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("agartha","dream_mirror_creep");
                                        check(!dropper.isSprinting() && !dropper.isShiftKeyDown(),"Mirror disables sprint and crouch animation");
                                        check(dropper.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)
                                                        .hasModifier(creepId),"Mirror applies sneak-equivalent speed without crouching");
                                }
                var fatigueId=net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("agartha","dream_fire_fatigue");
                if(stage.equals("fire")) check(dropper.getAttribute(
                        net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).hasModifier(fatigueId),
                        "Fire installs its own transient fatigue modifier");
                if(stage.equals("fire")) {
                    var origin=dev.agartha.boss.DreamArena.origin(DreamEncounterManager.progress(dropper).slot);
                                        for(int z=0;z<=dev.agartha.boss.DreamArena.FIRE_SUMMIT_Z;z++)
                                                for(int side=-dev.agartha.boss.DreamArena.firePathHalfWidth(z);
                                                                side<=dev.agartha.boss.DreamArena.firePathHalfWidth(z);side++) {
                        int x=dev.agartha.boss.DreamArena.fireCenterX(z)+side;
                        // The path burns on a lattice: every third row, every other column from the left edge.
                        boolean lattice=z%3==0 && (side+dev.agartha.boss.DreamArena.firePathHalfWidth(z))%2==0;
                        if(lattice && !dev.agartha.boss.DreamArena.firePitCell(x,z))
                            check(dropper.level().getBlockState(origin.offset(x,
                                    dev.agartha.boss.DreamArena.fireHeight(z)+1,z)).is(dev.agartha.registry.AgarthaBlocks.DREAM_FIRE.get()),
                                    "every dry Fire path lattice cell is burning");
                    }
                    for(var source:List.of(dropper.damageSources().inFire(),dropper.damageSources().onFire(),dropper.damageSources().lava())) {
                        var damage=new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(dropper,
                                new net.neoforged.neoforge.common.damagesource.DamageContainer(source,4));
                        NeoForge.EVENT_BUS.post(damage);
                        check(damage.isCanceled(),"Fire and lava health damage is disabled");
                    }
                    int[] pit=dev.agartha.boss.DreamArena.FIRE_PITS[0];
                    int center=dev.agartha.boss.DreamArena.fireCenterX(pit[1]);
                    int floor=dev.agartha.boss.DreamArena.fireHeight(pit[1]);
                    check(dropper.level().getBlockState(origin.offset(center+pit[0],floor-1,pit[1]))
                            .is(net.minecraft.world.level.block.Blocks.LAVA),"path pit contains actual lava");
                    check(dropper.level().getBlockState(origin.offset(center+pit[0],floor,pit[1])).isAir()
                            && dropper.level().getBlockState(origin.offset(center+pit[0],floor-2,pit[1]))
                            .is(net.minecraft.world.level.block.Blocks.AMETHYST_BLOCK)
                            && !dropper.level().getBlockState(origin.offset(center+pit[0],floor-1,pit[1]+pit[2]))
                            .is(net.minecraft.world.level.block.Blocks.LAVA),"path pit is one block deep and ends at its configured length");
                    check(dropper.level().getBlockState(origin.offset(center-pit[0],floor,pit[1]))
                            .is(net.minecraft.world.level.block.Blocks.STONE_SLAB),"pit has a dry half-step exit");
                    dropper.setPos(origin.getX()+center+pit[0]+.5,origin.getY()+floor-.25,origin.getZ()+pit[1]+.5);
                    dropper.setRemainingFireTicks(100); dropper.setSharedFlagOnFire(true); tick(dropper);
                    check(DreamEncounterManager.inDream(dropper) && !dropper.isOnFire(),"pit contact neither fails nor leaves burning animation");
                    dropper.setPos(origin.getX()+center-pit[0]+.5,origin.getY()+floor+.5,origin.getZ()+pit[1]+.5); tick(dropper);
                    check(DreamEncounterManager.inDream(dropper),"pit half-step exit remains in the trial");
                    // A cell on the burning lattice: a row divisible by three, at the path's left edge.
                    int flameZ=21, flameX=dev.agartha.boss.DreamArena.fireCenterX(flameZ)-dev.agartha.boss.DreamArena.firePathHalfWidth(flameZ);
                    var flamePos=origin.offset(flameX,dev.agartha.boss.DreamArena.fireHeight(flameZ)+1,flameZ);
                    dropper.level().setBlock(flamePos,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),2);
                    for(int retry=0;retry<11 && !dropper.level().getBlockState(flamePos)
                            .is(dev.agartha.registry.AgarthaBlocks.DREAM_FIRE.get());retry++) tick(dropper);
                    check(dropper.level().getBlockState(flamePos).is(dev.agartha.registry.AgarthaBlocks.DREAM_FIRE.get()),
                            "vanilla fire is restored across the route during the trial");
                    report.addProperty("fire_full_coverage_recoverable_lava_and_no_damage",true);
                }
                var stack=stage.equals("fire")
                        ? new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD)
                        : new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND,3);
                if(stage.equals("fire")) stack.setDamageValue(17);
                stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                        net.minecraft.network.chat.Component.literal("Dream-kept "+stage));
                var item=new net.minecraft.world.entity.item.ItemEntity(dropper.level(),
                        dropper.getX(),dropper.getY(),dropper.getZ(),stack.copy());
                var toss=new net.neoforged.neoforge.event.entity.item.ItemTossEvent(item,dropper);
                NeoForge.EVENT_BUS.post(toss);
                check(toss.isCanceled() && item.isRemoved(),stage+" toss is protected from the arena");
                check(DreamEncounterManager.progress(dropper).pendingDrops.size()==1,stage+" toss queued once");
                var output=new dev.agartha.compat.ValueOutput(new net.minecraft.nbt.CompoundTag(),server.registryAccess());
                DreamEncounterManager.progress(dropper).serialize(output);
                DreamProgress persisted=new DreamProgress();
                persisted.deserialize(new dev.agartha.compat.ValueInput(output.tag,server.registryAccess()));
                check(persisted.pendingDrops.size()==1 && net.minecraft.world.item.ItemStack.isSameItemSameComponents(
                        stack,persisted.pendingDrops.getFirst()),stage+" pending stack components survive save");
                DreamEncounterManager.stopDebug(dropper);
                check(!dropper.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)
                        .hasModifier(fatigueId),stage+" wake removes trial fatigue");
                check(DreamEncounterManager.progress(dropper).pendingDrops.isEmpty(),stage+" wake returned pending drop");
                int returned=0;
                for(int slot=0;slot<dropper.getInventory().getContainerSize();slot++) {
                    var held=dropper.getInventory().getItem(slot);
                    if(net.minecraft.world.item.ItemStack.isSameItemSameComponents(stack,held)) returned+=held.getCount();
                }
                check(returned==stack.getCount(),stage+" drop returned exactly once");
            }
            report.addProperty("all_trial_dropped_items_returned",true);

            Sleeper full=fixture(server,fixtures);
            DreamEncounterManager.debugStart(full,"air"); enter(full);
            var deferred=new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.EMERALD,5);
            NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.item.ItemTossEvent(
                    new net.minecraft.world.entity.item.ItemEntity(full.level(),full.getX(),full.getY(),full.getZ(),deferred.copy()),full));
            for(int slot=0;slot<full.getInventory().getContainerSize();slot++)
                full.getInventory().setItem(slot,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BEDROCK,64));
            DreamEncounterManager.stopDebug(full);
            check(DreamEncounterManager.progress(full).pendingDrops.size()==1,"full inventory retains pending drop");
            full.getInventory().setItem(0,net.minecraft.world.item.ItemStack.EMPTY);
            ticks(full,20);
            check(DreamEncounterManager.progress(full).pendingDrops.isEmpty(),"saved drop retried after inventory space opens");
            check(net.minecraft.world.item.ItemStack.matches(deferred,full.getInventory().getItem(0)),"deferred return exact count");
            ticks(full,20);
            check(full.getInventory().getItem(0).getCount()==5,"deferred return is not duplicated");
            report.addProperty("full_inventory_drop_return_deferred",true);

            Sleeper mirror = fixture(server, fixtures);
            DreamProgress mirrorProgress = DreamEncounterManager.progress(mirror);
            mirrorProgress.completed = 1;
            VrilData mirrorVril = Spells.data(mirror);
            float mirrorBalance = mirrorVril.vril(), mirrorCorruption = mirrorVril.corruption();
            int mirrorAttunement = mirrorVril.availableAttunement();
            acceptedSleep(mirror);
            enter(mirror);
            check(DreamEncounterManager.status(mirror).contains("mirror / running"), "Mirror is the next trial");
            // First crossing is NOT completion. Walk both choices and final shadow timing in one dream.
            advance(mirror,23.2);
            check(mirrorProgress.completed==1 && mirrorProgress.active(),"first Mirror does not wake or complete");
            var firstCrossing=DreamEncounterManager.inspectMirror(mirror).orElseThrow();
            check(firstCrossing.phase()==1,"first Mirror advances to dual choice");
            advance(mirror,60);
            double centerX=dev.agartha.boss.DreamArena.origin(mirrorProgress.slot).getX()+.5;
            mirror.setPos(centerX+firstCrossing.normalSide()*2.3,mirror.getY(),mirror.getZ()); tick(mirror);
            advance(mirror,63.2);
            check(DreamEncounterManager.inspectMirror(mirror).orElseThrow().phase()==2,
                    "normal reflection advances to final shadow mirror");
            mirror.setPos(centerX,mirror.getY(),mirror.getZ()); tick(mirror);
            advance(mirror,110);
            int wait=0;
            while(DreamEncounterManager.inspectMirror(mirror).orElseThrow().shadowAbsent() && wait++<420) tick(mirror);
            while(!DreamEncounterManager.inspectMirror(mirror).orElseThrow().shadowAbsent() && wait++<420) tick(mirror);
            check(wait<420,"final shadow provides an observable crossing window");
            advance(mirror,111.2);
            check(mirrorProgress.completed == 3, "Mirror success retains Air and records Mirror");
            check(!mirrorProgress.active() && mirror.level() == server.overworld(), "Mirror success returned home");
            check(mirrorVril.vril() == mirrorBalance && mirrorVril.availableAttunement() == mirrorAttunement
                    && mirrorVril.corruption() == mirrorCorruption, "Mirror success has no penalty");
            ticks(mirror, 65);
            check(mirrorProgress.completed == 3 && DreamEncounterManager.sessionId(mirror).equals(NONE),
                    "Mirror completion persists after result closes");
            report.addProperty("normal_mirror_success", true);

            Sleeper wrong=fixture(server,fixtures);
            DreamEncounterManager.debugStart(wrong,"mirror"); enter(wrong); advance(wrong,23.2); advance(wrong,60);
            int wrongSlot=DreamEncounterManager.progress(wrong).slot;
            int normalSide=DreamEncounterManager.inspectMirror(wrong).orElseThrow().normalSide();
            BlockPos wrongOrigin=dev.agartha.boss.DreamArena.origin(wrongSlot);
            wrong.setPos(wrongOrigin.getX()+.5-normalSide*2.3,wrong.getY(),wrongOrigin.getZ()+63.7); tick(wrong);
            check(!DreamEncounterManager.inDream(wrong) && DreamEncounterManager.progress(wrong).completed==0,
                    "corrupted dual reflection fails without progression");
            report.addProperty("mirror_corrupted_choice_fails",true);

            Sleeper shadow=fixture(server,fixtures);
            DreamEncounterManager.debugStart(shadow,"mirror"); enter(shadow); advance(shadow,23.2); advance(shadow,60);
            var shadowState=DreamEncounterManager.inspectMirror(shadow).orElseThrow();
            BlockPos shadowOrigin=dev.agartha.boss.DreamArena.origin(DreamEncounterManager.progress(shadow).slot);
            shadow.setPos(shadowOrigin.getX()+.5+shadowState.normalSide()*2.3,shadow.getY(),shadow.getZ()); tick(shadow);
            advance(shadow,63.2);
            shadow.setPos(shadowOrigin.getX()+.5,shadow.getY(),shadow.getZ()); tick(shadow);
            advance(shadow,110);
            int presentWait=0;
            while(!DreamEncounterManager.inspectMirror(shadow).orElseThrow().shadowAbsent() && presentWait++<420) tick(shadow);
            while(DreamEncounterManager.inspectMirror(shadow).orElseThrow().shadowAbsent() && presentWait++<420) tick(shadow);
            check(presentWait<420,"final shadow returns after its absence");
            shadow.setPos(shadowOrigin.getX()+.5,shadow.getY(),shadowOrigin.getZ()+111.7); tick(shadow);
            check(!DreamEncounterManager.inDream(shadow),"crossing while final shadow exists fails");
            report.addProperty("mirror_present_shadow_crossing_fails",true);

            Sleeper first = fixture(server, fixtures), second = fixture(server, fixtures);
            DreamEncounterManager.debugStart(first, "air");
            DreamEncounterManager.debugStart(second, "air");
            UUID firstId = DreamEncounterManager.sessionId(first), secondId = DreamEncounterManager.sessionId(second);
            check(!firstId.equals(NONE) && !secondId.equals(NONE) && !firstId.equals(secondId), "distinct simultaneous offers");
            enter(first);
            enter(second);
            DreamProgress firstProgress = DreamEncounterManager.progress(first), secondProgress = DreamEncounterManager.progress(second);
            check(firstProgress.slot >= 0 && secondProgress.slot >= 0 && firstProgress.slot != secondProgress.slot,
                    "simultaneous dreams use separate arena slots");
            check(Math.abs(first.getX() - second.getX()) > 100, "simultaneous dream positions are separated");
            DreamEncounterManager.stopDebug(first);
            check(first.level() == server.overworld() && !firstProgress.active()
                    && DreamEncounterManager.sessionId(first).equals(NONE), "first abort returns and clears session");
            check(DreamEncounterManager.inDream(second) && secondProgress.active()
                    && DreamEncounterManager.sessionId(second).equals(secondId), "first abort leaves second session active");
            DreamEncounterManager.stopDebug(second);
            check(second.level() == server.overworld() && !secondProgress.active()
                    && DreamEncounterManager.sessionId(second).equals(NONE), "second abort returns and clears session");
            check(firstProgress.completed == 0 && secondProgress.completed == 0
                    && !firstProgress.victory && !secondProgress.victory, "debug aborts grant no progression");
            report.addProperty("simultaneous_debug_sessions", true);

            Sleeper stale=fixture(server,fixtures);
            DreamEncounterManager.choose(stale,UUID.randomUUID(),1);
            check(DreamEncounterManager.sessionId(stale).equals(NONE),"missing-session accept remains closed");
            DreamEncounterManager.debugStart(stale,"air");
            UUID canonical=DreamEncounterManager.sessionId(stale);
            DreamEncounterManager.choose(stale,UUID.randomUUID(),1);
            check(DreamEncounterManager.sessionId(stale).equals(canonical)
                    && DreamEncounterManager.status(stale).contains(" / offer /"),"stale token preserves canonical offer");
            DreamEncounterManager.choose(stale,canonical,1);
            DreamEncounterManager.choose(stale,canonical,1);
            check(DreamEncounterManager.sessionId(stale).equals(canonical)
                    && DreamEncounterManager.status(stale).contains(" / preparing /"),"duplicate accept does not abort preparation");
            enter(stale);
            DreamEncounterManager.choose(stale,UUID.randomUUID(),1);
            check(DreamEncounterManager.sessionId(stale).equals(canonical)
                    && DreamEncounterManager.status(stale).contains(" / running /"),"stale accept does not abort running trial");
            DreamEncounterManager.stopDebug(stale);

            Sleeper ineligible=fixture(server,fixtures);
            acceptedSleep(ineligible);
            UUID eligibilityOffer=DreamEncounterManager.sessionId(ineligible);
            Spells.data(ineligible).setVril(0);
            DreamEncounterManager.choose(ineligible,eligibilityOffer,1);
            check(DreamEncounterManager.sessionId(ineligible).equals(NONE)
                    && !DreamEncounterManager.progress(ineligible).active(),"eligibility change declines and closes offer");
            report.addProperty("stale_and_duplicate_accepts_are_acknowledged_without_aborting_valid_sessions",true);
            report.addProperty("changed_eligibility_closes_offer",true);

            // Chance=0 makes the effect of the chance toggle deterministic; an ineligible fixture
            // separately proves that the conditions toggle does not depend on the chance toggle.
            AgarthaConfig.DREAM_CHANCE.set(0.0);
            for (boolean chance : new boolean[]{true, false}) for (boolean conditions : new boolean[]{true, false}) {
                Sleeper p = fixture(server, fixtures);
                DreamEncounterManager.progress(p).route = false;
                DreamEncounterManager.setChance(p, chance);
                DreamEncounterManager.setConditions(p, conditions);
                p.sleeping = true; p.sleepTimer = 1; tick(p);
                boolean offered = !DreamEncounterManager.sessionId(p).equals(NONE);
                check(offered == (!chance && !conditions), "toggle matrix: chance=" + chance + ", conditions=" + conditions);
                if (offered) {
                    p.sleeping = false; p.sleepTimer = 101; tick(p);
                    DreamEncounterManager.choose(p, DreamEncounterManager.sessionId(p), 0);
                    check(DreamEncounterManager.sessionId(p).equals(NONE), "decline closes toggle offer");
                }
            }
            report.addProperty("toggle_matrix_ineligible_chance_zero", true);
            nights(server, fixtures, report);
            lessons(server, fixtures, report);
            gauntletCurios(server, fixtures, report);
            hindsight(server, fixtures, report);
            report.addProperty("passed", true);
            return report;
        } finally {
            AgarthaConfig.DREAM_CHANCE.set(previousChance);
            for (Sleeper p : fixtures) {
                DreamEncounterManager.clearDebug(p);
                NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(p));
            }
            if(!previouslyForced) astral.setChunkForced(0,0,false);
        }
    }

    private static ResourceLocation glyph(String path) { return ResourceLocation.fromNamespaceAndPath("agartha", path); }

    /** Lesson dreams: what they lend, what passing teaches, and that failing gives everything back for free. */
    private static void lessons(MinecraftServer server, List<Sleeper> fixtures, JsonObject report) {
        ServerLevel astral = server.getLevel(DreamEncounterManager.ASTRAL);
        ResourceLocation self = glyph("self"), light = glyph("light"), projectile = glyph("projectile"), touch = glyph("touch");
        List<ResourceLocation> marker = List.of(self, glyph("heal"));

        Sleeper meditator = fixture(server, fixtures);
        long dayTime = server.overworld().getDayTime();
        long day = VrilData.meditationDay(dayTime);
        double guardianBefore = DreamEncounterManager.dreamChance(meditator);
        double lessonBefore = DreamEncounterManager.lessonDreamChance(meditator);
        Spells.data(meditator).recordMeditationDay(day);
        near((float) DreamEncounterManager.dreamChance(meditator),
                (float) Math.min(1.0, guardianBefore + dev.agartha.vril.VrilBalance.DREAM_MEDITATION_BONUS),
                "meditation raises Guardian dream chance");
        near((float) DreamEncounterManager.lessonDreamChance(meditator),
                (float) Math.min(1.0, lessonBefore + dev.agartha.vril.VrilBalance.DREAM_MEDITATION_BONUS),
                "meditation raises lesson dream chance");
        report.addProperty("meditation_increases_both_dream_chances", true);

        // The operator's independent lesson switches allow a pathless player to enter and cast.
        Sleeper debugLesson = fixture(server, fixtures);
        DreamEncounterManager.setLessonChance(debugLesson, false);
        DreamEncounterManager.setLessonConditions(debugLesson, false);
        debugLesson.sleeping = true; debugLesson.sleepTimer = 1; tick(debugLesson);
        String status = DreamEncounterManager.status(debugLesson);
        check(status.contains("lesson_") && status.contains("debug=true"),
                "lesson overrides offer a debug lesson without an active path");
        debugLesson.sleeping = false; debugLesson.sleepTimer = 101; tick(debugLesson);
        enter(debugLesson);
        String lessonStage = DreamEncounterManager.runningStage(debugLesson);
        var chosen = dev.agartha.boss.DreamLessons.of(lessonStage).orElseThrow();
        var lessonSpell = List.of(glyph(chosen.forms().getFirst()), glyph(chosen.effects().getFirst()));
        Spells.prepare(debugLesson, lessonSpell);
        check(Spells.data(debugLesson).prepared().equals(lessonSpell), "pathless lesson spell can be prepared");
        check(Spells.cast(debugLesson), "pathless lesson spell can be cast");
        DreamEncounterManager.stopDebug(debugLesson);
        DreamEncounterManager.clearDebug(debugLesson);
        check(DreamEncounterManager.status(debugLesson).contains("; lesson conditions ON") && DreamEncounterManager.status(debugLesson).contains("Lesson chance ON ("),
                "debug clear restores lesson switches");
        report.addProperty("lesson_debug_overrides", true);

        // A Keeper at tier 1 is offered the Keeper's lesson on a guaranteed sleep.
        Sleeper keeper = fixture(server, fixtures);
        VrilData kv = Spells.data(keeper);
        kv.awaken(VrilPath.KEEPER); kv.setTier(VrilPath.KEEPER, 1);
        DreamEncounterManager.progress(keeper).route = false;
        DreamEncounterManager.setLessonChance(keeper, false);
        keeper.sleeping = true; keeper.sleepTimer = 1; tick(keeper);
        check(DreamEncounterManager.sessionId(keeper).equals(NONE), "lesson requires a hotbar focus");
        keeper.sleeping = false; keeper.sleepTimer = 0; tick(keeper);
        keeper.getInventory().setItem(3, new net.minecraft.world.item.ItemStack(
                dev.agartha.registry.AgarthaMagic.SPIRITWOOD_STAFF.get()));
        kv.setSlot(dev.agartha.item.VrilFocusItem.Kind.STAFF, 0, marker); kv.prepare(marker);
        DreamEncounterManager.setChance(keeper, false);
        keeper.sleeping = true; keeper.sleepTimer = 1; tick(keeper);
        check(DreamEncounterManager.status(keeper).contains("lesson_keeper"), "an open lesson is dreamt before a trial");
        keeper.sleeping = false; keeper.sleepTimer = 101; tick(keeper);
        var firstOffer = DreamEncounterManager.sessionId(keeper);
        keeper.getInventory().setItem(3, net.minecraft.world.item.ItemStack.EMPTY);
        DreamEncounterManager.choose(keeper, firstOffer, 1);
        check(!DreamEncounterManager.inDream(keeper), "removing the focus blocks entering a lesson");
        DreamEncounterManager.stopDebug(keeper);
        keeper.getInventory().setItem(3, new net.minecraft.world.item.ItemStack(
                dev.agartha.registry.AgarthaMagic.SPIRITWOOD_STAFF.get()));
        DreamEncounterManager.progress(keeper).lastSleep = Long.MIN_VALUE;
        keeper.sleeping = false; keeper.sleepTimer = 0; tick(keeper);
        keeper.sleeping = true; keeper.sleepTimer = 1; tick(keeper);
        keeper.sleeping = false; keeper.sleepTimer = 101; tick(keeper);
        float vril = kv.vril(), corruption = kv.corruption(); int attunement = kv.availableAttunement();
        enter(keeper);
        BlockPos o = DreamArena.origin(DreamEncounterManager.progress(keeper).slot);
        check(kv.glyphs().containsAll(List.of(light, self, projectile)), "the Keeper's lesson lends Light, Self and Projectile");
        check(DreamEncounterManager.canCastSpell(keeper, List.of(self, light))
                && DreamEncounterManager.canCastSpell(keeper, List.of(projectile, light))
                && !DreamEncounterManager.canCastSpell(keeper, List.of(touch, light))
                && !DreamEncounterManager.canCastSpell(keeper, List.of(self, light, glyph("power"))), "only the lesson's spells cast");
        check(DreamEncounterManager.spellCostFactor(keeper) == 0F, "lesson spells are free");
        check(LessonArenas.reachable(astral, o, "lesson_keeper"), "the Keeper's labyrinth has a way out");
        keeper.setPos(o.getX() + .5, o.getY() + 1, o.getZ() + LessonArenas.exitZ("lesson_keeper") + .5); tick(keeper);
        check(!DreamEncounterManager.inDream(keeper) && !DreamEncounterManager.progress(keeper).active(), "a passed lesson wakes");
        check(kv.glyphs().contains(light) && !kv.glyphs().contains(self) && !kv.glyphs().contains(projectile),
                "passing teaches the Effect and takes back the lent Forms");
        check(kv.slot(dev.agartha.item.VrilFocusItem.Kind.STAFF, 0).equals(marker), "the quick cast slots are given back");
        check(kv.vril() == vril && kv.corruption() == corruption && kv.availableAttunement() == attunement, "a lesson costs nothing");
        ticks(keeper, 65);
        keeper.sleeping = true; keeper.sleepTimer = 1; keeper.tickCount += 24000;
        DreamEncounterManager.progress(keeper).lastSleep = Long.MIN_VALUE; tick(keeper);
        check(!DreamEncounterManager.status(keeper).contains("lesson_keeper"), "a learned lesson is not dreamt again");
        keeper.sleeping = false; keeper.sleepTimer = 0; tick(keeper);
        DreamEncounterManager.stopDebug(keeper);
        report.addProperty("lesson_keeper_teaches_light", true);

        // The Wayfarer: Dash on saved spell 2 and Glide on spell 3, falls from the start floor reset, a fall
        // from the course fails and gives every slot and glyph back.
        Sleeper way = fixture(server, fixtures);
        VrilData wv = Spells.data(way);
        wv.awaken(VrilPath.WAYFARER); wv.setTier(VrilPath.WAYFARER, 1);
        wv.learn(self); wv.learn(glyph("heal"));
        wv.setSlot(dev.agartha.item.VrilFocusItem.Kind.STAFF, 0, marker); wv.setSlot(dev.agartha.item.VrilFocusItem.Kind.STAFF, 1, List.of()); wv.prepare(marker);
        DreamEncounterManager.debugStart(way, "lesson_wayfarer");
        enter(way);
        o = DreamArena.origin(DreamEncounterManager.progress(way).slot);
        check(wv.slot(dev.agartha.item.VrilFocusItem.Kind.STAFF, 0).equals(List.of(self, glyph("glide"))) && wv.slot(dev.agartha.item.VrilFocusItem.Kind.STAFF, 1).equals(List.of(self, glyph("dash"))) && wv.slot(dev.agartha.item.VrilFocusItem.Kind.STAFF, 2).equals(List.of(self, glyph("glide"))),
                "Glide on spell 1 and 3; Dash on spell 2 and prepared");
        check(wv.slot(dev.agartha.item.VrilFocusItem.Kind.ROD, 0).equals(List.of(self, glyph("glide"))) && wv.slot(dev.agartha.item.VrilFocusItem.Kind.ROD, 2).equals(List.of(self, glyph("glide"))), "every focus kind gets the lesson's quick casts");
        way.getInventory().setItem(3, new net.minecraft.world.item.ItemStack(
                dev.agartha.registry.AgarthaMagic.SPIRITWOOD_STAFF.get()));
        check(Spells.quickCast(way, 2), "Quick Cast 3 casts Glide in the Wayfarer lesson");
        var glide = way.getEffect(dev.agartha.registry.AgarthaMagic.GLIDE);
        check(glide != null && glide.isAmbient(), "the lesson's Glide is the kind that carries in a dream");
        way.removeEffect(dev.agartha.registry.AgarthaMagic.GLIDE);
        // Both bindings use the same effect cooldown. The fixture runs in one server tick.
        wv.setCooldownUntil(glyph("glide"), 0L);
        check(Spells.quickCast(way, 0), "left click casts Glide in the Wayfarer lesson");
        check(Spells.quickCast(way, 0), "left click has no lesson spell");
        check(Spells.quickCast(way, 1), "Quick Cast 2 casts Dash in the Wayfarer lesson");
        way.setPos(o.getX() + .5, o.getY() - 20, o.getZ() + .5); tick(way);
        check(DreamEncounterManager.inDream(way) && way.getY() > o.getY(), "a fall from the start floor only puts you back");
        way.setPos(o.getX() + .5, o.getY() - 20, o.getZ() + 45); tick(way);
        check(!DreamEncounterManager.inDream(way), "a fall from the course ends the lesson");
        check(!wv.glyphs().contains(glyph("dash")) && !wv.glyphs().contains(glyph("glide")), "failing teaches nothing");
        check(wv.glyphs().contains(self), "a glyph known before the lesson is kept");
        check(wv.slot(dev.agartha.item.VrilFocusItem.Kind.STAFF, 0).equals(marker) && wv.slot(dev.agartha.item.VrilFocusItem.Kind.STAFF, 1).isEmpty() && wv.slot(dev.agartha.item.VrilFocusItem.Kind.STAFF, 2).isEmpty() && wv.prepared().equals(marker), "failing restores the spells");
        check(wv.slot(dev.agartha.item.VrilFocusItem.Kind.ROD, 0).isEmpty() && wv.slot(dev.agartha.item.VrilFocusItem.Kind.ROD, 1).isEmpty() && wv.slot(dev.agartha.item.VrilFocusItem.Kind.ROD, 2).isEmpty(), "every focus kind's spells are restored");
        ticks(way, 65);
        report.addProperty("lesson_wayfarer_binds_and_restores", true);

        // The debug conditions override also lets a pathless player use Quick Cast 1.
        Sleeper pathlessWayfarer = fixture(server, fixtures);
        pathlessWayfarer.getInventory().setItem(3, new net.minecraft.world.item.ItemStack(
                dev.agartha.registry.AgarthaMagic.SPIRITWOOD_STAFF.get()));
        DreamEncounterManager.debugStart(pathlessWayfarer, "lesson_wayfarer");
        enter(pathlessWayfarer);
        check(Spells.quickCast(pathlessWayfarer, 1), "Quick Cast 1 works in a pathless debug lesson");
        DreamEncounterManager.stopDebug(pathlessWayfarer);
        report.addProperty("lesson_wayfarer_pathless_quick_cast", true);

        // The Hollow Step lesson is walled off; the other labyrinths have a way out.
        for (String stage : new String[] {"lesson_hollow_step", "lesson_hollow", "lesson_seeker"}) {
            Sleeper p = fixture(server, fixtures);
            VrilData pv = Spells.data(p);
            VrilPath path = stage.equals("lesson_seeker") ? VrilPath.SEEKER : VrilPath.HOLLOW;
            pv.awaken(path); pv.setTier(path, 4);
            DreamEncounterManager.debugStart(p, stage);
            enter(p);
            o = DreamArena.origin(DreamEncounterManager.progress(p).slot);
            if (stage.equals("lesson_hollow_step")) {
                check(LessonArenas.sealed(astral, o, stage) && !LessonArenas.reachable(astral, o, stage),
                        "the Hollow Step labyrinth is walled off");
                check(pv.glyphs().contains(glyph("hollow_step")) && pv.glyphs().contains(glyph("shadowsight")),
                        "the Hollow Step lesson lends both Effects");
                int exit = LessonArenas.exitZ(stage);
                p.setPos(o.getX() + .5, o.getY() + 1, o.getZ() + exit - 3.5);
                p.setYRot(0F); p.setXRot(45F); // facing the far wall, looking down at the floor
                check(Spells.cast(p), "Hollow Step casts in its lesson");
                check(p.getZ() >= o.getZ() + exit, "and carries through the far wall, even looking down: " + (p.getZ() - o.getZ()));
            } else check(LessonArenas.reachable(astral, o, stage), stage + " has a way out");
            if (stage.equals("lesson_seeker")) {
                check(dev.agartha.boss.DreamLessons.visionPoint(p) != null, "Far Eye looks down on the Seeker's labyrinth");
                var before = p.position();
                check(Spells.cast(p), "Far Eye casts in the Seeker lesson");
                check(p.position().equals(before) && p.getCamera() == p,
                        "the sleeper's body stays where it was, free to walk: " + before + " " + p.position() + " " + (p.getCamera() == p));
                check(p.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING), "and glows to be seen from above");
            }
            DreamEncounterManager.stopDebug(p);
            check(!pv.glyphs().contains(glyph("far_eye")) && !pv.glyphs().contains(glyph("hollow_step")),
                    "a stopped lesson takes back what it lent");
        }
        report.addProperty("lesson_labyrinths", true);
    }

    /** With Curios loaded, a Vril Gauntlet in a hands slot casts and wears like one in the off hand. */
    private static void gauntletCurios(MinecraftServer server, List<Sleeper> fixtures, JsonObject report) {
        if (!net.neoforged.fml.ModList.get().isLoaded("curios")) { report.addProperty("gauntlet_curios", "skipped: Curios not loaded"); return; }
        Sleeper p = fixture(server, fixtures);
        VrilData v = Spells.data(p);
        v.awaken(VrilPath.KEEPER); v.setTier(VrilPath.KEEPER, 1);
        v.learn(glyph("self")); v.learn(glyph("heal"));
        v.setGauntletSpell(0, List.of(glyph("self"), glyph("heal")));
        check(!dev.agartha.vril.Spells.castGauntlet(p, 0), "no Gauntlet worn, no cast");
        var stack = new net.minecraft.world.item.ItemStack(dev.agartha.registry.AgarthaVrilItems.VRIL_GAUNTLET.get());
        String equipped = dev.agartha.compat.CuriosCompat.equip(p, "hands", stack);
        check(equipped.isEmpty(), "players have a Curios hands slot: " + equipped);
        var worn = dev.agartha.item.VrilGauntletItem.worn(p);
        check(worn != null && worn.curiosSlot(), "a Gauntlet in a hands slot is worn");
        check(dev.agartha.item.VrilGauntletItem.owned(p), "a Gauntlet in a hands slot counts for the Inscribe tab");
        check(dev.agartha.vril.Spells.castGauntlet(p, 0), "the Curios Gauntlet casts its spell");
        check(dev.agartha.compat.CuriosCompat.stack(p, stack.getItem()).getDamageValue() == dev.agartha.vril.VrilBalance.STAFF_CAST_WEAR,
                "the cast wears the Curios Gauntlet");
        report.addProperty("gauntlet_curios", true);
    }

    /** Hindsight: granted by the Seeker faction choice; one second back at level 1, more by level. */
    private static void hindsight(MinecraftServer server, List<Sleeper> fixtures, JsonObject report) {
        Sleeper p = fixture(server, fixtures);
        VrilData v = Spells.data(p);
        v.awaken(VrilPath.SEEKER);
        DreamProgress d = DreamEncounterManager.progress(p);
        d.victory = true; d.faction = "seeker";
        Spells.grantUnlocked(p);
        ResourceLocation id = glyph("hindsight");
        check(v.glyphs().contains(id), "choosing the Seekers grants Hindsight");
        check(dev.agartha.vril.Hindsight.refusal(p) != null, "no past kept yet, no Hindsight");

        net.minecraft.world.phys.Vec3 a = p.position(), b = a.add(0, 30, 0);
        float health = p.getHealth();
        dev.agartha.vril.Hindsight.record(p);
        p.setPos(b);
        p.setHealth(health - 6);
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 200));
        for (int i = 0; i < 20; i++) dev.agartha.vril.Hindsight.record(p);
        check(dev.agartha.vril.Hindsight.refusal(p) == null, "a second kept, Hindsight can be cast: " + dev.agartha.vril.Hindsight.refusal(p));
        dev.agartha.vril.Hindsight.cast(p);
        check(p.position().distanceTo(a) < 0.01, "level 1 goes back one second, to where the caster stood: " + p.position());
        check(Math.abs(p.getHealth() - health) < 0.01, "health is as it was");
        check(!p.hasEffect(net.minecraft.world.effect.MobEffects.POISON), "effects gained since are gone");

        // Level 5: three seconds ago is in reach (one is not the furthest any more), and cooldowns return.
        v.setSpellLevel(id, 5);
        ResourceLocation heal = glyph("heal");
        dev.agartha.vril.Hindsight.record(p);
        p.setPos(b);
        v.setCooldownUntil(heal, p.serverLevel().getGameTime() + 10_000);
        for (int i = 0; i < 60; i++) dev.agartha.vril.Hindsight.record(p);
        dev.agartha.vril.Hindsight.cast(p);
        check(p.position().distanceTo(a) < 0.01, "level 5 reaches three seconds back");
        check(v.cooldownUntil(heal) == 0L, "level 5: the Effects cast since are ready again");

        // Level 9: nine seconds, and no more.
        v.setSpellLevel(id, 10);
        p.setPos(b);
        dev.agartha.vril.Hindsight.record(p);
        p.setPos(a);
        float vril = v.vril();
        for (int i = 0; i < 9 * 20; i++) dev.agartha.vril.Hindsight.record(p);
        v.spend(20F);
        dev.agartha.vril.Hindsight.record(p);
        dev.agartha.vril.Hindsight.cast(p);
        check(p.position().distanceTo(a) < 0.01, "level 10 stops at nine seconds: " + p.position());
        check(Math.abs(v.vril() - vril) < 0.01, "level 10: the Vril spent in between comes back");

        // Level 10: mark a moment, then return to it from further back than nine seconds.
        p.setPos(b);
        dev.agartha.vril.Hindsight.record(p);
        dev.agartha.vril.Hindsight.mark(p);
        p.setPos(a);
        for (int i = 0; i < 20 * 20; i++) dev.agartha.vril.Hindsight.record(p);
        check(dev.agartha.vril.Hindsight.refusal(p) == null, "a marked moment can be returned to");
        dev.agartha.vril.Hindsight.cast(p);
        check(p.position().distanceTo(b) < 0.01, "level 10 returns to the mark, twenty seconds back: " + p.position());
        dev.agartha.vril.Hindsight.record(p);
        check(dev.agartha.vril.Hindsight.refusal(p) != null, "the mark is spent, and the past begins again");
        report.addProperty("hindsight", true);
    }

    /** One dream roll per night: a failed roll uses the night, an interrupted sleep gives it back,
     *  and /time set day or night move the clock forward to a new night. */
    private static void nights(MinecraftServer server, List<Sleeper> fixtures, JsonObject report) {
        double previous = AgarthaConfig.DREAM_CHANCE.get();
        Sleeper p = fixture(server, fixtures);
        time(server, "time set 13000");
        long night = server.overworld().getDayTime() / 24000;
        AgarthaConfig.DREAM_CHANCE.set(0.0);
        p.sleeping = true; p.sleepTimer = 1; tick(p);
        check(DreamEncounterManager.sessionId(p).equals(NONE), "a failed roll offers nothing");
        check(DreamEncounterManager.progress(p).lastSleep == night, "a failed roll uses the night");
        p.sleeping = false; p.sleepTimer = 0; tick(p);
        AgarthaConfig.DREAM_CHANCE.set(1.0);
        p.sleeping = true; p.sleepTimer = 1; tick(p);
        check(DreamEncounterManager.sessionId(p).equals(NONE), "no second roll the same night");
        p.sleeping = false; p.sleepTimer = 0; tick(p);

        time(server, "time set day");
        time(server, "time set night");
        long next = server.overworld().getDayTime() / 24000;
        check(next == night + 1, "/time set day then night reach the next night: " + night + " -> " + next);
        p.sleeping = true; p.sleepTimer = 1; tick(p);
        check(!DreamEncounterManager.sessionId(p).equals(NONE), "/time set day and night allow a new roll");
        // Woken before the sleep completes: no dream, and the night's roll is given back.
        p.sleeping = false; p.sleepTimer = 50; tick(p); tick(p);
        check(DreamEncounterManager.sessionId(p).equals(NONE), "an interrupted sleep is no entry");
        check(DreamEncounterManager.progress(p).lastSleep != next, "an interrupted sleep gives the night's roll back");
        p.sleeping = true; p.sleepTimer = 1; tick(p);
        check(!DreamEncounterManager.sessionId(p).equals(NONE), "sleeping again after an interruption rolls again");
        p.sleeping = false; p.sleepTimer = 50; tick(p); tick(p);

        // Use this night with a failed roll, then /time set night alone (already night: a day later).
        AgarthaConfig.DREAM_CHANCE.set(0.0);
        p.sleeping = true; p.sleepTimer = 1; tick(p);
        p.sleeping = false; p.sleepTimer = 0; tick(p);
        AgarthaConfig.DREAM_CHANCE.set(1.0);
        time(server, "time set night");
        check(server.overworld().getDayTime() / 24000 == next + 1, "/time set night at night skips a day");
        p.sleeping = true; p.sleepTimer = 1; tick(p);
        check(!DreamEncounterManager.sessionId(p).equals(NONE), "/time set night alone allows a new roll at night");
        p.sleeping = false; p.sleepTimer = 50; tick(p); tick(p);
        AgarthaConfig.DREAM_CHANCE.set(previous);
        report.addProperty("one_roll_per_night_and_time_set", true);
    }

    private static void time(MinecraftServer server, String command) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
    }

    private static Sleeper fixture(MinecraftServer server, List<Sleeper> fixtures) {
        ServerLevel level = server.overworld();
        Sleeper p = new Sleeper(level); fixtures.add(p);
        BlockPos spawn = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, level.getSharedSpawnPos());
        p.setPos(spawn.getX() + .5, spawn.getY(), spawn.getZ() + .5);
        DreamEncounterManager.progress(p).route = true;
        VrilData vril = Spells.data(p);
        vril.setAttunement(100); vril.setWidenings(10); vril.setVril(vril.maxVril());
        check(vril.vril() >= DreamBalance.ENTRY_VRIL && vril.availableAttunement() >= DreamBalance.ENTRY_ATTUNEMENT,
                "fixture meets entry requirements");
        return p;
    }
    private static void acceptedSleep(Sleeper p) {
        p.sleeping = true; p.sleepTimer = 1; tick(p);
        check(!DreamEncounterManager.sessionId(p).equals(NONE), "eligible sleep creates session");
        p.sleeping = false; p.sleepTimer = 101; tick(p);
    }
    private static void enter(Sleeper p) {
        UUID id = DreamEncounterManager.sessionId(p);
        check(!id.equals(NONE), "offer exists");
        DreamEncounterManager.choose(p, id, 1);
        // Includes incremental chunk acquisition and the longer, camera-locked Air opening.
        for(int i=0;i<500 && !DreamEncounterManager.status(p).contains(" / running /");i++) tick(p);
        check(DreamEncounterManager.inDream(p) && DreamEncounterManager.progress(p).active(), "arena and intro completed");
        check(DreamEncounterManager.status(p).contains(" / running /"), "trial is running");
    }
    private static void fall(Sleeper p) { p.setPos(p.getX(), p.getY() - 20, p.getZ()); tick(p); }
    private static void advance(Sleeper p,double relativeZ) {
        double target=dev.agartha.boss.DreamArena.origin(DreamEncounterManager.progress(p).slot).getZ()+.5+relativeZ;
        while(p.getZ()<target) {
            check(DreamEncounterManager.inDream(p),"dream must remain active during staged traversal");
            p.setPos(p.getX(),p.getY(),Math.min(target,p.getZ()+.4)); tick(p);
            if(!DreamEncounterManager.inDream(p)) return; // A terminal crossing returns home immediately.
        }
    }
    private static void ticks(Sleeper p, int count) { for (int i = 0; i < count; i++) tick(p); }
    private static void tick(Sleeper p) { p.tickCount++; DreamEncounterManager.tick(new PlayerTickEvent.Post(p)); }
    private static void check(boolean condition, String message) { if (!condition) throw new IllegalStateException(message); }
    private static void near(float actual, float expected, String message) { check(Math.abs(actual - expected) < .001F, message); }
}
