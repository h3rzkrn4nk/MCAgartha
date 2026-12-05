package dev.agartha.compat;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.util.INBTSerializable;

/** Bridge player attachments to NeoForge 1.21.1's registry-aware NBT serializer. */
public interface ValueIOSerializable extends INBTSerializable<CompoundTag> {
    void serialize(ValueOutput output);
    void deserialize(ValueInput input);
    @Override
    default CompoundTag serializeNBT(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        serialize(new ValueOutput(tag, registries));
        return tag;
    }
    @Override
    default void deserializeNBT(HolderLookup.Provider registries, CompoundTag tag) {
        deserialize(new ValueInput(tag, registries));
    }
}
