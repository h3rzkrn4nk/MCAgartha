package dev.agartha.crossing;

import com.mojang.datafixers.util.Pair;
import dev.agartha.Agartha;
import dev.agartha.config.AgarthaConfig;
import dev.agartha.network.AgarthaNetwork;
import dev.agartha.network.CrossingStartedPayload;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.registry.MawSkyViewBlock;
import dev.agartha.world.PolarMawFeature;
import dev.agartha.world.WorldgenProfiler;
import dev.agartha.world.WorldgenWarmup;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.PrimaryLevelData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.common.NeoForge;

public final class AgarthaCrossing {
    private static final ResourceKey<Level> AGARTHA_LEVEL = ResourceKey.create(
            Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "agartha")
    );
    private static final ResourceKey<Biome> FROSTSPIRE = ResourceKey.create(
            Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "frostspire_ranges")
    );
    private static final int FIRST_CROSSING_TICKS = 280;
    private static final int REPEAT_CROSSING_TICKS = 120;
    private static final int RETURN_CROSSING_TICKS = 100;
    private static final int WARMUP_RADIUS = 2;
    private static final int WARMUP_REGION_CHUNKS = (WARMUP_RADIUS * 2 + 1) * (WARMUP_RADIUS * 2 + 1);
    private static final int MAW_PRE_TRANSFER_TURN_TICKS = 48;
    private static final int MAW_POST_TRANSFER_LOCK_TICKS = 18;
    private static final int MAW_FALL_DECELERATION_TICKS = 24;
    private static final double MAW_MAX_FALL_SPEED = 0.6;
    private static final double MAW_DESCENT_SPEED = 0.22;
    private static final double MAW_FLOOR_MARGIN = 0.1;
    private static final double MAW_PLATFORM_TOP_OFFSET = PolarMawFeature.RETURN_PLATFORM_TOP_OFFSET;
    private static final double OVERWORLD_MAW_TRIGGER_OFFSET = MAW_PLATFORM_TOP_OFFSET - 3.0;
    private static final double AGARTHA_MAW_TRIGGER_OFFSET = MAW_PLATFORM_TOP_OFFSET - 6.0;
    /** Height above the world floor where a Maw crossing starts: two blocks below the top of
     *  the return platform. */
    private static final double MAW_CROSSING_START = MAW_PLATFORM_TOP_OFFSET - 2.0;
    private static final Map<ServerLevel, BlockPos> MAW_CACHE = new WeakHashMap<>();
    /** Players held just under the seam while the far side of a mined Crustglass hole loads. */
    private static final Map<UUID, CrustHold> CRUST_HOLDS = new java.util.concurrent.ConcurrentHashMap<>();
    /** A Crustglass hole leads to an open cave near the same X and Z in the other dimension:
     *  searched within this many blocks, from this many to that many blocks above its floor. */
    private static final int CAVE_SEARCH_RADIUS = 32, CAVE_MIN_ABOVE_FLOOR = 4, CAVE_MAX_ABOVE_FLOOR = 56;

    private record CrustHold(Vec3 position, boolean originalNoGravity) {
    }

    private AgarthaCrossing() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(AgarthaNetwork::registerPayloads);
        NeoForge.EVENT_BUS.addListener(AgarthaCrossing::onPlayerTickPre);
        NeoForge.EVENT_BUS.addListener(AgarthaCrossing::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(AgarthaCrossing::onFall);
        NeoForge.EVENT_BUS.addListener(AgarthaCrossing::onItemUse);
        NeoForge.EVENT_BUS.addListener(AgarthaCrossing::onDebugBlockUse);
        NeoForge.EVENT_BUS.addListener(AgarthaCrossing::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(AgarthaCrossing::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(AgarthaCrossing::onPlayerRespawn);
        NeoForge.EVENT_BUS.addListener(AgarthaCrossing::onEntityTick);
    }

    /** Items falling through a Maw, held in place while their destination loads. */
    private static final Set<UUID> FALLING_ITEMS = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** Items dropped into a Maw fall through it like a player and land on the opposite return
     *  platform: the Agartha hub Maw from the Overworld, the thrower's own Maw on the way back. */
    private static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof ItemEntity item) || item.isRemoved()
                || !(item.level() instanceof ServerLevel level) || FALLING_ITEMS.contains(item.getUUID())) {
            return;
        }
        boolean overworld = level.dimension().equals(Level.OVERWORLD);
        if (!overworld && !level.dimension().equals(AGARTHA_LEVEL)) {
            return;
        }
        double minY = level.getMinBuildHeight();
        if (item.getY() > minY + MAW_CROSSING_START || item.getY() < minY - 32) {
            return;
        }
        if (item.isNoGravity() && isSeamOpening(level, item.blockPosition())) {
            // Held when the server stopped mid-transfer: let it fall again.
            item.setNoGravity(false);
            return;
        }
        if (item.onGround() || item.getDeltaMovement().y >= 0.0 || !isSeamOpening(level, item.blockPosition())) {
            return;
        }
        ServerLevel target = level.getServer().getLevel(overworld ? AGARTHA_LEVEL : Level.OVERWORLD);
        if (target == null) {
            return;
        }
        BlockPos returnPoint = overworld ? null : itemReturnPoint(item, target);
        BlockPos region;
        try {
            region = overworld ? findAgarthaMaw(target) : returnPoint != null ? returnPoint
                    : ((PrimaryLevelData) target.getServer().getWorldData()).getSpawnPos();
        } catch (RuntimeException error) {
            Agartha.LOGGER.error("Failed to find the Maw destination of a falling item", error);
            return;
        }
        UUID id = item.getUUID();
        FALLING_ITEMS.add(id);
        item.setNoGravity(true);
        item.setDeltaMovement(Vec3.ZERO);
        WorldgenWarmup.warmRegion(target, region, WARMUP_RADIUS, "maw_item_region")
                .whenComplete((ignored, error) -> target.getServer().execute(() -> {
                    FALLING_ITEMS.remove(id);
                    if (item.isRemoved()) return;
                    item.setNoGravity(false);
                    if (error != null) return;
                    try {
                        BlockPos landing = overworld ? prepareAgarthaMaw(target)
                                : returnPoint != null
                                        ? PolarMawFeature.ensureReturnPlatform(target, returnPoint.getX(), returnPoint.getZ())
                                                .orElseGet(() -> findSafeSurface(target, returnPoint))
                                        : findSafeSurface(target, region);
                        if (landing == null) return;
                        item.setDeltaMovement(Vec3.ZERO);
                        item.resetFallDistance();
                        item.teleportTo(target, landing.getX() + 0.5, landing.getY(), landing.getZ() + 0.5,
                                Set.of(), item.getYRot(), 0.0F);
                    } catch (RuntimeException failure) {
                        Agartha.LOGGER.error("Failed to move an item through the Maw", failure);
                    }
                }));
    }

    /** The Overworld Maw of an item's thrower, if they came down through one. */
    private static BlockPos itemReturnPoint(ItemEntity item, ServerLevel overworld) {
        if (!(item.getOwner() instanceof ServerPlayer thrower)) return null;
        CrossingAttachment data = thrower.getExistingData(AgarthaAttachments.CROSSING).orElse(null);
        if (data == null || !data.hasReturnPoint() || !data.returnToMawPlatform()
                || overworld != resolveReturnLevel(thrower, data)) return null;
        return BlockPos.containing(data.returnX(), data.returnY(), data.returnZ());
    }

    private static void sendCancel(ServerPlayer player, CrossingAttachment data) {
        PacketDistributor.sendToPlayer(player, CrossingStartedPayload.cancel(data.currentSession()));
    }

    private static WorldgenWarmup.ProgressListener progressListener(ServerPlayer player, int session, String message) {
        return (completed, total, chunks) -> {
            int percent = total == 0 ? 0 : (int) (completed * 100L / total);
            player.sendSystemMessage(Component.literal(message + percent + "%"), true);
            PacketDistributor.sendToPlayer(
                    player,
                    CrossingStartedPayload.progress(session, percent, total, chunks)
            );
        };
    }

    private static void onPlayerTickPre(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || (!player.serverLevel().dimension().equals(Level.OVERWORLD)
                        && !player.serverLevel().dimension().equals(AGARTHA_LEVEL))) {
            return;
        }

        CrossingAttachment crossing = player.getExistingData(AgarthaAttachments.CROSSING).orElse(null);
        if (crossing != null && crossing.mawCrossingActive()) {
            suppressMawJumpAndSneak(player);
        }
        if ((crossing != null && crossing.transitionTicks() > 0)
                || player.onGround()
                || isStandingOnReturnPlatform(player, player.serverLevel())) {
            return;
        }

        Vec3 velocity = player.getDeltaMovement();
        double minY = player.serverLevel().getMinBuildHeight();
        double y = player.getY();
        double fogBottom = minY + MAW_CROSSING_START;
        boolean enteringFogBand = y > fogBottom && y + velocity.y <= fogBottom;
        boolean alreadyPastSeam = y <= minY;
        if (!alreadyPastSeam
                && (velocity.y >= 0.0
                        || (y > fogBottom && !enteringFogBand))) {
            return;
        }
        if (isSeamOpening(player.serverLevel(), player.blockPosition()) && !hasReturnPlatformBelow(player)) {
            startMawCrossing(player);
        }
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        CrustHold hold = CRUST_HOLDS.get(player.getUUID());
        if (hold != null) {
            // Under a mined Crustglass hole while the other side loads: stay put.
            player.setNoGravity(true);
            player.setDeltaMovement(Vec3.ZERO);
            player.setPos(hold.position());
            player.resetFallDistance();
            return;
        }
        CrossingAttachment data = player.getExistingData(AgarthaAttachments.CROSSING).orElse(null);
        if (data != null && data.pendingCrossDimensionTransfer() && data.transitionTicks() == 0) {
            // Destination warmup is asynchronous. Hold at the flip plane until its
            // terminal callback; do not fall or retrigger while waiting.
            player.setNoGravity(true);
            player.setDeltaMovement(Vec3.ZERO);
            player.resetFallDistance();
            return;
        }
        if (data != null && data.pendingCrossDimensionTransfer() && data.transitionTicks() > 0) {
            if (data.mawDescentActive()) {
                tickMawDescent(player, data);
                return;
            }
            int elapsed = data.transitionDurationTicks() - data.transitionTicks();
            double decelerationProgress = Math.clamp((double) elapsed / MAW_FALL_DECELERATION_TICKS, 0.0, 1.0);
            double easedDeceleration =
                    decelerationProgress * decelerationProgress * (3.0 - 2.0 * decelerationProgress);
            double verticalSpeed = -data.mawInitialFallSpeed() * (1.0 - easedDeceleration);
            player.setNoGravity(true);
            Vec3 velocity = player.getDeltaMovement();
            player.setDeltaMovement(velocity.x, verticalSpeed, velocity.z);
            data.tickTransition();
            if (data.transitionTicks() == 0) {
                completePendingTransfer(player, data);
            }
            return;
        }
        if (data != null && data.transitionTicks() > 0) {
            if (data.mawCrossingActive()) {
                player.setNoGravity(true);
                Vec3 velocity = player.getDeltaMovement();
                player.setDeltaMovement(velocity.x, 0.0, velocity.z);
                data.tickTransition();
                if (data.transitionTicks() == 0) {
                    player.setNoGravity(data.originalNoGravity());
                    data.clearMawCrossing();
                }
                return;
            }

            int elapsed = data.transitionDurationTicks() - data.transitionTicks();
            int floatStart = data.transitionDurationTicks() > 200 ? 60 : 20;
            int floatEnd = data.transitionDurationTicks() > 200 ? 160 : 60;
            player.setNoGravity(data.originalNoGravity() || (elapsed >= floatStart && elapsed < floatEnd));
            data.tickTransition();
            if (data.transitionTicks() == 0) {
                player.setNoGravity(data.originalNoGravity());
            }
            return;
        }

        if ((player.serverLevel().dimension().equals(Level.OVERWORLD)
                        || player.serverLevel().dimension().equals(AGARTHA_LEVEL))
                && player.getY() > player.serverLevel().getMinBuildHeight()
                && player.getY() < player.serverLevel().getMaxBuildHeight() - 1
                && isSeamOpening(player.serverLevel(), player.blockPosition())) {
            double minY = player.serverLevel().getMinBuildHeight();
            if (player.getY() <= minY + MAW_CROSSING_START) {
                if (!player.onGround()
                        && player.getY() > minY
                        && player.getDeltaMovement().y < 0.0
                        && !isStandingOnReturnPlatform(player, player.serverLevel())
                        && !hasReturnPlatformBelow(player)) {
                    startMawCrossing(player);
                    return;
                }
            }
            return;
        }

        BlockPos seamPosition = crossingPlanePosition(player);
        if (seamPosition == null) {
            return;
        }
        if (!isSeamOpening(player.serverLevel(), seamPosition)) {
            // Not a Maw: a hole mined through the Crustglass floor leads to a cave on the other side.
            if (!player.isSpectator()
                    && (player.serverLevel().dimension().equals(Level.OVERWORLD) || player.serverLevel().dimension().equals(AGARTHA_LEVEL))
                    && isCrustHole(player.serverLevel(), seamPosition)) {
                crossThroughCrust(player, player.getData(AgarthaAttachments.CROSSING));
            }
            return;
        }
        if (player.serverLevel().dimension().equals(AGARTHA_LEVEL)) {
            returnToEntry(player, player.getData(AgarthaAttachments.CROSSING), true);
        } else if (player.serverLevel().dimension().equals(Level.OVERWORLD)) {
            enterAgartha(player, player.getData(AgarthaAttachments.CROSSING), true);
        }
    }

    private static void onFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        boolean crossing = player.getExistingData(AgarthaAttachments.CROSSING)
                .map(data -> data.transitionTicks() > 0 || data.mawCrossingActive())
                .orElse(false);
        boolean mawTriggerLayer = player.level() instanceof ServerLevel level
                && player.getY() <= level.getMinBuildHeight() + mawTriggerLayerOffset(level)
                && isSeamOpening(level, player.blockPosition());
        if (crossing || mawTriggerLayer) {
            event.setCanceled(true);
        }
    }

    private static void startMawCrossing(ServerPlayer player) {
        CrossingAttachment crossing = player.getData(AgarthaAttachments.CROSSING);
        if (player.serverLevel().dimension().equals(AGARTHA_LEVEL)) {
            returnToEntry(player, crossing, true);
        } else if (player.serverLevel().dimension().equals(Level.OVERWORLD)) {
            enterAgartha(player, crossing, true);
        }
    }

    private static void tickMawDescent(ServerPlayer player, CrossingAttachment data) {
        if (player.onGround() && isStandingOnReturnPlatform(player, player.serverLevel())) {
            // A player can drift onto the pad after entering the fog band.
            sendCancel(player, data);
            player.setNoGravity(data.originalNoGravity());
            player.resetFallDistance();
            data.clearTransition();
            return;
        }
        ServerLevel level = player.serverLevel();
        double floorY = mawFlipLevelY(level);
        if (player.getY() <= floorY) {
            player.setPos(player.getX(), floorY, player.getZ());
            Vec3 velocity = player.getDeltaMovement();
            player.setDeltaMovement(velocity.x, 0.0, velocity.z);
            player.resetFallDistance();
            beginMawFlip(player, data);
            return;
        }

        player.setNoGravity(true);
        Vec3 velocity = player.getDeltaMovement();
        player.setDeltaMovement(velocity.x, -MAW_DESCENT_SPEED, velocity.z);
        data.tickTransition();
        if (data.transitionTicks() == 0) {
            int remainingTicks = Math.max(
                    1,
                    (int) Math.ceil((player.getY() - floorY) / MAW_DESCENT_SPEED)
            );
            data.setTransition(
                    remainingTicks,
                    player.getX(),
                    player.getY(),
                    player.getZ(),
                    player.getYRot(),
                    player.getXRot(),
                    data.originalNoGravity()
            );
        }
    }

    private static void beginMawFlip(ServerPlayer player, CrossingAttachment data) {
        boolean returning = data.pendingTransferReturning();
        boolean firstCrossing = !data.hasCrossed() && !returning;
        double floorY = mawFlipLevelY(player.serverLevel());

        data.setMawDescentActive(false);
        data.setTransition(
                MAW_PRE_TRANSFER_TURN_TICKS,
                player.getX(),
                floorY,
                player.getZ(),
                player.getYRot(),
                player.getXRot(),
                data.originalNoGravity()
        );
        data.setMawCrossing(MAW_POST_TRANSFER_LOCK_TICKS, 0.0);
        PacketDistributor.sendToPlayer(
                player,
                CrossingStartedPayload.start(
                        data.currentSession(),
                        CrossingStartedPayload.PHASE_MAW_TURN,
                        MAW_PRE_TRANSFER_TURN_TICKS,
                        firstCrossing,
                        returning,
                        true,
                        0.0F,
                        data.originalNoGravity(),
                        data.pendingTargetDimension()
                )
        );
    }

    private static boolean isStandingOnReturnPlatform(Player player, ServerLevel level) {
        BlockPos supportPos = BlockPos.containing(player.getX(), player.getY() - 0.05, player.getZ());
        BlockState state = level.getBlockState(supportPos);
        return state.is(AgarthaBlocks.SEAM_RING_RIM) && state.getValue(AgarthaBlocks.SEAM_RING_RIM_IS_PAD);
    }

    private static boolean hasReturnPlatformBelow(ServerPlayer player) {
        int padY = player.serverLevel().getMinBuildHeight() + PolarMawFeature.RETURN_PLATFORM_BLOCK_OFFSET;
        if (player.getY() < padY + 1) return false;
        // Starting above the fog must not capture a player who is about to land
        // on the return pad. Include the whole footprint at the pad's edge.
        var box = player.getBoundingBox();
        for (int x = (int) Math.floor(box.minX); x <= (int) Math.floor(box.maxX); x++) {
            for (int z = (int) Math.floor(box.minZ); z <= (int) Math.floor(box.maxZ); z++) {
                BlockState state = player.serverLevel().getBlockState(new BlockPos(x, padY, z));
                if (state.is(AgarthaBlocks.SEAM_RING_RIM) && state.getValue(AgarthaBlocks.SEAM_RING_RIM_IS_PAD)) return true;
            }
        }
        return false;
    }

    private static double mawTriggerLayerOffset(Level level) {
        return level.dimension().equals(AGARTHA_LEVEL)
                ? AGARTHA_MAW_TRIGGER_OFFSET
                : OVERWORLD_MAW_TRIGGER_OFFSET;
    }

    private static double mawFlipLevelY(Level level) {
        return level.getMinBuildHeight() + PolarMawFeature.FLIP_LEVEL_BLOCK_OFFSET + MAW_FLOOR_MARGIN;
    }

    private static void suppressMawJumpAndSneak(ServerPlayer player) {
        player.setShiftKeyDown(false);
    }

    private static void onItemUse(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        var item = event.getItemStack().getItem();
        if (item != AgarthaBlocks.TURNING_SIGIL.get() && item != AgarthaBlocks.RISING_STAIR.get()) {
            return;
        }
        // The Turning Sigil only turns inside a ritual circle: lit candles around the one who holds it.
        if (item == AgarthaBlocks.TURNING_SIGIL.get() && !player.getAbilities().instabuild
                && dev.agartha.vril.OfferingBowlBlockEntity.circle(player.serverLevel(), player.blockPosition()).candles()
                        < dev.agartha.vril.VrilBalance.SIGIL_CANDLES) {
            player.displayClientMessage(Component.translatable("message.agartha.turning_sigil.needs_circle",
                    dev.agartha.vril.VrilBalance.SIGIL_CANDLES), true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.FAIL);
            event.setCanceled(true);
            return;
        }
        boolean used = crossFromHere(player);
        if (used) {
            event.getItemStack().shrink(1);
            event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    /** Starts a crossing to the other dimension from where {@code player} stands, landing at the
     *  paired Maw (the Turning Sigil, the Rising Stair and the Return ritual's Dream Door). */
    public static boolean crossFromHere(ServerPlayer player) {
        CrossingAttachment data = player.getData(AgarthaAttachments.CROSSING);
        return player.serverLevel().dimension().equals(AGARTHA_LEVEL)
                ? returnToEntry(player, data, false)
                : player.serverLevel().dimension().equals(Level.OVERWORLD) && enterAgartha(player, data, false);
    }

    private static void onDebugBlockUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !player.serverLevel().getBlockState(event.getPos()).is(AgarthaBlocks.CROSSING_DEBUG_TRIGGER)) {
            return;
        }
        if (!AgarthaConfig.debugCrossingBlock()) {
            player.sendSystemMessage(Component.literal("Agartha crossing debug trigger is disabled."));
            event.setCancellationResult(net.minecraft.world.InteractionResult.FAIL);
            event.setCanceled(true);
            return;
        }
        if (!player.createCommandSourceStack().hasPermission(2)) {
            player.sendSystemMessage(Component.literal("You do not have permission to use the Agartha crossing debug trigger."));
            event.setCancellationResult(net.minecraft.world.InteractionResult.FAIL);
            event.setCanceled(true);
            return;
        }
        if (isTransferBusy(player.getData(AgarthaAttachments.CROSSING))) {
            player.sendSystemMessage(Component.literal("An Agartha crossing is already in progress."));
            event.setCancellationResult(net.minecraft.world.InteractionResult.FAIL);
            event.setCanceled(true);
            return;
        }
        boolean accepted = player.serverLevel().dimension().equals(Level.OVERWORLD)
                ? enterAgartha(player, player.getData(AgarthaAttachments.CROSSING), false)
                : player.serverLevel().dimension().equals(AGARTHA_LEVEL)
                        && returnToEntry(player, player.getData(AgarthaAttachments.CROSSING), false);
        if (!accepted) {
            player.sendSystemMessage(Component.literal(
                    "The crossing debug trigger only works in the Overworld or Agartha."));
        }
        event.setCancellationResult(accepted
                ? net.minecraft.world.InteractionResult.SUCCESS
                : net.minecraft.world.InteractionResult.FAIL);
        event.setCanceled(true);
    }

    private static boolean isTransferBusy(CrossingAttachment data) {
        return data.pendingCrossDimensionTransfer() || data.transitionTicks() > 0 || data.mawCrossingActive();
    }

    /** Whether {@code seam} (on the world floor) is an open hole in a Crustglass floor. */
    private static boolean isCrustHole(ServerLevel level, BlockPos seam) {
        if (!level.getBlockState(seam).getCollisionShape(level, seam).isEmpty()) return false;
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            if (level.getBlockState(seam.offset(dx, 0, dz)).is(AgarthaBlocks.CRUSTGLASS)) return true;
        }
        return false;
    }

    /**
     * Falling through a mined Crustglass hole: hold the player under the seam, load the area
     * at the same X and Z in the other dimension, then land in the nearest open, dry, lava-free
     * cave low in that dimension (the nearest safe surface if there is none).
     */
    private static void crossThroughCrust(ServerPlayer player, CrossingAttachment data) {
        if (isTransferBusy(data) || CRUST_HOLDS.containsKey(player.getUUID())) return;
        ServerLevel source = player.serverLevel();
        boolean toAgartha = source.dimension().equals(Level.OVERWORLD);
        ServerLevel target = toAgartha ? source.getServer().getLevel(AGARTHA_LEVEL) : source.getServer().overworld();
        if (target == null) return;
        BlockPos centre = BlockPos.containing(player.getX(), target.getMinBuildHeight(), player.getZ());
        boolean firstCrossing = toAgartha && !data.hasCrossed();
        int session = data.beginSession();
        CRUST_HOLDS.put(player.getUUID(), new CrustHold(
                new Vec3(player.getX(), Math.min(player.getY(), source.getMinBuildHeight() - 0.5), player.getZ()), player.isNoGravity()));
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        PacketDistributor.sendToPlayer(player, CrossingStartedPayload.start(
                session,
                CrossingStartedPayload.PHASE_STANDARD,
                toAgartha ? (firstCrossing ? FIRST_CROSSING_TICKS : REPEAT_CROSSING_TICKS) : RETURN_CROSSING_TICKS,
                firstCrossing,
                !toAgartha,
                false,
                0.0F,
                player.isNoGravity(),
                ""));
        PacketDistributor.sendToPlayer(player, CrossingStartedPayload.prepare(
                session, WARMUP_REGION_CHUNKS, centre.getX() >> 4, centre.getZ() >> 4));
        WorldgenWarmup.warmRegion(target, centre, WARMUP_RADIUS, "crust_cave_region",
                progressListener(player, session, "Preparing destination region: ")).whenComplete((ignored, error) -> target.getServer().execute(() -> {
            CrustHold hold = CRUST_HOLDS.remove(player.getUUID());
            if (hold == null || player.isRemoved() || player.serverLevel() != source) return;
            player.setNoGravity(hold.originalNoGravity());
            BlockPos landing = null;
            if (error == null) {
                landing = findCave(target, centre);
                if (landing == null) landing = findSafeSurface(target, centre.atY(target.getSeaLevel()));
            }
            if (landing == null || !transfer(player, source, target, landing, landing.getY(),
                    player.getYRot(), player.getXRot(), data, !toAgartha, false)) {
                PacketDistributor.sendToPlayer(player, CrossingStartedPayload.cancel(session));
                player.sendSystemMessage(Component.translatable("commands.agartha.teleport.failed"));
                BlockPos back = findSafeSurface(source, player.blockPosition().atY(source.getSeaLevel()));
                if (back != null) player.teleportTo(back.getX() + 0.5, back.getY(), back.getZ() + 0.5);
                player.resetFallDistance();
            }
        }));
    }

    /** The lowest open cave spot near {@code centre}'s X and Z: two blocks of air on a sturdy,
     *  dry floor, out of the sky, with no water or lava around it and room to move. */
    public static BlockPos findCave(ServerLevel level, BlockPos centre) {
        int floor = level.getMinBuildHeight();
        int top = Math.min(floor + CAVE_MAX_ABOVE_FLOOR, level.getMaxBuildHeight() - 3);
        for (int y = floor + CAVE_MIN_ABOVE_FLOOR; y <= top; y++) {
            for (int r = 0; r <= CAVE_SEARCH_RADIUS; r += 2) {
                for (int dx = -r; dx <= r; dx += 2) for (int dz = -r; dz <= r; dz += 2) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    BlockPos feet = new BlockPos(centre.getX() + dx, y, centre.getZ() + dz);
                    if (isOpenCave(level, feet)) return feet;
                }
            }
        }
        return null;
    }

    /** Air blocks needed in the 5 x 3 x 5 space around a cave landing (of 75). */
    private static final int CAVE_MIN_AIR = 45;

    private static boolean isOpenCave(ServerLevel level, BlockPos feet) {
        BlockPos floor = feet.below();
        if (!level.isEmptyBlock(feet) || !level.isEmptyBlock(feet.above())
                || !level.getFluidState(floor).isEmpty()
                || !level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)
                || level.canSeeSky(feet)
                || !level.getWorldBorder().isWithinBounds(feet)) return false;
        int air = 0;
        var at = new BlockPos.MutableBlockPos();
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int dy = -1; dy <= 2; dy++) {
            BlockState state = level.getBlockState(at.set(feet.getX() + dx, feet.getY() + dy, feet.getZ() + dz));
            if (!state.getFluidState().isEmpty() || state.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)
                    || state.is(net.minecraft.tags.BlockTags.FIRE)) return false;
            if (dy >= 0 && state.isAir()) air++;
        }
        return air >= CAVE_MIN_AIR;
    }

    private static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CrustHold hold = CRUST_HOLDS.remove(player.getUUID());
            if (hold != null) {
                // Leaving while held under a Crustglass hole: save the player on the surface above.
                player.setNoGravity(hold.originalNoGravity());
                BlockPos back = findSafeSurface(player.serverLevel(), player.blockPosition().atY(player.serverLevel().getSeaLevel()));
                if (back != null) player.teleportTo(back.getX() + 0.5, back.getY(), back.getZ() + 0.5);
                player.resetFallDistance();
            }
            player.getExistingData(AgarthaAttachments.CROSSING)
                    .ifPresent(data -> restoreAtAnchor(player, data));
        }
    }

    private static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            player.getExistingData(AgarthaAttachments.CROSSING)
                    .ifPresent(data -> restoreAtAnchor(player, data));
        }
    }

    private static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            player.getExistingData(AgarthaAttachments.CROSSING).ifPresent(data -> {
                player.setNoGravity(data.originalNoGravity());
                data.clearTransition();
                player.resetFallDistance();
            });
        }
    }

    private static void restoreAtAnchor(ServerPlayer player, CrossingAttachment data) {
        if ((data.transitionTicks() <= 0 && !data.pendingCrossDimensionTransfer())
                || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        player.teleportTo(
                level,
                data.anchorX(),
                data.anchorY(),
                data.anchorZ(),
                Set.of(),
                data.anchorYaw(),
                data.anchorPitch()
        );
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        player.setNoGravity(data.originalNoGravity());
        data.clearTransition();
    }

    private static boolean enterAgartha(ServerPlayer player, CrossingAttachment data, boolean fromMaw) {
        if (isTransferBusy(data)) {
            return false;
        }
        ServerLevel source = player.serverLevel();
        if (!source.dimension().equals(Level.OVERWORLD)) {
            return false;
        }
        ServerLevel target = source.getServer().getLevel(AGARTHA_LEVEL);
        if (target == null) {
            return false;
        }
        captureReturnPoint(player, data, fromMaw);
        return beginMawTransfer(
            player,
            data,
            target,
            () -> findAgarthaMaw(target),
            false,
            !data.hasCrossed(),
            fromMaw,
            player.getYRot(),
            0.0F
        );
    }

    private static void captureReturnPoint(ServerPlayer player, CrossingAttachment data, boolean fromMaw) {
        ServerLevel source = player.serverLevel();
        if (fromMaw) {
            var platform = PolarMawFeature.ensureReturnPlatform(
                    source,
                    (player.blockPosition().getX() & ~15) + 8,
                    (player.blockPosition().getZ() & ~15) + 8
            );
            if (platform.isPresent()) {
                BlockPos center = platform.get();
                data.setReturnPoint(
                        source.dimension().location().toString(),
                        center.getX() + 0.5,
                        center.getY(),
                        center.getZ() + 0.5,
                        player.getYRot(),
                        player.getXRot(),
                        true
                );
                return;
            }
        }

        BlockPos safeReturn = fromMaw ? findSafeSurface(source, player.blockPosition()) : null;
        data.setReturnPoint(
                source.dimension().location().toString(),
                safeReturn == null ? player.getX() : safeReturn.getX() + 0.5,
                safeReturn == null ? player.getY() : safeReturn.getY(),
                safeReturn == null ? player.getZ() : safeReturn.getZ() + 0.5,
                player.getYRot(),
                player.getXRot(),
                false
        );
    }

    private static boolean beginMawTransfer(
            ServerPlayer player,
            CrossingAttachment data,
            ServerLevel target,
            Supplier<BlockPos> destinationSupplier,
            boolean returning,
            boolean firstCrossing,
            boolean fromMaw,
            float destinationYaw,
            float destinationPitch
    ) {
        ServerLevel source = player.serverLevel();
        if (fromMaw) {
            PolarMawFeature.ensureReturnPlatform(
                    source,
                    (player.blockPosition().getX() & ~15) + 8,
                    (player.blockPosition().getZ() & ~15) + 8
            );
        }
        double x = player.getX();
        double floorY = mawFlipLevelY(source);
        double y = player.getY();
        if (fromMaw) {
            y = player.getY() <= source.getMinBuildHeight()
                    ? floorY
                    : Math.max(y, floorY);
        }
        double z = player.getZ();
        if (fromMaw && player.getY() < y) {
            player.setPos(x, y, z);
            player.resetFallDistance();
        }
        int duration = firstCrossing
                ? FIRST_CROSSING_TICKS
                : returning ? RETURN_CROSSING_TICKS : REPEAT_CROSSING_TICKS;
        double initialFallSpeed = Math.clamp(-player.getDeltaMovement().y, 0.0, MAW_MAX_FALL_SPEED);
        double mawVerticalSpeed = fromMaw ? MAW_DESCENT_SPEED : initialFallSpeed;
        int descentTicks = fromMaw
                ? Math.max(1, (int) Math.ceil((y - floorY) / MAW_DESCENT_SPEED))
                : 0;
        boolean originalNoGravity = player.isNoGravity();
        List<Companion> companions = nearbyCompanions(source, player);
        Entity vehicle = player.getVehicle();
        if (vehicle != null
                && !vehicle.teleportTo(source, x, y, z, Set.of(), player.getYRot(), player.getXRot())) {
            return false;
        }
        int companionOffset = 0;
        for (Companion companion : companions) {
            Mob mob = companion.mob();
            if (mob == vehicle || mob.isRemoved() || mob.level() != source) {
                continue;
            }
            companionOffset++;
            double companionX = x + (companionOffset % 2 == 0 ? 1.5 : -1.5);
            double companionZ = z + (companionOffset % 3 == 0 ? 1.5 : -1.5);
            mob.teleportTo(source, companionX, y, companionZ, Set.of(), player.getYRot(), 0.0F);
        }
        data.setTransition(
                fromMaw ? descentTicks : duration,
                x,
                y,
                z,
                player.getYRot(),
                player.getXRot(),
                originalNoGravity
        );
        data.setMawCrossing(MAW_POST_TRANSFER_LOCK_TICKS, mawVerticalSpeed);
        data.setMawDescentActive(fromMaw);
        suppressMawJumpAndSneak(player);
        Vec3 velocity = player.getDeltaMovement();
        player.setDeltaMovement(velocity.x, -mawVerticalSpeed, velocity.z);
        player.resetFallDistance();
        player.setNoGravity(true);
        int session = data.beginSession();
        PacketDistributor.sendToPlayer(
                player,
                CrossingStartedPayload.start(
                        session,
                        fromMaw
                                ? CrossingStartedPayload.PHASE_MAW_DESCENT
                                : CrossingStartedPayload.PHASE_MAW_TURN,
                        fromMaw ? descentTicks : duration,
                        firstCrossing,
                        returning,
                        true,
                        (float) mawVerticalSpeed,
                        originalNoGravity,
                        target.dimension().location().toString()
                )
        );
        // Send START before biome location, synchronous chunk preparation or Maw
        // construction. The client can animate while the destination is resolved.
        try {
            BlockPos destination = destinationSupplier.get();
            if (destination == null) throw new IllegalStateException("No crossing destination");
            data.setPendingTransfer(target.dimension().location().toString(),
                    destination.getX() + 0.5, destination.getY(), destination.getZ() + 0.5,
                    destinationYaw, destinationPitch, returning);
        } catch (RuntimeException error) {
            Agartha.LOGGER.error("Failed to prepare crossing destination", error);
            sendCancel(player, data);
            restoreAtAnchor(player, data);
            return false;
        }
        return true;
    }

    private static void completePendingTransfer(ServerPlayer player, CrossingAttachment data) {
        ResourceLocation targetResourceLocation = ResourceLocation.tryParse(data.pendingTargetDimension());
        if (targetResourceLocation == null) {
            sendCancel(player, data);
            data.clearTransition();
            player.setNoGravity(data.originalNoGravity());
            player.sendSystemMessage(Component.translatable("commands.agartha.teleport.failed"));
            return;
        }
        ResourceKey<Level> targetKey = ResourceKey.create(Registries.DIMENSION, targetResourceLocation);
        ServerLevel target = player.serverLevel().getServer().getLevel(targetKey);
        if (target == null) {
            sendCancel(player, data);
            data.clearTransition();
            player.setNoGravity(data.originalNoGravity());
            player.sendSystemMessage(Component.translatable("commands.agartha.dimension.unavailable"));
            return;
        }
        boolean returning = data.pendingTransferReturning();
        BlockPos destination = BlockPos.containing(
                data.pendingDestinationX(),
                data.pendingDestinationY(),
                data.pendingDestinationZ()
        );
        double destinationY = data.pendingDestinationY();
        float yaw = data.pendingDestinationYaw();
        float pitch = data.pendingDestinationPitch();
        player.setNoGravity(true);
        player.setDeltaMovement(Vec3.ZERO);
        ServerLevel source = player.serverLevel();
        int session = data.currentSession();
        PacketDistributor.sendToPlayer(player, CrossingStartedPayload.prepare(
                session, WARMUP_REGION_CHUNKS, destination.getX() >> 4, destination.getZ() >> 4));
        WorldgenWarmup.warmRegion(target, destination, WARMUP_RADIUS, "pending_transfer_region",
                progressListener(player, session, "Preparing destination region: ")).whenComplete((ignored, error) -> target.getServer().execute(() -> {
            if (data.currentSession() != session || !data.pendingCrossDimensionTransfer()
                    || player.isRemoved() || player.serverLevel() != source) return;
            if (error != null) {
                PacketDistributor.sendToPlayer(player, CrossingStartedPayload.cancel(session));
                restoreAtAnchor(player, data);
                player.sendSystemMessage(Component.translatable("commands.agartha.teleport.failed"));
                return;
            }
            try {
                // Build/repair only after the footprint has loaded asynchronously.
                // The initial START packet never waits for destination chunks.
                BlockPos landing = destination;
                double landingY = destinationY;
                if (!returning) {
                    long preparationStart = System.nanoTime();
                    landing = prepareAgarthaMaw(target);
                    WorldgenProfiler.recordTransfer("maw_prepare", System.nanoTime() - preparationStart, landing != null);
                    landingY = landing.getY();
                } else if (data.returnToMawPlatform()) {
                    landing = PolarMawFeature.ensureReturnPlatform(target, destination.getX(), destination.getZ())
                            .orElseGet(() -> findSafeSurface(target, destination));
                    if (landing == null) throw new IllegalStateException("No return landing");
                    landingY = landing.getY();
                }
                if (!transfer(player, source, target, landing, landingY,
                        yaw, pitch, data, returning, true)) throw new IllegalStateException("Crossing teleport failed");
                data.clearPendingTransfer();
            } catch (RuntimeException failure) {
                Agartha.LOGGER.error("Failed to complete crossing", failure);
                PacketDistributor.sendToPlayer(player, CrossingStartedPayload.cancel(session));
                restoreAtAnchor(player, data);
                player.sendSystemMessage(Component.translatable("commands.agartha.teleport.failed"));
            }
        }));
    }

    private static BlockPos prepareAgarthaMaw(ServerLevel level) {
        BlockPos maw = findAgarthaMaw(level);
        return PolarMawFeature.ensureReturnPlatform(level, maw.getX(), maw.getZ())
                .orElseGet(() -> PolarMawFeature.buildLinkedAgarthaMaw(level, maw.getX(), maw.getZ()));
    }

    private static boolean returnToEntry(ServerPlayer player, CrossingAttachment data, boolean fromMaw) {
        if (isTransferBusy(data)) {
            return false;
        }
        if (!player.serverLevel().dimension().equals(AGARTHA_LEVEL)) {
            return false;
        }

        ServerLevel target = resolveReturnLevel(player, data);
        if (fromMaw && target != null && data.hasReturnPoint() && data.returnToMawPlatform()) {
            BlockPos returnPoint = BlockPos.containing(data.returnX(), data.returnY(), data.returnZ());
            return beginMawTransfer(player, data, target, () -> returnPoint,
                    true, false, true, data.returnYaw(), data.returnPitch());
        }
        BlockPos destination;
        float yaw;
        float pitch;
        if (target != null && data.hasReturnPoint()) {
            BlockPos returnPoint = BlockPos.containing(data.returnX(), data.returnY(), data.returnZ());
            destination = data.returnToMawPlatform()
                    ? PolarMawFeature.ensureReturnPlatform(target, returnPoint.getX(), returnPoint.getZ())
                            .orElse(null)
                    : findSafeSurface(target, returnPoint);
            if (destination == null) {
                destination = findSafeSurface(target, returnPoint);
            }
            yaw = data.returnYaw();
            pitch = data.returnPitch();
        } else {
            target = player.serverLevel().getServer().overworld();
            destination = findSafeSurface(target, ((PrimaryLevelData) target.getServer().getWorldData()).getSpawnPos());
            yaw = 0.0F;
            pitch = 0.0F;
        }
        if (destination == null) {
            if (!target.dimension().equals(Level.OVERWORLD)) {
                target = player.serverLevel().getServer().overworld();
            }
            destination = findSafeSurface(target, ((PrimaryLevelData) target.getServer().getWorldData()).getSpawnPos());
            yaw = 0.0F;
            pitch = 0.0F;
        }
        if (destination == null) {
            return false;
        }

        final ServerLevel warmTarget = target;
        final BlockPos warmDestination = destination;
        final float warmYaw = yaw;
        final float warmPitch = pitch;
        if (fromMaw) {
            return beginMawTransfer(
                player,
                data,
                warmTarget,
                () -> warmDestination,
                true,
                false,
                true,
                warmYaw,
                warmPitch
            );
        }
        int session = data.beginSession();
        PacketDistributor.sendToPlayer(player, CrossingStartedPayload.start(
                session,
                CrossingStartedPayload.PHASE_STANDARD,
                RETURN_CROSSING_TICKS,
                false,
                true,
                false,
                0.0F,
                player.isNoGravity(),
                ""));
        PacketDistributor.sendToPlayer(player, CrossingStartedPayload.prepare(
                session, WARMUP_REGION_CHUNKS, warmDestination.getX() >> 4, warmDestination.getZ() >> 4));
        WorldgenWarmup.warmRegion(warmTarget, warmDestination, WARMUP_RADIUS, "maw_return_region",
                progressListener(player, session, "Preparing return region: ")).whenComplete((ignored, error) -> warmTarget.getServer().execute(() -> {
            if (error != null) {
                PacketDistributor.sendToPlayer(player, CrossingStartedPayload.cancel(session));
                player.sendSystemMessage(Component.translatable("commands.agartha.teleport.failed"));
                return;
            }
            transfer(player, player.serverLevel(), warmTarget, warmDestination,
                warmDestination.getY(), warmYaw, warmPitch, data, true, false);
        }));
        return true;
    }

    private static ServerLevel resolveReturnLevel(ServerPlayer player, CrossingAttachment data) {
        if (!data.hasReturnPoint() || data.returnDimension().isBlank()) {
            return null;
        }
        ResourceLocation identifier = ResourceLocation.tryParse(data.returnDimension());
        if (identifier == null) {
            return null;
        }
        ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, identifier);
        return player.serverLevel().getServer().getLevel(key);
    }

    private static boolean transfer(
            ServerPlayer player,
            ServerLevel source,
            ServerLevel target,
            BlockPos destination,
            double y,
            float yaw,
            float pitch,
            CrossingAttachment data,
            boolean returning,
            boolean animationAlreadyStarted
    ) {
        List<Companion> companions = nearbyCompanions(source, player);

        Vec3 incomingVelocity = player.getDeltaMovement();
        boolean firstCrossing = !data.hasCrossed() && !returning;
        int duration = animationAlreadyStarted
                ? (data.mawCrossingActive() ? data.postTransferAnimationTicks() : 0)
                : returning ? RETURN_CROSSING_TICKS : REPEAT_CROSSING_TICKS;
        boolean lockAfterTransfer = animationAlreadyStarted && data.mawCrossingActive();
        boolean originalNoGravity = animationAlreadyStarted ? data.originalNoGravity() : player.isNoGravity();
        double x = destination.getX() + 0.5;
        double z = destination.getZ() + 0.5;
        Entity vehicle = player.getVehicle();
        if (vehicle != null) {
            if (!vehicle.teleportTo(target, x, y, z, Set.of(), yaw, pitch)) {
                return false;
            }
            if (!player.serverLevel().dimension().equals(target.dimension())
                    && !player.teleportTo(target, x, y, z, Set.of(), yaw, pitch)) {
                return false;
            }
        } else if (!player.teleportTo(target, x, y, z, Set.of(), yaw, pitch)) {
            return false;
        }

        x = player.getX();
        y = player.getY();
        z = player.getZ();
        Vec3 redirectedVelocity = lockAfterTransfer
                ? new Vec3(incomingVelocity.x * 0.65, 0.0, incomingVelocity.z * 0.65)
                : new Vec3(
                        incomingVelocity.x * 0.65,
                        Math.min(0.6, Math.max(0.08, Math.abs(incomingVelocity.y) * 0.35)),
                        incomingVelocity.z * 0.65
                );
        player.setDeltaMovement(redirectedVelocity);
        if (lockAfterTransfer) {
            player.setNoGravity(true);
        }
        player.resetFallDistance();
        data.setTransition(duration, x, y, z, player.getYRot(), player.getXRot(), originalNoGravity);
        if (!returning) {
            data.setHasCrossed(true);
        }
        if (firstCrossing && target.dimension() == AGARTHA_LEVEL) {
            dev.agartha.npc.KeeperCamp.onFirstArrival(target, player);
        }

        int offset = 0;
        for (Companion companion : companions) {
            offset++;
            Mob mob = companion.mob();
            if (mob.isRemoved() || mob.level() != source) {
                continue;
            }
            double companionX = x + (offset % 2 == 0 ? 1.5 : -1.5);
            double companionZ = z + (offset % 3 == 0 ? 1.5 : -1.5);
            UUID companionId = mob.getUUID();
            if (mob.teleportTo(target, companionX, y, companionZ, Set.of(), yaw, 0.0F)
                    && target.getEntity(companionId) instanceof Mob movedMob
                    && companion.wasLeashed()) {
                movedMob.setLeashedTo(player, true);
            }
        }

        int session = data.currentSession();
        if (lockAfterTransfer) {
            // Maw crossing: start the arrival animation.
            PacketDistributor.sendToPlayer(
                    player,
                    CrossingStartedPayload.arrive(
                            session,
                            CrossingStartedPayload.PHASE_MAW_ARRIVAL,
                            duration,
                            firstCrossing,
                            returning,
                            true,
                            originalNoGravity,
                            target.dimension().location().toString()
                    )
            );
        } else {
            // Standard crossing: the animation already started; close the loading screen.
            PacketDistributor.sendToPlayer(
                    player,
                    CrossingStartedPayload.arrive(
                            session,
                            CrossingStartedPayload.PHASE_STANDARD,
                            0,
                            firstCrossing,
                            returning,
                            false,
                            originalNoGravity,
                            ""
                    )
            );
        }
        return true;
    }

    private static List<Companion> nearbyCompanions(ServerLevel level, ServerPlayer player) {
        return new ArrayList<>(level.getEntitiesOfClass(
                Mob.class,
                player.getBoundingBox().inflate(16.0),
                mob -> (mob.isLeashed() && mob.getLeashHolder() == player)
                        || (mob instanceof TamableAnimal animal && animal.isTame() && animal.getOwner() == player)
        ).stream().map(mob -> new Companion(mob, mob.isLeashed())).toList());
    }

    private static boolean isSeamOpening(ServerLevel level, BlockPos playerPos) {
        int minY = level.getMinBuildHeight();
        BlockPos seamPos = playerPos.atY(minY);
        BlockState state = level.getBlockState(seamPos);
        int radius = PolarMawFeature.mawViewRadius(state);
        if (radius != 0) {
            int centerX = seamPos.getX() - state.getValue(MawSkyViewBlock.TILE_X) + radius;
            int centerZ = seamPos.getZ() - state.getValue(MawSkyViewBlock.TILE_Z) + radius;
            PolarMawFeature.ensureReturnPlatform(level, centerX, centerZ);
            return true;
        }

        // Old wide shafts can still have Crustglass under a player outside the old aperture.
        // Look only at possible Maw centres within reach of that floor.
        int centerX = (seamPos.getX() & ~15) + 8;
        int centerZ = (seamPos.getZ() & ~15) + 8;
        if (state.is(AgarthaBlocks.CRUSTGLASS)) {
            int reach = PolarMawFeature.LARGE_OPENING_RADIUS + 1;
            for (int x = centerX - 16; x <= centerX + 16; x += 16) {
                for (int z = centerZ - 16; z <= centerZ + 16; z += 16) {
                    if (Math.max(Math.abs(x - seamPos.getX()), Math.abs(z - seamPos.getZ())) > reach) continue;
                    BlockPos center = new BlockPos(x, minY, z);
                    if (level.hasChunkAt(center)
                            && PolarMawFeature.mawViewCentreRadius(level.getBlockState(center)) != 0) {
                        PolarMawFeature.ensureReturnPlatform(level, x, z);
                        return PolarMawFeature.mawViewRadius(level.getBlockState(seamPos)) != 0;
                    }
                }
            }
        }
        if (PolarMawFeature.extendLegacyOverworldMaw(level, centerX, centerZ)) {
            return PolarMawFeature.mawViewRadius(level.getBlockState(seamPos)) != 0;
        }
        if (state.isAir() && PolarMawFeature.hasLegacyMawRim(level, centerX, centerZ)) {
            PolarMawFeature.ensureReturnPlatform(level, centerX, centerZ);
            return PolarMawFeature.mawViewRadius(level.getBlockState(seamPos)) != 0;
        }
        return false;
    }

    private static BlockPos crossingPlanePosition(ServerPlayer player) {
        double seamY = player.serverLevel().getMinBuildHeight();
        double currentY = player.getY();
        if (currentY > seamY) {
            return null;
        }

        double previousY = player.yOld;
        if (previousY > seamY) {
            double crossingFraction = (previousY - seamY) / (previousY - currentY);
            double x = player.xOld + (player.getX() - player.xOld) * crossingFraction;
            double z = player.zOld + (player.getZ() - player.zOld) * crossingFraction;
            return BlockPos.containing(x, seamY, z);
        }
        return BlockPos.containing(player.getX(), seamY, player.getZ());
    }

    /** Centre of the Agartha hub Maw every crossing arrives at (built on first arrival).
     *  The first call runs a biome search; later calls are cached. Safe off the server thread. */
    public static BlockPos agarthaHubMaw(ServerLevel level) {
        return findAgarthaMaw(level);
    }

    private static BlockPos findAgarthaMaw(ServerLevel level) {
        synchronized (MAW_CACHE) {
            return MAW_CACHE.computeIfAbsent(level, AgarthaCrossing::locateAgarthaMaw);
        }
    }

    private static BlockPos locateAgarthaMaw(ServerLevel level) {
        // Y 192, the middle of the 384-block terrain: kept when the build limit rose to 511, so every
        // world still finds the same Maw.
        BlockPos origin = new BlockPos(0, level.getMinBuildHeight() + 192, 0);
        Pair<BlockPos, Holder<Biome>> found = level.findClosestBiome3d(
                holder -> holder.is(FROSTSPIRE),
                origin,
                6400,
                64,
                16
        );
        BlockPos center = found == null ? BlockPos.ZERO : found.getFirst();
        return new BlockPos(
                (center.getX() & ~15) + 8,
                level.getMinBuildHeight() + 1,
                (center.getZ() & ~15) + 8
        );
    }

    private static BlockPos findSafeSurface(ServerLevel level, BlockPos near) {
        for (int radius = 0; radius <= 16; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) {
                        continue;
                    }
                    int x = near.getX() + dx;
                    int z = near.getZ() + dz;
                    level.getChunkSource().getChunk(x >> 4, z >> 4, ChunkStatus.FULL, true);
                    int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    if (y <= level.getMinBuildHeight() + 2 || y >= level.getMaxBuildHeight() - 2) {
                        continue;
                    }
                    BlockPos feet = new BlockPos(x, y, z);
                    BlockPos floor = feet.below();
                    if (!level.getWorldBorder().isWithinBounds(feet)
                            || !level.isEmptyBlock(feet) || !level.isEmptyBlock(feet.above())
                            || !level.getFluidState(feet).isEmpty()
                            || !level.getFluidState(feet.above()).isEmpty()
                            || !level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)) {
                        continue;
                    }
                    return feet;
                }
            }
        }
        return null;
    }

    private record Companion(Mob mob, boolean wasLeashed) {
    }
}
