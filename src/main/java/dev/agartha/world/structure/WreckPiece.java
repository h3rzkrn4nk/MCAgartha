package dev.agartha.world.structure;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockRotProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.loot.LootTable;

/** One hull of a {@link WreckStructure}: a vanilla shipwreck template with Agartha loot. */
public final class WreckPiece extends TemplateStructurePiece {
    /** The loot of the three marked chests: stores, the journal (the map chest) and the captain's. */
    public record Loot(ResourceKey<LootTable> supply, ResourceKey<LootTable> journal, ResourceKey<LootTable> treasure) {
        private static final Codec<ResourceKey<LootTable>> KEY = ResourceKey.codec(Registries.LOOT_TABLE);
        public static final Codec<Loot> CODEC = RecordCodecBuilder.create(i -> i.group(
                KEY.fieldOf("supply").forGetter(Loot::supply),
                KEY.fieldOf("journal").forGetter(Loot::journal),
                KEY.fieldOf("treasure").forGetter(Loot::treasure)
        ).apply(i, Loot::new));

        ResourceKey<LootTable> forMarker(String marker) {
            return switch (marker) {
                case "supply_chest" -> supply;
                case "map_chest" -> journal;
                case "treasure_chest" -> treasure;
                default -> null;
            };
        }
    }

    /** Vanilla's pivot for the shipwreck templates. */
    private static final BlockPos PIVOT = new BlockPos(4, 0, 15);
    /** How much of an echo hull is left. */
    private static final float ECHO_INTEGRITY = 0.45F;

    private final Loot loot;
    private final Optional<ResourceKey<StructureProcessorList>> processors;
    private final boolean echo;

    WreckPiece(StructureTemplateManager manager, ResourceLocation template, BlockPos position, Rotation rotation, Loot loot,
            Optional<Holder<StructureProcessorList>> processors, boolean echo) {
        super(AgarthaStructures.WRECK_PIECE.get(), 0, manager, template, template.toString(),
                settings(rotation, processors.map(Holder::value), echo), position);
        this.loot = loot;
        this.processors = processors.flatMap(Holder::unwrapKey);
        this.echo = echo;
    }

    public WreckPiece(StructurePieceSerializationContext context, CompoundTag tag) {
        super(AgarthaStructures.WRECK_PIECE.get(), tag, context.structureTemplateManager(), location -> settings(
                tag.contains("Rot") ? Rotation.valueOf(tag.getString("Rot")) : Rotation.NONE,
                processorList(context.registryAccess(), tag.getString("Processors")),
                tag.getBoolean("Echo")));
        this.loot = Loot.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag.get("Loot")).getOrThrow();
        String processors = tag.getString("Processors");
        this.processors = processors.isEmpty() ? Optional.empty()
                : Optional.of(ResourceKey.create(Registries.PROCESSOR_LIST, ResourceLocation.parse(processors)));
        this.echo = tag.getBoolean("Echo");
    }

    private static Optional<StructureProcessorList> processorList(HolderLookup.Provider registries, String id) {
        if (id.isEmpty()) return Optional.empty();
        return registries.lookupOrThrow(Registries.PROCESSOR_LIST)
                .get(ResourceKey.create(Registries.PROCESSOR_LIST, ResourceLocation.parse(id))).map(Holder::value);
    }

    private static StructurePlaceSettings settings(Rotation rotation, Optional<StructureProcessorList> processors, boolean echo) {
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rotation).setMirror(Mirror.NONE)
                .setRotationPivot(PIVOT).addProcessor(BlockIgnoreProcessor.STRUCTURE_AND_AIR);
        processors.ifPresent(list -> list.list().forEach(settings::addProcessor));
        if (echo) {
            // A broken copy, its chests gone: only the real hull holds anything.
            settings.addProcessor(new BlockIgnoreProcessor(java.util.List.of(net.minecraft.world.level.block.Blocks.CHEST)));
            settings.addProcessor(new BlockRotProcessor(ECHO_INTEGRITY));
        }
        return settings;
    }

    /** Sets the template's bottom at {@code y}. */
    void moveTo(int y) {
        move(0, y - templatePosition.getY(), 0);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putString("Rot", placeSettings.getRotation().name());
        tag.put("Loot", Loot.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, loot).getOrThrow());
        processors.ifPresent(key -> tag.putString("Processors", key.location().toString()));
        tag.putBoolean("Echo", echo);
    }

    @Override
    protected void handleDataMarker(String marker, BlockPos position, ServerLevelAccessor level, RandomSource random,
            BoundingBox chunkBox) {
        if (echo) return; // the echo is empty
        ResourceKey<LootTable> table = loot.forMarker(marker);
        if (table != null && chunkBox.isInside(position.below())) {
            RandomizableContainer.setBlockEntityLootTable(level, random, position.below(), table);
        }
    }
}
