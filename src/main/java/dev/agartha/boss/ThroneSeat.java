package dev.agartha.boss;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.quest.QuestEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Sitting on the Hollow Throne once its King has fallen: use the seat with an empty hand. The player
 * rides an invisible seat that vanishes when they stand up (sneak). Sitting earns "Reject Modernity".
 */
public final class ThroneSeat {
    public static final String TAG = "agartha_throne_seat";
    /** The seat, in the throne room's local blocks: where the King's feet rest. */
    static final BlockPos SEAT = new BlockPos(14, 6, 7), NAVE = new BlockPos(14, 6, 20);
    /** How far from the seat block a click still counts as the throne (its arms and back included). */
    static final double REACH = 2.3;
    /** The seat entity sits this far below the seat's top, so the rider's legs rest on it. */
    static final double SINK = 0.4;

    private ThroneSeat() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(ThroneSeat::onUse);
        NeoForge.EVENT_BUS.addListener(ThroneSeat::onMount);
        // A seat saved with the chunk (the server stopped mid-sit) is never loaded back.
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class, e -> {
            if (e.loadedFromDisk() && e.getEntity().entityTags().contains(TAG)) e.setCanceled(true);
        });
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator() || player.isShiftKeyDown()
                || player.isPassenger() || event.getHand() != InteractionHand.MAIN_HAND
                || !player.getMainHandItem().isEmpty()) return;
        ServerLevel level = player.level();
        HollowThrone.Throne throne = HollowThrone.throneAround(level, event.getPos()).orElse(null);
        if (throne == null || !event.getPos().closerThan(throne.at(SEAT.below()), REACH)) return;
        if (!HollowThrone.won(throne)) return; // the King is still on it
        BlockPos seat = throne.at(SEAT), nave = throne.at(NAVE);
        float yaw = (float) Math.toDegrees(Math.atan2(-(nave.getX() - seat.getX()), nave.getZ() - seat.getZ()));
        Display.ItemDisplay chair = new Display.ItemDisplay(EntityType.ITEM_DISPLAY, level);
        chair.snapTo(seat.getX() + .5, seat.getY() - SINK, seat.getZ() + .5, yaw, 0);
        chair.addTag(TAG);
        level.addFreshEntity(chair);
        if (!player.startRiding(chair, true, true)) {
            chair.discard();
            return;
        }
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        level.playSound(null, seat, AgarthaSounds.cue("block.hollow_throne.bell"), SoundSource.BLOCKS, .6F, 1F);
        QuestEvents.fire(player, QuestEvents.THRONE_SAT);
        event.setCancellationResult(InteractionResult.SUCCESS_SERVER);
        event.setCanceled(true);
    }

    /** Standing up removes the seat. */
    private static void onMount(EntityMountEvent event) {
        Entity seat = event.getEntityBeingMounted();
        if (event.isDismounting() && seat != null && seat.entityTags().contains(TAG) && !seat.level().isClientSide()) {
            ((ServerLevel) seat.level()).getServer().execute(seat::discard);
        }
    }

    /** Seats left empty (a crash, a teleport) go when anyone next passes the hall. */
    static void sweep(HollowThrone.Throne throne) {
        for (Entity e : throne.level().getEntitiesOfClass(Display.ItemDisplay.class,
                net.minecraft.world.phys.AABB.of(throne.box()).inflate(1), d -> d.entityTags().contains(TAG))) {
            if (!e.isVehicle()) e.discard();
        }
    }
}
