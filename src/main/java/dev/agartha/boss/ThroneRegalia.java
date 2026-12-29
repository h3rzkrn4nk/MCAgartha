package dev.agartha.boss;

import dev.agartha.registry.AgarthaSounds;
import com.mojang.math.Axis;
import com.mojang.math.Transformation;
import com.mojang.serialization.Codec;
import dev.agartha.Agartha;
import dev.agartha.registry.AgarthaItems;
import dev.agartha.vril.Spells;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jetbrains.annotations.Nullable;

/**
 * The Hollow regalia after the King falls: the Hollow Crown and the King's Executioner rest on the empty
 * throne instead of dropping to the floor. Taking them up is a choice, made at the throne:
 * <ul>
 *   <li>use them to look closer (what taking them means);</li>
 *   <li>sneak and use them to take them up: the player becomes the Hollow's heir (tag {@link #CLAIMED}),
 *       and Hollow dialogue speaks to them as such;</li>
 *   <li>strike them to leave them for good (tag {@link #REFUSED}).</li>
 * </ul>
 * Only a player with an awakened Hollow Path can lift them. A throne's regalia go with the first who takes
 * them; others are left resting until then, saved with the world ({@link State}).
 */
public final class ThroneRegalia {
    public static final String CLAIMED = "agartha_regalia_claimed", REFUSED = "agartha_regalia_refused";
    static final String TAG = "agartha_regalia";
    /** Where each rests, in the throne room's local blocks: the crown at the seat's left end, the blade at its right. */
    static final BlockPos CROWN_REST = new BlockPos(12, 6, 7), BLADE_REST = new BlockPos(16, 6, 7);
    /** How close to a resting piece a click must land to be a click on it. */
    private static final double TOUCH = 0.9;

