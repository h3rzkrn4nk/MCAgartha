package dev.agartha.quest;

import dev.agartha.registry.AgarthaEntities;
import dev.agartha.registry.AgarthaItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.minecart.MinecartChest;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

final class SurvivalJobs {
    private SurvivalJobs() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(SurvivalJobs::use);
        NeoForge.EVENT_BUS.addListener(SurvivalJobs::impact);
        NeoForge.EVENT_BUS.addListener(SurvivalJobs::harvest);
    }

    private static void use(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer player)
                || !Quests.enabled() || Quests.log(player).active.isEmpty()) return;
        ServerLevel level = player.level();
        BlockPos pos = event.getPos();
        var state = level.getBlockState(pos);
        var held = event.getItemStack();
        if (state.is(Blocks.BELL)) {
            int height = 0;
            while (height < 4 && level.getBlockState(pos.below(height + 1)).is(Blocks.GOLD_BLOCK)) height++;
            if (height > 0 && height <= 3) {
                String note = "bell_" + height;
                if (Quests.awaitingEvent(player, note)) {
                    Quests.onEvent(player, note);
                } else if (Quests.awaitingEvent(player, "bell_2") || Quests.awaitingEvent(player, "bell_1")) {
                    var id = net.minecraft.resources.Identifier.fromNamespaceAndPath("agartha", "the_hour_below_noon");
                    var active = Quests.log(player).active.get(id);
                    if (active != null) {
                        active.step = 1;
                        active.count = 0;
                        active.seen.clear();
                        player.sendSystemMessage(Component.translatable("story.agartha.bell_reset"));
                    }
                }
            }
        } else if (state.is(Blocks.HOPPER) && (held.is(Items.BREAD) || held.is(Items.DIRT))
                && level.getBlockEntity(pos) instanceof HopperBlockEntity hopper
                && Quests.awaitingEvent(player, held.is(Items.BREAD) ? "bread_sent" : "soil_sent")) {
            for (int slot = 0; slot < hopper.getContainerSize(); slot++) {
                if (!hopper.getItem(slot).isEmpty()) continue;
                boolean bread = held.is(Items.BREAD);
                hopper.setItem(slot, held.split(1));
                hopper.setChanged();
                if (bread) player.sendSystemMessage(Component.translatable("story.agartha.crumbs"));
                Quests.onEvent(player, bread ? "bread_sent" : "soil_sent");
                event.setCancellationResult(InteractionResult.SUCCESS_SERVER);
                event.setCanceled(true);
                return;
            }
        } else if (state.is(Blocks.BLUE_BED) && held.is(Items.NAME_TAG)
                && "Pell".equalsIgnoreCase(held.getOrDefault(DataComponents.CUSTOM_NAME, Component.empty()).getString())
                && Quests.awaitingEvent(player, "pell_named")) {
            Quests.onEvent(player, "pell_named");
            event.setCancellationResult(InteractionResult.SUCCESS_SERVER);
            event.setCanceled(true);
        } else if (state.getBlock() instanceof FenceGateBlock && !state.getValue(FenceGateBlock.OPEN)
                && held.is(AgarthaItems.DEEPWHEAT.get()) && Quests.awaitingEvent(player, "deer_gate") && !level.getEntities(AgarthaEntities.SPIRIT_DEER.get(),
                new AABB(pos).inflate(8), deer -> deer.isAlive()).isEmpty()) {
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, pos.getX() + 0.5,
                    pos.getY() + 1, pos.getZ() + 0.5, 24, 0.5, 0.7, 0.5, 0.01);
            player.sendSystemMessage(Component.translatable("story.agartha.deer_gate"));
            Quests.onEvent(player, "deer_gate");

        } else if (state.is(Blocks.DETECTOR_RAIL)) {
            for (var cart : level.getEntitiesOfClass(MinecartChest.class, new AABB(pos))) {
                if (cart.countItem(Items.SNOWBALL) > 0) {
                    Quests.onEvent(player, "cart_arrived");
                    break;
                }
            }
        }
    }

    private static void harvest(net.neoforged.neoforge.event.level.BlockDropsEvent event) {
        if (event.getBreaker() instanceof ServerPlayer player && Quests.enabled() && event.getState().is(Blocks.WHEAT)
                && event.getState().getValue(CropBlock.AGE) == 7 && Quests.awaitingEvent(player, "field_ready")
                && fieldReady(event.getLevel(), event.getPos())) Quests.onEvent(player, "field_ready");
    }

    static boolean fieldReady(ServerLevel level, BlockPos corner) {
        for (int dx : new int[]{-4, 4}) for (int dz : new int[]{-4, 4}) {
            BlockPos center = corner.offset(dx, -1, dz);
            if (!level.getBlockState(center).is(Blocks.WATER) || !level.getFluidState(center).isSource()) continue;
            boolean ready = true;
            for (int x : new int[]{-4, 4}) for (int z : new int[]{-4, 4}) {
                BlockPos crop = center.offset(x, 1, z);
                ready &= (crop.equals(corner) || level.getBlockState(crop).is(Blocks.WHEAT))
                        && level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, crop) >= 9;
            }
            if (ready) return true;
        }
        return false;
    }

    private static void impact(ProjectileImpactEvent event) {
        if (!Quests.enabled() || event.getProjectile().getType() != EntityType.SNOWBALL
                || !(event.getProjectile().getOwner() instanceof ServerPlayer player)
                || !(event.getRayTraceResult() instanceof BlockHitResult hit)
                || !player.level().getBlockState(hit.getBlockPos()).is(Blocks.TARGET)
                || !player.level().getBlockState(player.blockPosition().below()).is(BlockTags.WOOL)) return;
        for (Direction side : Direction.values()) {
            if (player.level().getBlockState(hit.getBlockPos().relative(side)).is(Blocks.SCULK_SENSOR)) {
                Quests.onEvent(player, "stone_listened");
                return;
            }
        }
    }
}
