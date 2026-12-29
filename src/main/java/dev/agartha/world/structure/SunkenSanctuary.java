package dev.agartha.world.structure;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.Agartha;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.vril.OfferingBowlBlockEntity;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * The Sunken Sanctuary's offering ritual. The currents lead up into the roof shrine, whose
 * Offering Bowls open the hall when they hold four different kinds of sea gift between them.
 * The gifts are taken and the Vael stone capping the two currents into the hall crumbles.
 */
public final class SunkenSanctuary {
    static final ResourceKey<Structure> SANCTUARY =
            ResourceKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "sunken_sanctuary"));
    private static final TagKey<Item> SEA_GIFTS =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "sea_gifts"));
    private static final int REQUIRED_GIFTS = 4;

    private SunkenSanctuary() {}

    private static StructureStart startAt(ServerLevel level, BlockPos pos) {
        var holder = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(SANCTUARY).orElse(null);
        if (holder == null) return StructureStart.INVALID_START;
        return level.structureManager().getStructureWithPieceAt(pos, holder.value());
    }

    /** Whether a bowl in a Sunken Sanctuary holds one of the sea's gifts (the bowl glows for it). */
    public static boolean holdsGift(ServerLevel level, BlockPos bowlPos, List<net.minecraft.world.item.ItemStack> stacks) {
        return stacks.stream().anyMatch(stack -> stack.is(SEA_GIFTS)) && startAt(level, bowlPos).isValid();
    }

    /** Called after an item is laid in an Offering Bowl. Opens the seals if this completes the offering. */
    public static void onOffering(ServerLevel level, BlockPos bowlPos) {
        StructureStart start = startAt(level, bowlPos);
        if (!start.isValid()) return;
        BoundingBox box = BoundingBox.encapsulatingBoxes(start.getPieces().stream()
                .map(StructurePiece::getBoundingBox).toList()).orElseThrow();
        var gifts = new LinkedHashMap<Item, OfferingBowlBlockEntity>();
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (level.getBlockEntity(pos) instanceof OfferingBowlBlockEntity bowl && !bowl.running()) {
                for (var stack : bowl.stacks()) {
                    if (stack.is(SEA_GIFTS)) gifts.putIfAbsent(stack.getItem(), bowl);
                }
            }
        }
        if (gifts.size() < REQUIRED_GIFTS) return;
        List<BlockPos> seals = seals(level, box);
        if (seals.isEmpty()) return; // already open
        int remaining = REQUIRED_GIFTS;
        for (var gift : gifts.entrySet()) {
            OfferingBowlBlockEntity bowl = gift.getValue();
            bowl.consumeOfferings(stack -> stack.is(gift.getKey()), 1);
            BlockPos p = bowl.getBlockPos();
            level.sendParticles(ParticleTypes.BUBBLE_POP, p.getX() + 0.5, p.getY() + 0.6, p.getZ() + 0.5, 12, 0.2, 0.2, 0.2, 0.02);
            if (--remaining == 0) break;
        }
        for (BlockPos seal : seals) {
            level.levelEvent(2001, seal, Block.getId(level.getBlockState(seal)));
            level.setBlock(seal, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, seal.getX() + 0.5, seal.getY() + 0.5, seal.getZ() + 0.5,
                    8, 0.3, 0.3, 0.3, 0.05);
        }
        level.playSound(null, bowlPos, AgarthaSounds.cue("block.atlantis.unlock"), SoundSource.BLOCKS, 1F, 1F);
        level.playSound(null, seals.getFirst(), AgarthaSounds.cue("block.puzzle.door"), SoundSource.BLOCKS, 1F, 1F);
        for (ServerPlayer player : level.players()) {
            if (box.inflatedBy(8).isInside(player.blockPosition())) {
                player.displayClientMessage(Component.translatable("message.agartha.sunken_sanctuary.opened"), true);
            }
        }
    }

    /** The seals: Vael stone set directly over a current. They cap the two currents up into the hall. */
    static List<BlockPos> seals(ServerLevel level, BoundingBox box) {
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY() + 1, box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            BlockState state = level.getBlockState(pos);
            if (isSeal(state) && level.getBlockState(pos.below()).is(Blocks.BUBBLE_COLUMN)) out.add(pos.immutable());
        }
        return out;
    }

    /** For validation: how many seal blocks stand in the site. */
    public static int sealCount(ServerLevel level, BoundingBox box) {
        return seals(level, box).size();
    }

    static boolean isSeal(BlockState state) {
        return state.is(AgarthaBlocks.VAEL_BRICKS.get()) || state.is(AgarthaBlocks.VAEL_STONE_MOSSY.get())
                || state.is(AgarthaBlocks.VAEL_CARVED_STONE.get());
    }
}
