package dev.agartha.validation;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dev.agartha.boss.DreamBalance;
import dev.agartha.boss.DreamArena;
import dev.agartha.boss.DreamEncounterManager;
import dev.agartha.boss.DreamProgress;
import dev.agartha.config.AgarthaConfig;
import dev.agartha.vril.Spells;
import dev.agartha.vril.VrilData;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Relative;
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
                Set<Relative> relative, float yaw, float pitch, boolean dismount) {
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
        boolean previouslyForced=astral.getForceLoadedChunks().contains(net.minecraft.world.level.ChunkPos.pack(0,0));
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
            check(astral.getForceLoadedChunks().contains(net.minecraft.world.level.ChunkPos.pack(0,0)),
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
                        warned|=dropper.level().getBlockState(platform).is(net.minecraft.world.level.block.Blocks.STAINED_GLASS.red());
                    }
                    check(warned && dropper.level().getBlockState(platform).isAir(),
                            "prolonged contact warns then removes the actual Air platform");
                    report.addProperty("air_platforms_collapse_only_after_contact",true);
                }
                                if(stage.equals("mirror")) {
                                        var creepId=net.minecraft.resources.Identifier.fromNamespaceAndPath("agartha","dream_mirror_creep");
                                        check(!dropper.isSprinting() && !dropper.isShiftKeyDown(),"Mirror disables sprint and crouch animation");
                                        check(dropper.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)
                                                        .hasModifier(creepId),"Mirror applies sneak-equivalent speed without crouching");
                                }
                var fatigueId=net.minecraft.resources.Identifier.fromNamespaceAndPath("agartha","dream_fire_fatigue");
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
                var output=net.minecraft.world.level.storage.TagValueOutput.createWithContext(
                        net.minecraft.util.ProblemReporter.DISCARDING,server.registryAccess());
                DreamEncounterManager.progress(dropper).serialize(output);
                DreamProgress persisted=new DreamProgress();
                persisted.deserialize(net.minecraft.world.level.storage.TagValueInput.create(
                        net.minecraft.util.ProblemReporter.DISCARDING,server.registryAccess(),output.buildResult()));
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

    private static Sleeper fixture(MinecraftServer server, List<Sleeper> fixtures) {
        ServerLevel level = server.overworld();
        Sleeper p = new Sleeper(level); fixtures.add(p);
        BlockPos spawn = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, level.getRespawnData().pos());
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
