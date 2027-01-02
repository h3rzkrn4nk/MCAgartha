package dev.agartha.boss;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.Agartha;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The throne cinematic, played when the Hollow King falls (about nine seconds). Everyone in the hall is
 * held still and turned to the throne. The King's last words; his soul-fire drifts up the nave into the
 * empty seat; three bells; the crown and the blade sink out of the dark onto the seat; dust falls and the
 * way out opens. Sneak to stop watching early. Then the regalia wait on the throne
 * ({@link ThroneRegalia}).
 */
public final class ThroneCinematic {
    private static final Identifier HOLD = Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "throne_cinematic");
    /** Ticks: the bells toll at these; the regalia start to sink at the second and land on the third. */
    private static final int BELL_1 = 30, BELL_2 = 80, BELL_3 = 140, END = 180, SINK_HEIGHT = 5;
    private static final List<ThroneCinematic> PLAYING = new ArrayList<>();

    private final HollowThrone.Throne throne;
    private final Vec3 fall;
    private final List<UUID> watchers = new ArrayList<>();
    private final List<Display.ItemDisplay> pieces = new ArrayList<>();
    private int tick;

    private ThroneCinematic(HollowThrone.Throne throne, Vec3 fall) {
        this.throne = throne;
        this.fall = fall;
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.server.ServerStoppingEvent.class, event -> releaseAll());
        // The transient hold ends individually on skip, and never changes game-mode abilities.
        NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player && !PLAYING.isEmpty()
                    && PLAYING.stream().anyMatch(c -> c.throne.level() == player.level()
                            && c.watchers.contains(player.getUUID()))) event.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> {
            if (PLAYING.isEmpty()) return;
            for (ThroneCinematic c : List.copyOf(PLAYING)) {
                if (c.throne.level().getServer() != event.getServer()) continue;
                if (!c.step()) PLAYING.remove(c);
            }
        });
    }

    static boolean playing(HollowThrone.Throne throne) {
        return PLAYING.stream().anyMatch(c -> c.throne.start().equals(throne.start()) && c.throne.level() == throne.level());
    }

    /** Plays for everyone in {@code players}; the King fell at {@code fall}. */
    static void play(HollowThrone.Throne throne, List<ServerPlayer> players, BlockPos fall) {
        ThroneCinematic c = new ThroneCinematic(throne, Vec3.atCenterOf(fall));
        for (ServerPlayer p : players) {
            c.watchers.add(p.getUUID());
            hold(p, true);
            p.lookAt(EntityAnchorArgument.Anchor.EYES, ThroneRegalia.restOf(throne, ThroneSeat.SEAT).add(0, 1, 0));
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.empty()));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("story.agartha.king.last")));
        }
        PLAYING.add(c);
    }

    private static void hold(ServerPlayer p, boolean on) {
        var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        var jump = p.getAttribute(Attributes.JUMP_STRENGTH);
        if (on) {
            AttributeModifier still = new AttributeModifier(HOLD, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            if (speed != null && !speed.hasModifier(HOLD)) speed.addTransientModifier(still);
            if (jump != null && !jump.hasModifier(HOLD)) jump.addTransientModifier(still);
        } else {
            if (speed != null) speed.removeModifier(HOLD);
            if (jump != null) jump.removeModifier(HOLD);
        }
    }

    private List<ServerPlayer> watching() {
        List<ServerPlayer> out = new ArrayList<>();
        for (UUID id : watchers) {
            ServerPlayer p = throne.level().getServer().getPlayerList().getPlayer(id);
            if (p != null && p.level() == throne.level()) out.add(p);
        }
        return out;
    }

    /** One tick; false when it is over. */
    private boolean step() {
        ServerLevel level = throne.level();
        Vec3 seat = ThroneRegalia.restOf(throne, ThroneSeat.SEAT);
        // Sneaking stops watching (for that player only).
        for (ServerPlayer p : watching()) {
            if (p.isShiftKeyDown() && tick > 10) {
                hold(p, false);
                watchers.remove(p.getUUID());
                p.connection.send(new ClientboundSetTitleTextPacket(Component.empty()));
            }
        }
        // The King's soul-fire drifts up the nave into the seat.
        if (tick < BELL_3) {
            double t = Math.min(1, tick / (double) BELL_2);
            Vec3 at = fall.lerp(seat.add(0, 1, 0), t).add(0, Math.sin(t * Math.PI) * 2, 0);
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, true, true, at.x, at.y, at.z, 6, 0.25, 0.25, 0.25, 0.01);
            if (tick % 4 == 0) level.sendParticles(ParticleTypes.SOUL, true, true, at.x, at.y, at.z, 1, 0.2, 0.2, 0.2, 0.01);
        }
        if (tick == BELL_1 || tick == BELL_2 || tick == BELL_3) {
            level.playSound(null, seat.x, seat.y, seat.z, AgarthaSounds.cue("block.hollow_throne.bell"), SoundSource.BLOCKS, 3F, 0.9F + tick / 2400F);
            for (int x : new int[]{10, 18}) {
                Vec3 l = Vec3.atCenterOf(throne.at(new BlockPos(x, 4, 6)));
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, true, true, l.x, l.y + 0.6, l.z, 25, 0.2, 0.6, 0.2, 0.04);
            }
        }
        // The crown and the blade sink out of the dark onto the seat.
        if (tick == BELL_2) {
            for (boolean crown : new boolean[] {true, false}) {
                Vec3 rest = ThroneRegalia.restOf(throne, crown ? ThroneRegalia.CROWN_REST : ThroneRegalia.BLADE_REST);
                Display.ItemDisplay piece = ThroneRegalia.piece(throne, crown, rest.add(0, SINK_HEIGHT, 0));
                level.addFreshEntity(piece);
                pieces.add(piece);
            }
            level.playSound(null, seat.x, seat.y, seat.z, AgarthaSounds.cue("block.hollow_throne.souls"), SoundSource.BLOCKS, 2F, 1F);
        }
        if (tick > BELL_2 && tick <= BELL_3) {
            double t = (tick - BELL_2) / (double) (BELL_3 - BELL_2);
            double drop = SINK_HEIGHT * (1 - t) * (1 - t); // slowing as they settle
            for (int i = 0; i < pieces.size(); i++) {
                Display.ItemDisplay piece = pieces.get(i);
                Vec3 rest = ThroneRegalia.restOf(throne, i == 0 ? ThroneRegalia.CROWN_REST : ThroneRegalia.BLADE_REST);
                piece.teleportTo(rest.x, rest.y + drop, rest.z);
                level.sendParticles(ParticleTypes.SMOKE, piece.getX(), piece.getY() + 0.3, piece.getZ(), 2, 0.1, 0.1, 0.1, 0.0);
            }
        }
        if (tick == BELL_3) {
            // Dust falls from the vault; the way out opens.
            Vec3 hall = Vec3.atCenterOf(throne.centre());
            level.sendParticles(ParticleTypes.ASH, true, true, hall.x, hall.y + 12, hall.z, 400, 9, 4, 9, 0.0);
            level.sendParticles(ParticleTypes.WHITE_ASH, true, true, seat.x, seat.y + 6, seat.z, 120, 3, 2, 3, 0.0);
            level.playSound(null, seat.x, seat.y, seat.z, AgarthaSounds.cue("block.hollow_throne.quake"), SoundSource.BLOCKS, 2F, 1F);
            HollowThrone.openWay(throne);
            for (ServerPlayer p : watching()) {
                p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 50, 20));
                p.connection.send(new ClientboundSetTitleTextPacket(Component.empty()));
                p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("story.agartha.king.empty")));
            }
        }
        if (++tick < END) return true;
        // Over: everyone moves again, and the regalia wait on the throne.
        for (UUID id : watchers) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
            if (p != null) hold(p, false);
        }
        // The sunk pieces are the resting regalia now; anything missing is put back.
        ThroneRegalia.ensure(throne);
        for (ServerPlayer p : level.players()) {
            if (!throne.box().inflatedBy(8).isInside(p.blockPosition())) continue;
            p.sendSystemMessage(Component.translatable("message.agartha.hollow_king.won"));
            if (HollowThrone.inheritsRegalia(dev.agartha.vril.Spells.data(p)) && !p.entityTags().contains(ThroneRegalia.CLAIMED)) {
                p.sendSystemMessage(Component.translatable("message.agartha.hollow_king.regalia"));
            }
        }
        return false;
    }

    /** Anyone still held when the server stops is let go (the hold is never saved, so a restart frees them too). */
    static void releaseAll() {
        for (ThroneCinematic c : PLAYING) for (ServerPlayer p : c.watching()) hold(p, false);
        PLAYING.clear();
    }
}
