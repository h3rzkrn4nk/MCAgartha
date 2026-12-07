package dev.agartha.vril;

import dev.agartha.network.WayshrineActionPayload;
import dev.agartha.network.WayshrineStatusPayload;
import dev.agartha.registry.AgarthaMagic;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Server side of the Wayshrine dialog: what the client shows ({@link WayshrineStatusPayload})
 * and what it may ask ({@link WayshrineActionPayload}). The client never decides anything; it
 * polls while the dialog is open, and the server re-checks the shrine and the player's reach.
 */
public final class Wayshrines {
    private Wayshrines() {
    }

    /** Sends the shrine's state to {@code player}; {@code open} asks the client to open the dialog. */
    public static void sendStatus(ServerPlayer player, BlockPos pos, boolean open) {
        PacketDistributor.sendToPlayer(player, status(player, pos, open));
    }

    public static void handle(ServerPlayer player, WayshrineActionPayload action) {
        BlockPos pos = action.pos();
        if (action.action() == WayshrineActionPayload.STOP) {
            VrilEvents.stopSeatedMeditation(player, pos);
            return;
        }
        if (!inReach(player, pos)) {
            sendStatus(player, pos, false);
            return;
        }
        BlockState state = player.level().getBlockState(pos);
        boolean lit = state.getValue(WayshrineBlock.LIT);
        VrilPath path = pathOf(action.path());
        VrilPath quiet = pathOf(action.quiet());
        switch (action.action()) {
            case WayshrineActionPayload.MEDITATE -> { if (lit) VrilEvents.startMeditation(player, pos, true); }
            case WayshrineActionPayload.AWAKEN -> {
                if (lit && path != VrilPath.NONE) Spells.awaken(player, path, quiet);
            }
            case WayshrineActionPayload.REOPEN -> {
                if (lit && Spells.reopen(player, path, quiet)) {
                    VrilEvents.stopSeatedMeditation(player, pos);
                    if (!sleep(player, pos, state)) player.sendSystemMessage(Component.translatable("message.agartha.wayshrine.path_spent"));
                }
            }
            case WayshrineActionPayload.PRIMARY -> {
                if (lit && Spells.makePrimary(player, path)) {
                    VrilEvents.stopSeatedMeditation(player, pos);
                    if (!sleep(player, pos, state)) player.sendSystemMessage(Component.translatable("message.agartha.wayshrine.path_spent"));
                }
            }
            case WayshrineActionPayload.MASTERY -> {
                if (lit) Spells.buyMastery(player, action.glyph(), action.path());
            }
            case WayshrineActionPayload.SPELL_LEVEL -> {
                if (lit) SpellLevels.buy(player, action.glyph());
            }
            case WayshrineActionPayload.LEVEL_UP -> {
                if (lit && Spells.levelUp(player, path)) {
                    VrilEvents.stopSeatedMeditation(player, pos);
                    if (!sleep(player, pos, state)) player.sendSystemMessage(Component.translatable("message.agartha.wayshrine.tier_spent"));
                }
            }
            case WayshrineActionPayload.LEARN -> { if (lit) learn(player, pos, state); }
            case WayshrineActionPayload.WIDEN -> {
                if (lit) Spells.widen(player);
            }
            case WayshrineActionPayload.EXTINGUISH -> {
                if (lit) {
                    VrilEvents.stopSeatedMeditation(player, pos);
                    if (!sleep(player, pos, state)) player.sendSystemMessage(Component.translatable("message.agartha.wayshrine.extinguished"));
                }
            }
            default -> { }
        }
        sendStatus(player, pos, false);
    }

    private static VrilPath pathOf(int ordinal) {
        return ordinal > 0 && ordinal < VrilPath.values().length ? VrilPath.values()[ordinal] : VrilPath.NONE;
    }

    /** Teaches a random glyph, then the shrine sleeps until it is kindled again. */
    private static void learn(ServerPlayer player, BlockPos pos, BlockState state) {
        if (Spells.learnAtShrine(player) == null) return; // it said why
        if (!sleep(player, pos, state)) player.sendSystemMessage(Component.translatable("message.agartha.wayshrine.spent"));
    }