    private ThroneRegalia() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, ThroneRegalia::onUse);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, ThroneRegalia::onStrike);
    }

    // ---- Saved per throne ----

    /** Thrones whose regalia are offered (resting on the seat) or already taken. */
    static final class State extends SavedData {
        static final Codec<State> CODEC =
                Codec.unboundedMap(Codec.STRING, Codec.STRING).xmap(State::new, s -> s.thrones).fieldOf("thrones").codec();
        static final SavedData.Factory<State> FACTORY = new SavedData.Factory<>(State::new,
                (tag, registries) -> CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag).result().orElseGet(State::new),
                DataFixTypes.LEVEL);
        private final Map<String, String> thrones;

        State() {
            this(Map.of());
        }

        State(Map<String, String> thrones) {
            this.thrones = new HashMap<>(thrones);
        }

        @Override
        public net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
            CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, this).result()
                    .ifPresent(encoded -> tag.merge((net.minecraft.nbt.CompoundTag) encoded));
            return tag;
        }

        static State of(ServerLevel level) {
            return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, "agartha_hollow_regalia");
        }

        static String key(HollowThrone.Throne throne) {
            return throne.level().dimension().location() + "|" + throne.start().toLong();
        }

        String get(HollowThrone.Throne throne) {
            return thrones.getOrDefault(key(throne), "");
        }

        void set(HollowThrone.Throne throne, String value) {
            thrones.put(key(throne), value);
            setDirty();
        }
    }

    static boolean offered(HollowThrone.Throne throne) {
        return State.of(throne.level()).get(throne).equals("offered");
    }

    /** The King has fallen: the regalia are this throne's to offer. With {@code rest}, they appear at once. */
    static void offer(HollowThrone.Throne throne, boolean rest) {
        State state = State.of(throne.level());
        if (state.get(throne).equals("claimed")) return;
        state.set(throne, "offered");
        if (rest) ensure(throne);
    }

    /** As before the King fell: nothing offered, nothing resting (the reset command, validation). */
    static void reset(HollowThrone.Throne throne) {
        State.of(throne.level()).set(throne, "");
        resting(throne).forEach(Display::discard);
    }

    // ---- On the throne ----

    static Vec3 restOf(HollowThrone.Throne throne, BlockPos local) {
        return Vec3.atBottomCenterOf(throne.at(local));
    }

    private static float facing(HollowThrone.Throne throne) {
        BlockPos seat = throne.at(ThroneSeat.SEAT), nave = throne.at(ThroneSeat.NAVE);
        return (float) Math.toDegrees(Math.atan2(-(nave.getX() - seat.getX()), nave.getZ() - seat.getZ()));
    }

    /** A resting piece: the crown upright facing the nave, the blade laid flat across the seat. */
    static Display.ItemDisplay piece(HollowThrone.Throne throne, boolean crown, Vec3 at) {
        ServerLevel level = throne.level();
        Display.ItemDisplay display = new Display.ItemDisplay(EntityType.ITEM_DISPLAY, level);
        display.setItemStack(new ItemStack(crown ? AgarthaItems.HOLLOW_CROWN.get() : AgarthaItems.KINGS_EXECUTIONER.get()));
        display.setItemTransform(ItemDisplayContext.FIXED);
        Quaternionf rotation = crown ? new Quaternionf() : Axis.XP.rotationDegrees(90).mul(Axis.ZP.rotationDegrees(45));
        Vector3f lift = new Vector3f(0, crown ? 0.3F : 0.04F, 0);
        float scale = crown ? 0.7F : 1.2F;
        display.setTransformation(new Transformation(lift, rotation, new Vector3f(scale, scale, scale), null));
        display.setPosRotInterpolationDuration(3);
        display.moveTo(at.x, at.y, at.z, facing(throne), 0);
        display.addTag(TAG);
        display.addTag(crown ? TAG + "_crown" : TAG + "_blade");
        return display;
    }

    static List<Display.ItemDisplay> resting(HollowThrone.Throne throne) {
        return throne.level().getEntitiesOfClass(Display.ItemDisplay.class, AABB.of(throne.box()).inflate(1),
                d -> d.getTags().contains(TAG));
    }

    /**
     * Keeps a won throne's regalia where they should be: resting on the seat while offered (put back if
     * lost), gone once taken. The cinematic places them itself; this only runs when none is playing.
     */
    static void ensure(HollowThrone.Throne throne) {
        if (ThroneCinematic.playing(throne)) return;
        List<Display.ItemDisplay> pieces = resting(throne);
        if (!offered(throne)) {
            pieces.forEach(Display::discard);
            return;
        }
        boolean crown = pieces.stream().anyMatch(d -> d.getTags().contains(TAG + "_crown"));
        boolean blade = pieces.stream().anyMatch(d -> d.getTags().contains(TAG + "_blade"));
        if (!crown) throne.level().addFreshEntity(piece(throne, true, restOf(throne, CROWN_REST)));
        if (!blade) throne.level().addFreshEntity(piece(throne, false, restOf(throne, BLADE_REST)));
    }

    // ---- The choice ----

    private static HollowThrone.@Nullable Throne touched(ServerPlayer player, BlockPos pos, Vec3 hit) {
        HollowThrone.Throne throne = HollowThrone.throneAround(player.serverLevel(), pos).orElse(null);
        if (throne == null || !HollowThrone.won(throne) || !offered(throne) || ThroneCinematic.playing(throne)) return null;
        for (BlockPos rest : List.of(CROWN_REST, BLADE_REST)) {
            if (hit.distanceTo(restOf(throne, rest).add(0, 0.3, 0)) <= TOUCH) return throne;
        }
        return null;
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()) return;
        HollowThrone.Throne throne = touched(player, event.getPos(), event.getHitVec().getLocation());
        if (throne == null) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) return;
        if (player.getTags().contains(CLAIMED)) {
            player.displayClientMessage(Component.translatable("message.agartha.regalia.already_heir"), true);
        } else if (player.getTags().contains(REFUSED)) {
            player.displayClientMessage(Component.translatable("message.agartha.regalia.left"), true);
        } else if (!HollowThrone.inheritsRegalia(Spells.data(player))) {
            player.sendSystemMessage(Component.translatable("message.agartha.regalia.unworthy"));
        } else if (player.isShiftKeyDown()) {
            claim(throne, player);
        } else {
            player.sendSystemMessage(Component.translatable("message.agartha.regalia.look"));
        }
    }

    /** Striking the regalia leaves them for good. */
    private static void onStrike(PlayerInteractEvent.LeftClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()
                || event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START) return;
        Vec3 eye = player.getEyePosition();
        var hit = player.level().clip(new net.minecraft.world.level.ClipContext(eye,
                eye.add(player.getLookAngle().scale(player.blockInteractionRange())),
                net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, player));
        HollowThrone.Throne throne = touched(player, event.getPos(), hit.getLocation());
        if (throne == null) return;
        event.setCanceled(true);
        if (player.getTags().contains(CLAIMED) || player.getTags().contains(REFUSED)) return;
        player.addTag(REFUSED);
        player.sendSystemMessage(Component.translatable("message.agartha.regalia.refused"));
        Vec3 at = restOf(throne, CROWN_REST);
        throne.level().playSound(null, at.x, at.y, at.z, AgarthaSounds.cue("block.hollow_throne.refuse"), SoundSource.BLOCKS, 0.8F, 1F);
    }

    /** {@code player} takes up the crown and the blade: they are the Hollow's heir now. */
    static void claim(HollowThrone.Throne throne, ServerPlayer player) {
        ServerLevel level = throne.level();
        State.of(level).set(throne, "claimed");
        resting(throne).forEach(Display::discard);
        player.addTag(CLAIMED);
        player.getInventory().placeItemBackInInventory(new ItemStack(AgarthaItems.HOLLOW_CROWN.get()));
        player.getInventory().placeItemBackInInventory(new ItemStack(AgarthaItems.KINGS_EXECUTIONER.get()));
        Vec3 at = restOf(throne, ThroneSeat.SEAT);
        level.playSound(null, at.x, at.y, at.z, AgarthaSounds.cue("block.hollow_throne.bell"), SoundSource.BLOCKS, 1.2F, 1F);
        level.playSound(null, at.x, at.y, at.z, AgarthaSounds.cue("block.hollow_throne.souls"), SoundSource.BLOCKS, 1.5F, 1F);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y + 0.5, at.z, 60, 1.6, 0.6, 0.6, 0.02);
        level.sendParticles(ParticleTypes.SOUL, at.x, at.y + 1.5, at.z, 30, 3, 2, 3, 0.02);
        player.sendSystemMessage(Component.translatable("message.agartha.regalia.claimed"));
        // Everyone in the hall hears it.
        for (ServerPlayer other : level.players()) {
            if (other != player && throne.box().inflatedBy(8).isInside(other.blockPosition())) {
                other.sendSystemMessage(Component.translatable("message.agartha.regalia.claimed_other", player.getDisplayName()));
            }
        }
    }
}
