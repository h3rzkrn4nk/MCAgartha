package dev.agartha.validation;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dev.agartha.Agartha;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.registry.AgarthaMagic;
import dev.agartha.vril.OfferingBowlBlockEntity;
import dev.agartha.vril.Ritual;
import dev.agartha.vril.ShrineType;
import dev.agartha.vril.Spells;
import dev.agartha.vril.VrilCrystalBlock;
import dev.agartha.vril.VrilRegistries;
import dev.agartha.vril.VrilBalance;
import dev.agartha.vril.WayshrineBlock;
import dev.agartha.world.structure.ArchiveLift;
import dev.agartha.world.structure.FactionHubs;
import dev.agartha.world.structure.WarrenModulePiece;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.Set;
import java.util.UUID;
import dev.agartha.world.structure.ArchiveBookcase;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Exercises ritual interactions and faction travel in a disposable validation world. */
final class FactionPassageValidation {
    private static final BlockPos SITE = new BlockPos(8, 650, 8);

    private FactionPassageValidation() {}

    static JsonObject run(ServerLevel level, boolean offeringsOnly) {
        var server = level.getServer();
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "PassageCheck"), false);
        var player = new ServerPlayer(server, level, cookie.gameProfile(), cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        var channel = new EmbeddedChannel(connection);
        // 1.21.1 refuses to sync attachments over a connection that negotiated no channels.
        net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(connection);
        var report = new JsonObject();
        try {
            server.getPlayerList().placeNewPlayer(connection, player, cookie);
            // 1.21.1 puts a player without saved data in the Overworld.
            player.teleportTo(level, SITE.getX() + 0.5, SITE.getY() + 1, SITE.getZ() + 0.5, 0, 0);
            player.hasChangedDimension();
            check(player.level() == level, "fixture did not join Agartha");
            if (offeringsOnly) {
                verifyOfferings(level, player, report);
            } else {
                verify(level, player, report, "sanctum_passage", ShrineType.WAYSHRINE, AgarthaMagic.WAYSHRINE.get());
                verify(level, player, report, "waymeet_passage", ShrineType.WAYSTONE, AgarthaMagic.WAYSTONE.get());
                verify(level, player, report, "archive_passage", ShrineType.STAR_LENS, AgarthaMagic.STAR_LENS.get());
                verify(level, player, report, "penitent_passage", ShrineType.HOLLOW_ALTAR, AgarthaMagic.HOLLOW_ALTAR.get());
            }
        } finally {
            if (server.getPlayerList().getPlayer(player.getUUID()) != null) server.getPlayerList().remove(player);
            channel.finishAndReleaseAll();
        }
        return report;
    }

    private static void verifyOfferings(ServerLevel level, ServerPlayer player, JsonObject report) {
        var rituals = level.registryAccess().registryOrThrow(VrilRegistries.RITUAL);
        var cleansing = rituals.getOptional(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "cleansing")).orElseThrow();
        var bowl = setup(level, player, cleansing, AgarthaMagic.WAYSHRINE.get());
        BlockPos pos = bowl.getBlockPos();
        var data = Spells.data(player);
        data.setCorruption(0.5F);
        data.setVril(data.maxVril());
        var staff = new ItemStack(AgarthaMagic.SPIRITWOOD_STAFF.get());
        var fruit = java.util.Arrays.stream(cleansing.extra().offeringAll().getFirst().item().getItems()).findFirst().orElseThrow().getItem();
        var moonglass = java.util.Arrays.stream(cleansing.extra().offeringAll().getLast().item().getItems()).findFirst().orElseThrow().getItem();

        check(useBowl(level, player, pos, new ItemStack(Items.STICK, 2)) == 1, "spare offering did not fit");
        for (int i = 0; i < 3; i++) {
            check(useBowl(level, player, pos, new ItemStack(fruit, 2)) == 1, "lanternfruit did not fit");
        }
        check(useBowl(level, player, pos, new ItemStack(moonglass, 2)) == 1, "moonglass did not fit");
        useBowl(level, player, pos, staff);
        check(!bowl.running(), "Cleansing started with only three Lanternfruit");
        check(useBowl(level, player, pos, new ItemStack(fruit, 2)) == 1, "fourth Lanternfruit did not fit");

        var saved = bowl.saveWithFullMetadata(level.registryAccess());
        var loaded = (OfferingBowlBlockEntity) BlockEntity.loadStatic(pos, bowl.getBlockState(), saved, level.registryAccess());
        check(loaded != null && loaded.stacks().size() == 3 && cleansing.offeringMatches(loaded.stacks()),
                "mixed offerings did not survive saving");
        useBowl(level, player, pos, staff);
        check(bowl.running(), "Cleansing did not start with four Lanternfruit and Moonglass");
        finish(level, bowl, cleansing);
        check(Math.abs(data.corruption() - (0.5F - VrilBalance.CLEANSING_RITUAL)) < .001F, "Cleansing did not reduce corruption");
        check(bowl.stacks().size() == 1 && bowl.offering().is(Items.STICK), "Cleansing consumed the wrong items");
        useBowl(level, player, pos, ItemStack.EMPTY);
        check(bowl.stacks().isEmpty() && player.getInventory().countItem(Items.STICK) == 1, "empty hand did not retrieve the spare");
        report.addProperty("cleansing_consumed_mixed_offering", true);
        report.addProperty("saved_mixed_offering", true);
        report.addProperty("empty_hand_retrieved_offering", true);

        var wayshrine = AgarthaMagic.WAYSHRINE.get().defaultBlockState();
        level.setBlock(SITE, wayshrine, 3);
        for (int i = 0; i < VrilBalance.MAX_OFFERING; i++) {
            check(useBowl(level, player, pos, new ItemStack(Items.DIAMOND, 2)) == 1, "first Kindling offering did not fit");
        }
        check(useBowl(level, player, pos, new ItemStack(Items.DIAMOND, 2)) == 0, "first Kindling accepted too many rolls");
        useBowl(level, player, pos, ItemStack.EMPTY);
        level.setBlock(SITE, wayshrine.setValue(WayshrineBlock.LIMIT, 3).setValue(WayshrineBlock.KINDLINGS, 1), 3);
        check(useBowl(level, player, pos, new ItemStack(Items.DIAMOND, 2)) == 1
                && useBowl(level, player, pos, new ItemStack(Items.DIAMOND, 2)) == 0, "later Kindling did not keep its one-item limit");
        useBowl(level, player, pos, ItemStack.EMPTY);
        report.addProperty("kindling_roll_limits_preserved", true);

        var feeding = rituals.getOptional(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "feeding")).orElseThrow();
        var shards = java.util.Arrays.stream(feeding.offering().orElseThrow().getItems()).findFirst().orElseThrow().getItem();
        level.setBlock(SITE, AgarthaMagic.HOLLOW_ALTAR.get().defaultBlockState()
                .setValue(WayshrineBlock.LIMIT, 3).setValue(WayshrineBlock.KINDLINGS, 1), 3);
        check(useBowl(level, player, pos, new ItemStack(shards, 3)) == 1
                && useBowl(level, player, pos, new ItemStack(shards, 3)) == 1
                && feeding.offeringMatches(bowl.stacks()), "repeat Feeding could not accept two Hollowbone Shards");
        report.addProperty("repeat_feeding_accepts_two_shards", true);

        var binding = rituals.getOptional(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "binding")).orElseThrow();
        bowl = setup(level, player, binding, AgarthaMagic.WAYSHRINE.get());
        useBowl(level, player, pos, new ItemStack(Items.STICK, 2));
        useBowl(level, player, pos, new ItemStack(Items.ENDER_PEARL, 2));
        check(Component.translatable("message.agartha.ritual.bind.needs_wayfarer").equals(bowl.problem(level, binding, player, true)),
                "Binding used the spare item instead of the Ender Pearl");
        report.addProperty("binding_uses_matching_offering", true);
    }

    private static int useBowl(ServerLevel level, ServerPlayer player, BlockPos pos, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        int before = stack.getCount();
        check(player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND, hit).consumesAction(),
                "bowl interaction did not handle the click");
        return before - stack.getCount();
    }

    private static void verify(ServerLevel level, ServerPlayer player, JsonObject report, String name,
            ShrineType shrine, Block block) {
        Agartha.LOGGER.info("[SeedValidator] checking {}", name);
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, name);
        Ritual ritual = level.registryAccess().registryOrThrow(VrilRegistries.RITUAL).getOptional(id).orElseThrow();
        check(ritual.extra().focus().litShrine() == shrine, "ritual focuses on the wrong shrine");
        var data = Spells.data(player);
        data.setVril(0);
        OfferingBowlBlockEntity bowl = prepare(level, player, ritual, block);
        check(!bowl.tryBegin(player), "ritual accepted an empty Vril reserve");
        data.setVril(data.maxVril());
        float before = data.vril();
        check(bowl.tryBegin(player), "ritual failed to start");
        check(data.vril() == before, "ritual charged before travel");
        finish(level, bowl, ritual);
        BlockPos arrival = FactionHubs.arrival(level, shrine);
        check(arrival != null && player.blockPosition().equals(arrival), "player did not reach " + name);
        check(Math.abs(before - data.vril() - ritual.vrilCost()) < .001F, "incorrect Vril debit");
        check(bowl.stacks().isEmpty(), "offering was not consumed");
        check(data.ritualReadyAt(id.toString()) > level.getGameTime(), "cooldown was not set");
        if (shrine == ShrineType.STAR_LENS) {
            check(level.getBlockState(arrival.below()).is(Blocks.CHISELED_TUFF), "archive passage missed the terrace");
            BlockPos sky = useLift(level, player, arrival, 4);
            BlockPos surface = player.blockPosition();
            check(surface.getY() + 76 < arrival.getY(), "archive lift failed to descend");
            check(useLift(level, player, surface, 2).getY() == surface.getY(), "missing surface lift");
            check(player.blockPosition().equals(arrival), "archive lift failed to return to the terrace at " + sky);
            useBookcase(level, player, arrival);
            report.addProperty("archive_bookcase", true);
        }
        if (shrine == ShrineType.WAYSTONE) {
            var market = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                    .getOptional(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "waymeet")).orElseThrow();
            var start = level.structureManager().getStructureWithPieceAt(arrival, market);
            check(start.isValid() && start.getPieces().getFirst().getBoundingBox().getXSpan() == 49, "waymeet passage missed the full market");
            BlockPos outerRoad = arrival.east(20);
            check(FactionHubs.atDestination(level, shrine, outerRoad, arrival), "Waymeet outer road is outside the hub");
        }
        if (shrine == ShrineType.HOLLOW_ALTAR) {
            check(level.getBlockState(arrival.below()).is(Blocks.CHISELED_TUFF), "penitent passage missed the central refuge");
            var warren = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                    .getOptional(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "hollowed_warren")).orElseThrow();
            var start = level.structureManager().getStructureWithPieceAt(arrival, warren);
            var memorial = start.getPieces().stream().filter(WarrenModulePiece.class::isInstance)
                    .map(WarrenModulePiece.class::cast).filter(piece -> piece.module().equals("penitent_memorial"))
                    .findFirst().orElseThrow();
            check(FactionHubs.atDestination(level, shrine, memorial.at(7, 2, 9), arrival),
                    "the memorial altar is outside Penitent's Rest");
        }

        bowl = prepare(level, player, ritual, block);
        data.setVril(data.maxVril());
        check(!bowl.tryBegin(player), "ritual ignored cooldown");
        if (shrine == ShrineType.WAYSHRINE) {
            for (BlockPos p : BlockPos.spiralAround(arrival, 4, Direction.EAST, Direction.SOUTH)) {
                level.setBlock(p, Blocks.STONE.defaultBlockState(), 3);
            }
            data.setRitualReadyAt(id.toString(), 0);
            check(bowl.tryBegin(player), "blocked-destination ritual could not start");
            finish(level, bowl, ritual);
            check(player.blockPosition().distSqr(SITE) < 16 && data.vril() == before
                    && ritual.offeringMatches(bowl.stacks()) && data.ritualReadyAt(id.toString()) == 0,
                    "blocked arrival moved the player, took payment or started cooldown");
            report.addProperty("blocked_arrival_retains_payment", true);
        }
        report.addProperty(name, arrival.toShortString());
    }

    private static BlockPos useLift(ServerLevel level, ServerPlayer player, BlockPos arrival, int radius) {
        for (BlockPos pos : BlockPos.spiralAround(arrival, radius, Direction.EAST, Direction.SOUTH)) {
            if (!level.getBlockState(pos).is(Blocks.LODESTONE)) continue;
            BlockPos lift = pos.immutable();
            var hit = new BlockHitResult(Vec3.atCenterOf(lift), Direction.UP, lift, false);
            var event = new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, lift, hit);
            ArchiveLift.onUse(event);
            check(event.isCanceled(), "generated lodestone did not accept the lift interaction");
            return lift;
        }
        throw new IllegalStateException("no Archive lift at " + arrival.toShortString());
    }

    /** Open and shut the High Archive's bookcase from both sides, and leave it alone for a sneaking player. */
    private static void useBookcase(ServerLevel level, ServerPlayer player, BlockPos arrival) {
        var archive = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .getOptional(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "seeker_observatory")).orElseThrow();
        var piece = (net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece)
                level.structureManager().getStructureWithPieceAt(arrival, archive).getPieces().getFirst();
        boolean open = false;
        for (BlockPos local : ArchiveBookcase.BARRELS) {
            BlockPos barrel = ArchiveBookcase.at(piece, local);
            for (boolean sneaking : new boolean[] {true, false, false, false}) {
                player.setShiftKeyDown(sneaking);
                var event = new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, barrel,
                        new BlockHitResult(Vec3.atCenterOf(barrel), Direction.NORTH, barrel, false));
                ArchiveBookcase.onUse(event);
                check(event.isCanceled() != sneaking, "the bookcase barrel took the wrong click");
                if (!sneaking) open = !open;
                check(ArchiveBookcase.isOpen(level, piece) == open, "the bookcase did not move");
            }
        }
    }

    private static OfferingBowlBlockEntity prepare(ServerLevel level, ServerPlayer player, Ritual ritual, Block block) {
        var bowl = setup(level, player, ritual, block);
        for (var part : ritual.extra().offeringAll()) {
            var item = java.util.Arrays.stream(part.item().getItems()).findFirst().orElseThrow().getItem();
            for (int i = 0; i < part.count(); i++) {
                check(useBowl(level, player, bowl.getBlockPos(), new ItemStack(item, 2)) == 1, "offering did not fit");
            }
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return bowl;
    }

    private static OfferingBowlBlockEntity setup(ServerLevel level, ServerPlayer player, Ritual ritual, Block block) {
        level.getChunk(SITE);
        player.teleportTo(level, SITE.getX() + 0.5, SITE.getY() + 1, SITE.getZ() + 2.5,
                Set.of(), 0, 0);
        for (BlockPos p : BlockPos.betweenClosed(SITE.offset(-3, -1, -3), SITE.offset(3, -1, 3))) {
            level.setBlock(p, Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(p.above(), Blocks.AIR.defaultBlockState(), 3);
        }
        level.setBlock(SITE.above(), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(SITE, block.defaultBlockState().setValue(WayshrineBlock.LIT, true)
                .setValue(WayshrineBlock.KINDLINGS, 1).setValue(WayshrineBlock.LIMIT, 3), 3);
        BlockPos pos = SITE.above();
        level.setBlock(pos, AgarthaMagic.OFFERING_BOWL.get().defaultBlockState(), 3);
        var bowl = (OfferingBowlBlockEntity) level.getBlockEntity(pos);

        if (ritual.candles() > 0 || ritual.extra().candlesUnlit() > 0) {
            level.setBlock(SITE.north(2), Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 4)
                    .setValue(CandleBlock.LIT, ritual.candles() > 0), 3);
        }
        if (ritual.crystals() > 0) {
            var crystal = AgarthaBlocks.VRIL_CRYSTAL.get().defaultBlockState().setValue(VrilCrystalBlock.CHARGE, 4);
            level.setBlock(SITE.east(2), crystal, 3);
            level.setBlock(SITE.west(2), crystal, 3);
        }
        if (ritual.extra().lanterns() > 0) {
            for (Direction side : Direction.Plane.HORIZONTAL) level.setBlock(SITE.relative(side, 2), Blocks.LANTERN.defaultBlockState(), 3);
        }
        return bowl;
    }

    private static void finish(ServerLevel level, OfferingBowlBlockEntity bowl, Ritual ritual) {
        var ticker = AgarthaMagic.OFFERING_BOWL.get().getTicker(level, bowl.getBlockState(), AgarthaMagic.OFFERING_BOWL_ENTITY.get());
        for (int tick = 0; tick < ritual.duration(); tick++) {
            ticker.tick(level, bowl.getBlockPos(), bowl.getBlockState(), bowl);
        }
        check(!bowl.running(), "ritual did not finish");
    }

    private static void check(boolean condition, String reason) {
        if (!condition) throw new IllegalStateException(reason);
    }
}