    /** Puts a lit shrine back to dormant, with smoke and a fading tone. A shrine with no Kindlings
     *  left becomes an Exhausted Wayshrine instead; returns whether it did (the caller's own
     *  "needs a new offering" message would then be wrong). */
    private static boolean sleep(ServerPlayer player, BlockPos pos, BlockState state) {
        ServerLevel level = player.level();
        // The creative-only Debug Wayshrine never goes out.
        if (WayshrineBlock.unlimited(state)) {
            player.sendOverlayMessage(Component.translatable("message.agartha.wayshrine.debug_stays_lit"));
            return true;
        }
        if (exhaust(level, pos, state)) {
            player.sendSystemMessage(Component.translatable("message.agartha.wayshrine.exhausted_now"));
            return true;
        }
        level.setBlock(pos, state.setValue(WayshrineBlock.LIT, false), 3);
        level.playSound(null, pos, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.9F, 0.8F);
        level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5,
                16, 0.3, 0.2, 0.3, 0.01);
        return false;
    }

    /** Turns the Wayshrine at {@code pos} into an Exhausted Wayshrine if it has no Kindlings left;
     *  returns whether it did. The bowl on top, if any, stays. */
    public static boolean exhaust(ServerLevel level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof WayshrineBlock) || state.getValue(WayshrineBlock.LIMIT) == 0
                || WayshrineBlock.kindlingsLeft(state) > 0) {
            return false;
        }
        level.setBlock(pos, AgarthaMagic.EXHAUSTED_WAYSHRINE.get().defaultBlockState(), 3);
        level.playSound(null, pos, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.0F, 0.5F);
        level.playSound(null, pos, SoundEvents.DEEPSLATE_BREAK, SoundSource.BLOCKS, 1.0F, 0.6F);
        double x = pos.getX() + 0.5, y = pos.getY() + 1.1, z = pos.getZ() + 0.5;
        level.sendParticles(ParticleTypes.LARGE_SMOKE, x, y, z, 30, 0.35, 0.3, 0.35, 0.02);
        level.sendParticles(ParticleTypes.ASH, x, y - 0.5, z, 40, 0.5, 0.6, 0.5, 0.0);
        return true;
    }

    private static boolean inReach(ServerPlayer player, BlockPos pos) {
        return player.isAlive() && !player.isSpectator()
                && player.level().getBlockState(pos).getBlock() instanceof WayshrineBlock
                && player.distanceToSqr(pos.getCenter()) <= VrilEvents.DIALOG_REACH * VrilEvents.DIALOG_REACH;
    }

    private static WayshrineStatusPayload status(ServerPlayer player, BlockPos pos, boolean open) {
        if (!inReach(player, pos)) return WayshrineStatusPayload.gone(pos);
        ServerLevel level = player.level();
        BlockState shrineState = level.getBlockState(pos);
        boolean lit = shrineState.getValue(WayshrineBlock.LIT);
        int kindlingsLeft = WayshrineBlock.unlimited(shrineState) ? WayshrineStatusPayload.UNLIMITED
                : shrineState.getValue(WayshrineBlock.LIMIT) == 0 ? -1 : WayshrineBlock.kindlingsLeft(shrineState);
        dev.agartha.boss.DreamProgress dream = dev.agartha.boss.DreamEncounterManager.progress(player);
        int gates = dream.guardianTierUnlocked() ? 1 : 0;
        for (VrilPath path : VrilPath.AWAKENABLE) {
            if (dream.factionTierUnlocked(path.getSerializedName())) gates |= 1 << (1 + path.ordinal());
        }
        VrilData data = Spells.data(player);
        long now = level.getGameTime();
        int cooldown = (int) Math.max(0L, data.meditationReadyAt() - now);
        boolean meditatingHere = data.meditating() && data.meditationShrine() == pos.asLong();
        int meditationTicks = meditatingHere ? data.meditationTicks() : -1;
        if (lit) {
            return new WayshrineStatusPayload(pos, open, true, true, false, false, false, 0F, 0, 0, 0, 0, 0F,
                    List.of(), false, false, cooldown, meditationTicks, kindlingsLeft, gates, 0);
        }

        Optional<Ritual> kindling = level.registryAccess().lookupOrThrow(VrilRegistries.RITUAL).listElements()
                .map(Holder.Reference::value)
                .filter(r -> r.result() == Ritual.Result.KINDLE_WAYSHRINE).findFirst();
        Ritual r = kindling.orElse(null);
        BlockPos bowlPos = pos.above();
        OfferingBowlBlockEntity bowl = level.getBlockEntity(bowlPos) instanceof OfferingBowlBlockEntity b ? b : null;
        boolean offeringOk = bowl != null && r != null && r.offering().test(bowl.offering());
        OfferingBowlBlockEntity.Circle circle = OfferingBowlBlockEntity.circle(level, bowlPos);
        List<Identifier> offeringItems = r == null ? List.of()
                : r.offering().items().map(Holder::value).map(BuiltInRegistries.ITEM::getKey).limit(8).toList();
        boolean needsField = r != null && r.minLeyline() > 0F;
        boolean fieldOk = !needsField || VrilField.strength(level, bowlPos) >= r.minLeyline();
        return new WayshrineStatusPayload(pos, open, true, false, r != null, bowl != null, offeringOk,
                bowl != null && bowl.running() ? Math.max(0.001F, bowl.progress(level)) : 0F,
                circle.candles(), r == null ? 0 : r.candles(),
                circle.crystals(), r == null ? 0 : r.crystals(),
                r == null ? 0F : r.vrilCost(), offeringItems, needsField, fieldOk, cooldown, meditationTicks, kindlingsLeft,
                gates, bowl == null ? 0 : bowl.offering().getCount());
    }
}
