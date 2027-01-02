package dev.agartha.vril;

import net.minecraft.world.InteractionHand;
import dev.agartha.registry.AgarthaSounds;
import dev.agartha.registry.AgarthaMagic;
import dev.agartha.registry.AgarthaParticles;
import dev.agartha.world.Leylines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Per-player Vril upkeep on the server: regeneration (faster inside a kindled Wayshrine's pocket;
 * leylines don't refill Vril), first visits to leyline nodes (which teach Power), the corruption
 * stage-one effect, and shrine meditation.
 */
public final class VrilEvents {
    private static final int INTERVAL = 20;
    /** How far a crouching meditator may be from the shrine's centre, in blocks. */
    private static final double MEDITATION_REACH = 2.5;
    /** The same for a meditation begun from the dialog: the shrine's interaction reach. */
    static final double DIALOG_REACH = 6.0;

    private VrilEvents() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(VrilEvents::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(VrilEvents::onRightClickBlock);
        PassiveVril.register();
        NeoForge.EVENT_BUS.addListener(VrilEvents::onSlept);
        NeoForge.EVENT_BUS.addListener(VrilRain::onLevelTick);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            // Saves that made the faction choice before its glyph came with it get the glyph now.
            if (e.getEntity() instanceof ServerPlayer p) Spells.grantUnlocked(p);
            resync(e.getEntity());
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerRespawnEvent.class, e -> {
            // Coming back through the End's portal is a respawn too, but nobody died.
            if (!e.isEndConquered() && e.getEntity() instanceof ServerPlayer p) {
                VrilData data = Spells.data(p);
                data.setCorruption(VrilBalance.afterDeath(data.corruption()));
                updateCorruptionEffect(p, data);
            }
            resync(e.getEntity());
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, e -> resync(e.getEntity()));
    }

    /** A night slept through (or a day, for the Hollow) takes a little corruption off everyone still in bed. A sleep that
     *  turned into a dream, or was broken off, does nothing. */
    private static void onSlept(net.neoforged.neoforge.event.level.SleepFinishedTimeEvent event) {
        if (!(event.getLevel() instanceof net.minecraft.server.level.ServerLevel level)) return;
        for (ServerPlayer p : level.players()) {
            if (!p.isSleepingLongEnough()) continue;
            VrilData data = Spells.data(p);
            if (data.corruption() <= 0F) continue;
            data.addCorruption(-VrilBalance.SLEEP_CLEANSE);
            updateCorruptionEffect(p, data);
            Spells.sync(p);
        }
    }

    private static void resync(net.minecraft.world.entity.player.Player player) {
        if (player instanceof ServerPlayer serverPlayer) Spells.sync(serverPlayer);
    }

    /** Vanilla skips block use when crouching with an item in either hand. Allow shrine rest
     *  and rotation of a Star Lens with an empty main hand. */
    private static void onRightClickBlock(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (!event.getEntity().isShiftKeyDown()) return;
        BlockState state = event.getLevel().getBlockState(event.getPos());
        BlockPos altar = state.getBlock() instanceof StarTelescopeBlock
                ? StarTelescopeBlock.findAltar(event.getLevel(), event.getPos()) : event.getPos();
        if (altar == null) return;
        BlockState shrine = event.getLevel().getBlockState(altar);
        if (shrine.getBlock() instanceof StarLensBlock lens
                && event.getHand() == InteractionHand.MAIN_HAND && event.getItemStack().isEmpty()) {
            // Handle explicitly: crouching otherwise bypasses normal block use with an occupied offhand.
            var result = lens.useWithoutItem(shrine, event.getLevel(), altar, event.getEntity(), event.getHitVec());
            event.setCancellationResult(result);
            event.setCanceled(true);
            return;
        }
        if (shrine.getBlock() instanceof WayshrineBlock && shrine.getValue(WayshrineBlock.LIT)) {
            event.setUseBlock(net.neoforged.neoforge.common.util.TriState.TRUE);
        }
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()) return;
        if (dev.agartha.boss.DreamEncounterManager.inDream(player)) return;
        VrilData data = Spells.data(player);
        if (data.meditating()) tickMeditation(player, data);
        if (data.stage() == 4) dev.agartha.quest.QuestEvents.QUEST.get().trigger(player, "the_last_human", 1);
        // A Hollow doesn't burn out at 100%: their casts cost more instead (VrilBalance.hollowStrain).
        if (data.corruption() >= VrilBalance.CORRUPTION_CAP && !data.burntOut() && !data.active(VrilPath.HOLLOW)) {
            burnOut(player, data);
        }
        if (player.tickCount % INTERVAL != 0) return;

        ServerLevel level = player.serverLevel();
        boolean changed = false;
        if (data.burntOut() && level.getGameTime() >= data.burnoutUntil()) {
            data.endBurnout();
            player.sendSystemMessage(Component.translatable("message.agartha.burnout.end"));
            level.playSound(null, player.blockPosition(), AgarthaSounds.cue("spell.burnout_end"), SoundSource.PLAYERS, 0.8F, 1F);
            changed = true;
        }
        if (data.vril() < data.maxVril() && !data.burntOut() && VrilField.regenerates(level)) {
            changed = regenerate(player, level, data);
        }
        changed |= PassiveVril.tick(player, level, data, INTERVAL / 20F);
        countRoad(player, level, data);
        if (level.dimension().equals(VrilField.AGARTHA)) {
            Leylines.Node node = Leylines.forSeed(level.getSeed())
                    .nodeNear(player.getX(), player.getZ(), Leylines.NODE_RADIUS);
            if (node != null && data.visitNode(node.cx(), node.cz())) {
                player.sendSystemMessage(Component.translatable("message.agartha.leyline.node"));
                level.playSound(null, player.blockPosition(), AgarthaSounds.cue("spell.leyline"),
                        SoundSource.PLAYERS, 1.0F, 1F);
                Spells.grantUnlocked(player); // leyline_node glyphs (none shipped; Power is a shrine lesson); no attunement
                changed = true;
            }
        }
        updateCorruptionEffect(player, data);
        WispCompanion.ensure(player);
        if (changed) Spells.sync(player);
    }

    /** Where each player was at their last interval in Agartha, for the road the Waymarking asks for. */
    private static final java.util.Map<java.util.UUID, Vec3> ROAD_LAST = new java.util.HashMap<>();
    /** A jump of more than this many blocks in one interval is a teleport or crossing, not travel. */
    private static final double ROAD_MAX_STEP = 150.0;

    /** Counts the ground covered in Agartha since the last Waymarking (any way of moving, riding
     *  included; teleports and other dimensions don't count). {@link VrilBalance#WAYMARKING_TRAVEL}
     *  blocks are needed between two Waymarkings. */
    private static void countRoad(ServerPlayer player, ServerLevel level, VrilData data) {
        if (!level.dimension().equals(VrilField.AGARTHA)) {
            ROAD_LAST.remove(player.getUUID());
            return;
        }
        Vec3 now = player.position();
        Vec3 before = ROAD_LAST.put(player.getUUID(), now);
        if (before == null) return;
        double dx = now.x - before.x, dz = now.z - before.z;
        double blocks = Math.sqrt(dx * dx + dz * dz);
        if (blocks > 0 && blocks <= ROAD_MAX_STEP) data.travel((float) blocks);
    }

    /** One interval of Vril regeneration. Off Hard, Vril trickles back anywhere; a kindled
     *  Wayshrine's pocket and a charged Vril crystal close by each add to it. On Hard only those
     *  two refill it. Leylines add nothing. Vril drawn from a crystal wears its charge down. */
    private static boolean regenerate(ServerPlayer player, ServerLevel level, VrilData data) {
        boolean hard = level.getDifficulty() == Difficulty.HARD;
        boolean shrine = VrilField.shrineRegenerates(level, player.blockPosition(), data.active(VrilPath.HOLLOW));
        BlockPos crystal = VrilCrystalBlock.nearestCharged(level, player.blockPosition());
        float gain = VrilBalance.regenPerTick(hard, shrine, crystal != null) * INTERVAL;
        if (gain <= 0F) return false;
        float missing = data.maxVril() - data.vril();
        data.setVril(data.vril() + gain);
        if (crystal != null) {
            // The crystal's share of what actually refilled.
            float share = VrilBalance.CRYSTAL_REGEN_PER_SECOND / 20F * INTERVAL / gain;
            int charges = data.drawFromCrystal(Math.min(gain, missing) * share);
            for (int i = 0; i < charges; i++) VrilCrystalBlock.drain(level, crystal);
            Vec3 from = crystal.getCenter();
            Vec3 to = player.position().add(0, player.getBbHeight() * 0.5, 0);
            Vec3 d = to.subtract(from);
            // Enchant glyphs fly from the offset toward the spawn point: from the crystal to the player.
            for (int i = 0; i < 6; i++) {
                double jx = (level.getRandom().nextDouble() - 0.5) * 0.6, jz = (level.getRandom().nextDouble() - 0.5) * 0.6;
                level.sendParticles(ParticleTypes.ENCHANT, to.x, to.y, to.z, 0, -d.x + jx, -d.y, -d.z + jz, 1.0);
            }
            level.sendParticles(ParticleTypes.END_ROD, from.x + d.x * 0.5, from.y + d.y * 0.5, from.z + d.z * 0.5,
                    2, 0.2, 0.2, 0.2, 0.0);
        }
        return true;
    }

    /** Keeps the Touched effect in step with the corruption stage (milk only lifts it briefly). */
    /** The meditation's animation, one tick of it: runes spiral in around the player as the
     *  meditation deepens, motes stream from the shrine's flame into the player, and a chime
     *  rises in pitch each second. */
    private static void meditationEffects(ServerLevel level, ServerPlayer player, BlockPos shrine, int ticks) {
        float progress = Math.min(1F, ticks / (float) VrilBalance.MEDITATION_TICKS);
        double px = player.getX(), py = player.getY(), pz = player.getZ();
        if (ticks % 2 == 0) {
            double radius = 1.6 - 1.1 * progress;
            for (int arm = 0; arm < 3; arm++) {
                double a = ticks * 0.32 + arm * (Math.PI * 2 / 3);
                double h = 0.15 + 1.6 * ((ticks * 0.05 + arm / 3.0) % 1.0);
                level.sendParticles(AgarthaParticles.RUNE.get(), px + Math.cos(a) * radius, py + h,
                        pz + Math.sin(a) * radius, 1, 0, 0, 0, 0);
            }
        }
        // A stream from the flame on the shrine to the player's chest, three motes along it.
        double sx = shrine.getX() + 0.5, sy = shrine.getY() + 1.2, sz = shrine.getZ() + 0.5;
        double tx = px, ty = player.getY() + 1.1, tz = pz;
        for (int i = 0; i < 3; i++) {
            double f = ((ticks * 0.06) + i / 3.0) % 1.0;
            level.sendParticles(AgarthaMagic.SPELL_HEAL.get(), sx + (tx - sx) * f,
                    sy + (ty - sy) * f + Math.sin(f * Math.PI) * 0.6, sz + (tz - sz) * f, 1, 0.02, 0.02, 0.02, 0);
        }
        if (ticks % 5 == 0) {
            level.sendParticles(AgarthaParticles.MOTE.get(), sx, sy, sz, 3, 0.25, 0.2, 0.25, 0.01);
        }
        if (ticks % 20 == 0) {
            level.playSound(null, player.blockPosition(), AgarthaSounds.cue("spell.meditate"), SoundSource.PLAYERS,
                    0.8F, 0.7F + 0.6F * progress);
        }
    }

    /** The burst when a meditation completes: a ring of light around the player and rising motes. */
    private static void meditationComplete(ServerLevel level, ServerPlayer player) {
        double px = player.getX(), py = player.getY(), pz = player.getZ();
        for (int i = 0; i < 32; i++) {
            double a = i * Math.PI * 2 / 32;
            level.sendParticles(AgarthaParticles.MOTE.get(), px + Math.cos(a) * 0.8, py + 0.2, pz + Math.sin(a) * 0.8,
                    0, Math.cos(a) * 0.25, 0.05, Math.sin(a) * 0.25, 1.0);
        }
        level.sendParticles(AgarthaMagic.SPELL_HEAL.get(), px, py + 1.0, pz, 40, 0.6, 0.8, 0.6, 0.04);
    }

    /** Reaching 100% corruption: the Hollowed burn-out. Vril falls to 0 and stays there for ten
     *  minutes (no casting, no rituals), and corruption drops back to 90% so it can't chain. */
    static void burnOut(ServerPlayer player, VrilData data) {
        ServerLevel level = player.serverLevel();
        data.burnOut(level.getGameTime() + VrilBalance.BURNOUT_TICKS);
        BeamChannels.stopFor(player);
        player.sendSystemMessage(Component.translatable("message.agartha.burnout.start"));
        level.playSound(null, player.blockPosition(), AgarthaSounds.cue("spell.burnout"), SoundSource.PLAYERS, 0.6F, 1F);
        level.sendParticles(ParticleTypes.SQUID_INK, player.getX(), player.getY() + 1, player.getZ(), 60, 0.6, 0.9, 0.6, 0.05);
        player.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.DARKNESS, 100, 0, false, false));
        updateCorruptionEffect(player, data);
        Spells.sync(player);
    }

    public static void updateCorruptionEffect(ServerPlayer player, VrilData data) {
        MobEffectInstance current = player.getEffect(AgarthaMagic.CORRUPTION_TOUCHED);
        if (data.stage() >= 1) {
            if (current == null) {
                player.addEffect(new MobEffectInstance(AgarthaMagic.CORRUPTION_TOUCHED,
                        MobEffectInstance.INFINITE_DURATION, 0, true, false, true));
            }
        } else if (current != null) {
            player.removeEffect(AgarthaMagic.CORRUPTION_TOUCHED);
        }
    }

    // ---- Shrine meditation ----

    /** Begins a meditation: crouching at the shrine, or {@code seated} from its dialog (which
     *  keeps the player in place until it is closed). */
    static void startMeditation(ServerPlayer player, BlockPos shrine, boolean seated) {
        VrilData data = Spells.data(player);
        long now = player.serverLevel().getGameTime();
        if (data.meditating()) return;
        if (now < data.meditationReadyAt()) {
            long seconds = (data.meditationReadyAt() - now + 19) / 20;
            if (!seated) player.displayClientMessage(Component.translatable("message.agartha.meditation.rested", seconds), true);
            return;
        }
        data.startMeditation(shrine.asLong(), seated);
        player.serverLevel().playSound(null, shrine, AgarthaSounds.cue("block.wayshrine.begin"), SoundSource.BLOCKS, 0.9F, 1F);
        if (!seated) player.displayClientMessage(Component.translatable("message.agartha.meditation.begin"), true);
    }

    /** Ends a dialog meditation at {@code shrine} early (the dialog closed). */
    static void stopSeatedMeditation(ServerPlayer player, BlockPos shrine) {
        VrilData data = Spells.data(player);
        if (data.meditating() && data.meditationSeated() && data.meditationShrine() == shrine.asLong()) {
            data.stopMeditation();
        }
    }

    private static void tickMeditation(ServerPlayer player, VrilData data) {
        ServerLevel level = player.serverLevel();
        BlockPos shrine = BlockPos.of(data.meditationShrine());
        BlockState state = level.getBlockState(shrine);
        boolean lit = state.getBlock() instanceof WayshrineBlock && state.getValue(WayshrineBlock.LIT);
        boolean seated = data.meditationSeated();
        double reach = seated ? DIALOG_REACH : MEDITATION_REACH;
        if (!lit || (!seated && !player.isShiftKeyDown())
                || player.distanceToSqr(shrine.getCenter()) > reach * reach) {
            data.stopMeditation();
            player.displayClientMessage(Component.translatable("message.agartha.meditation.broken"), true);
            if (seated) Wayshrines.sendStatus(player, shrine, false);
            return;
        }
        int ticks = data.tickMeditation();
        meditationEffects(level, player, shrine, ticks);
        if (ticks < VrilBalance.MEDITATION_TICKS) return;

        long now = level.getGameTime();
        data.stopMeditation();
        // Shrinewarden (Keeper 2): rest comes back twice as fast.
        data.setMeditationReadyAt(now + (data.activeTier(VrilPath.KEEPER) >= 2
                ? VrilBalance.SHRINEWARDEN_COOLDOWN : VrilBalance.MEDITATION_COOLDOWN));
        // Use the same Overworld day clock for meditation in every dimension and dream rolls.
        ServerLevel overworld = level.getServer().overworld();
        long dayTime = overworld.getDayTime();
        data.useOverworldMeditationClock(dayTime, overworld.getGameTime());
        data.recordMeditationDay(VrilData.meditationDay(dayTime));
        ShrineType type = WayshrineBlock.typeOf(state);
        if (type == null || type == ShrineType.WAYSHRINE) {
            // From Marked on, meditation only soothes (−5%, never below 50%).
            data.setCorruption(VrilBalance.afterMeditation(data.corruption()));
            updateCorruptionEffect(player, data);
            player.sendSystemMessage(Component.translatable("message.agartha.meditation.complete"));
        } else {
            ShrineRest.complete(player, level, shrine, type, data);
        }
        level.playSound(null, shrine, AgarthaSounds.cue("spell.meditate_done"), SoundSource.BLOCKS, 1.0F, 1F);
        meditationComplete(level, player);
        if (data.meditationAttunementDue(now)) {
            data.markMeditationAttunement(now);
            Spells.attune(player, VrilBalance.MEDITATION_ATTUNEMENT);
        }
        data.setVril(data.maxVril());
        Spells.sync(player);
        if (seated) Wayshrines.sendStatus(player, shrine, false);
    }
}
