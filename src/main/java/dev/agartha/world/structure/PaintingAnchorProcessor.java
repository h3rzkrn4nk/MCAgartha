package dev.agartha.world.structure;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/** Supplies the world-space attachment coordinates that 1.21.1 expects for imported paintings. */
public final class PaintingAnchorProcessor extends StructureProcessor {
    public static final MapCodec<PaintingAnchorProcessor> CODEC = MapCodec.unit(new PaintingAnchorProcessor());

    @Override
    public StructureTemplate.StructureEntityInfo processEntity(LevelReader world, BlockPos origin,
            StructureTemplate.StructureEntityInfo raw, StructureTemplate.StructureEntityInfo placed,
            StructurePlaceSettings settings, StructureTemplate template) {
        if (!placed.nbt.getString("id").equals("minecraft:painting")) return placed;
        CompoundTag tag = placed.nbt.copy();
        tag.putInt("TileX", placed.blockPos.getX());
        tag.putInt("TileY", placed.blockPos.getY());
        tag.putInt("TileZ", placed.blockPos.getZ());
        return new StructureTemplate.StructureEntityInfo(placed.pos, placed.blockPos, tag);
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return AgarthaStructures.PAINTING_ANCHOR.get();
    }
}
