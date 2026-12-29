package dev.agartha.network;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.Agartha;
import dev.agartha.vril.Spells;
import dev.agartha.vril.VrilBalance;
import dev.agartha.vril.VrilData;
import dev.agartha.vril.VrilField;
import dev.agartha.vril.VrilPath;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client-to-server: one of the phase 6 player actions. {@link #GAUNTLET} casts loadout spell
 * {@code arg}; {@link #SET_GAUNTLET} copies the prepared spell into loadout slot {@code arg} at a
 * lit shrine (the Inscribe tab); {@link #DOUBLE_JUMP} pays for a Wayfarer's double jump, which the
 * client has already made (it owns its own movement).
 */
public record VrilActionPayload(int action, int arg) implements CustomPacketPayload {
    public static final int GAUNTLET = 0, SET_GAUNTLET = 1, DOUBLE_JUMP = 2, BLOODLETTING = 3, STEED = 4;

    public static final Type<VrilActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "vril_action"));

    public static final StreamCodec<ByteBuf, VrilActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, VrilActionPayload::action, ByteBufCodecs.VAR_INT, VrilActionPayload::arg,
            VrilActionPayload::new);

    public static void handle(VrilActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || player.isSpectator()) return;
        switch (payload.action()) {
            case GAUNTLET -> Spells.castGauntlet(player, payload.arg());
            case SET_GAUNTLET -> setGauntlet(player, payload.arg());
            case DOUBLE_JUMP -> doubleJump(player);
            // The action key on one's own Vril Steed: its form's move (charge, roar, dive).
            case STEED -> {
                if (player.getVehicle() instanceof dev.agartha.entity.VrilSteed steed) steed.action(player);
            }
            // The action key: the Climbing Clip first (clip in or out), then bloodletting.
            case BLOODLETTING -> {
                if (dev.agartha.climbing.RopeClip.wearsClip(player)) {
                    dev.agartha.climbing.RopeClip.action(player);
                } else {
                    bloodletting(player);
                }
            }
            default -> { }
        }
    }

    private static void bloodletting(ServerPlayer player) {
        var focus = dev.agartha.registry.AgarthaVrilItems.BONE_FOCUS.get();
        if (!player.getMainHandItem().is(focus) && !player.getOffhandItem().is(focus)) return;
        if (!player.isAlive() || player.getHealth() <= VrilBalance.BLOODLETTING_HEALTH) return;
        VrilData data = Spells.data(player);
        var key = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "bloodletting");
        long now = player.level().getGameTime();
        if (data.corruption() <= 0 || data.cooldownUntil(key) > now) return;
        player.setHealth(player.getHealth() - VrilBalance.BLOODLETTING_HEALTH);
        data.addCorruption(-VrilBalance.BLOODLETTING_CLEANSE);
        data.setCooldownUntil(key, now + VrilBalance.BLOODLETTING_COOLDOWN);
        var level = (net.minecraft.server.level.ServerLevel) player.level();
        // setHealth does not trigger vanilla's damage animation or personal hurt sound.
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundHurtAnimationPacket(player));
        player.swing(player.getMainHandItem().is(focus)
                ? net.minecraft.world.InteractionHand.MAIN_HAND : net.minecraft.world.InteractionHand.OFF_HAND, true);
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(net.minecraft.sounds.SoundEvents.PLAYER_HURT),
                net.minecraft.sounds.SoundSource.PLAYERS, player.getX(), player.getY(), player.getZ(), 1F, 0.75F, level.random.nextLong()));
        level.sendParticles(player, net.minecraft.core.particles.ParticleTypes.DAMAGE_INDICATOR, true,
                player.getX(), player.getEyeY() - 0.2, player.getZ(), 20, 0.35, 0.15, 0.35, 0.05);
        level.sendParticles(player, Spells.particleFor("drain"), true,
                player.getX(), player.getEyeY() - 0.2, player.getZ(), 30, 0.4, 0.2, 0.4, 0.03);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.DAMAGE_INDICATOR,
                player.getX(), player.getY() + 1, player.getZ(), 16, 0.35, 0.4, 0.35, 0.1);
        level.sendParticles(Spells.particleFor("drain"),
                player.getX(), player.getY() + 1, player.getZ(), 24, 0.45, 0.5, 0.45, 0.03);
        level.playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.PLAYER_HURT,
                net.minecraft.sounds.SoundSource.PLAYERS, 0.8F, 0.75F);
        level.playSound(null, player.blockPosition(), AgarthaSounds.cue("spell.blood"),
                net.minecraft.sounds.SoundSource.PLAYERS, 0.8F, 1F);
        Spells.sync(player);
    }

    private static void setGauntlet(ServerPlayer player, int slot) {
        if (slot < 0 || slot >= VrilBalance.GAUNTLET_LOADOUT) return;
        VrilData data = Spells.data(player);
        if (!VrilField.nearLitShrine(player.serverLevel(), player.blockPosition(), VrilBalance.SHRINE_SAVE_RADIUS)) {
            player.displayClientMessage(Component.translatable("message.agartha.spell.save_needs_shrine"), true);
            return;
        }
        // The held focus's prepared spell (a Spiritwood Staff's when none), as the shrine showed it.
        var spell = data.prepared(dev.agartha.item.VrilFocusItem.slotKind(player));
        if (spell.size() > 2 + VrilBalance.GAUNTLET_SLOTS) {
            player.displayClientMessage(Component.translatable("message.agartha.spell.focus_slots", VrilBalance.GAUNTLET_SLOTS), true);
            return;
        }
        String form = spell.isEmpty() ? "" : spell.getFirst().getPath();
        if (form.equals("beam") || form.equals("rune")) {
            player.displayClientMessage(Component.translatable("message.agartha.gauntlet.form"), true);
            return;
        }
        data.setGauntletSpell(slot, spell);
        player.displayClientMessage(Component.translatable(spell.isEmpty()
                ? "message.agartha.gauntlet.cleared" : "message.agartha.gauntlet.set", slot + 1), true);
        Spells.sync(player);
    }

    /** Wayfarer 4: a jump in mid-air, for 2 Vril. The client checked it may and moved already;
     *  the server only takes the Vril and breaks the fall by half, so a late jump is no free landing. */
    private static void doubleJump(ServerPlayer player) {
        VrilData data = Spells.data(player);
        if (data.activeTier(VrilPath.WAYFARER) < 4 || player.onGround()) return;
        if (!player.getAbilities().instabuild) data.spend(VrilBalance.DOUBLE_JUMP_VRIL);
        player.fallDistance *= VrilBalance.DOUBLE_JUMP_FALL;
        Spells.sync(player);
    }

    @Override
    public Type<VrilActionPayload> type() {
        return TYPE;
    }
}
