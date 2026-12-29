package dev.agartha.item;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.crossing.AgarthaAttachments;
import dev.agartha.entity.SpiritSkiff;
import dev.agartha.registry.AgarthaEntities;
import dev.agartha.vril.Spells;
import dev.agartha.vril.VrilBalance;
import dev.agartha.vril.VrilData;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Skiff's binding, Ilsa's reward for chapter 3. Used on water, it calls the owner's Spirit
 * Skiff there for {@link VrilBalance#SKIFF_CALL_COST} Vril; any Skiff called before fades. The
 * binding is never used up, so the Skiff can't be lost. Placement follows the boat item.
 */
public final class SpiritSkiffItem extends Item {
    public SpiritSkiffItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        HitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY);
        if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK) return InteractionResult.PASS;
        Vec3 view = player.getViewVector(1.0F);
        List<Entity> entities = level.getEntities(player,
                player.getBoundingBox().expandTowards(view.scale(5.0)).inflate(1.0), EntitySelector.CAN_BE_PICKED);
        Vec3 eye = player.getEyePosition();
        for (Entity entity : entities) {
            if (entity.getBoundingBox().inflate(entity.getPickRadius()).contains(eye)) return InteractionResult.PASS;
        }
        // The wisp answers only over water.
        if (!level.getFluidState(blockHit.getBlockPos()).is(FluidTags.WATER)) {
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.sendOverlayMessage(Component.translatable("message.agartha.skiff.needs_water"));
            }
            return InteractionResult.FAIL;
        }
        SpiritSkiff skiff = AgarthaEntities.SPIRIT_SKIFF.get().create(level, EntitySpawnReason.SPAWN_ITEM_USE);
        if (skiff == null) return InteractionResult.FAIL;
        skiff.setYRot(player.getYRot());
        Vec3 at = findRoom(level, skiff, hit.getLocation(), SEARCH_RINGS);
        if (at == null) {
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.sendOverlayMessage(Component.translatable("message.agartha.skiff.no_room"));
            }
            return InteractionResult.FAIL;
        }
        skiff.setInitialPos(at.x, at.y, at.z);
        if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
            boolean free = serverPlayer.getAbilities().instabuild;
            VrilData data = Spells.data(serverPlayer);
            if (!free && !data.spend(VrilBalance.SKIFF_CALL_COST)) {
                serverPlayer.sendOverlayMessage(Component.translatable("message.agartha.skiff.no_vril"));
                return InteractionResult.FAIL;
            }
            if (!free) Spells.sync(serverPlayer);
            EntityType.createDefaultStackConfig(serverLevel, stack, serverPlayer).accept(skiff);
            dismissOthers(serverLevel, serverPlayer);
            skiff.setOwner(serverPlayer.getUUID());
            serverLevel.addFreshEntity(skiff);
            serverPlayer.setData(AgarthaAttachments.ACTIVE_SKIFF, skiff.getStringUUID());
            serverLevel.gameEvent(serverPlayer, GameEvent.ENTITY_PLACE, at);
            serverLevel.playSound(null, skiff.blockPosition(), AgarthaSounds.cue("entity.spirit_skiff.summon"), SoundSource.NEUTRAL,
                    0.8F, 1F);
        }
        return InteractionResult.SUCCESS;
    }

    /** How far (blocks) from where the player aims the wisp looks for open water. */
    private static final double[] SEARCH_RINGS = {0.0, 0.75, 1.5, 2.25};

    /**
     * Where a boat fits on the water near {@code aim}: the aimed spot, or the nearest free one
     * a few blocks around it (aiming close to a shore, reeds or another boat no longer fails).
     * It floats on the water's surface there. Null if there is no room.
     */
    static @org.jspecify.annotations.Nullable Vec3 findRoom(Level level,
            net.minecraft.world.entity.vehicle.boat.AbstractBoat boat, Vec3 aim, double[] rings) {
        for (double ring : rings) {
            int steps = ring == 0.0 ? 1 : 8;
            for (int i = 0; i < steps; i++) {
                double angle = i * Math.PI / 4.0;
                double x = aim.x + Math.cos(angle) * ring, z = aim.z + Math.sin(angle) * ring;
                for (int dy = 0; dy >= -1; dy--) {
                    net.minecraft.core.BlockPos water = net.minecraft.core.BlockPos.containing(x, aim.y + dy, z);
                    var fluid = level.getFluidState(water);
                    if (!fluid.is(FluidTags.WATER) || level.getFluidState(water.above()).is(FluidTags.WATER)) continue;
                    double y = water.getY() + fluid.getHeight(level, water);
                    boat.setPos(x, y, z);
                    if (level.noCollision(boat, boat.getBoundingBox())) return new Vec3(x, y, z);
                }
            }
        }
        return null;
    }

    /** Fades every loaded Skiff this player called before; unloaded ones fade when they next load. */
    private static void dismissOthers(ServerLevel level, ServerPlayer player) {
        for (ServerLevel any : level.getServer().getAllLevels()) {
            for (SpiritSkiff old : any.getEntities(AgarthaEntities.SPIRIT_SKIFF.get(),
                    s -> player.getUUID().equals(s.owner()))) {
                old.dismiss(any);
            }
        }
    }
}
