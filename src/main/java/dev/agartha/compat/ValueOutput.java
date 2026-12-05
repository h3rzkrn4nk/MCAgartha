package dev.agartha.compat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;

/** Codec-aware writer for the 1.21.1 compound-tag persistence API. */
public final class ValueOutput {
    public final CompoundTag tag;
    public final HolderLookup.Provider registries;
    private final DynamicOps<Tag> ops;
    public ValueOutput(CompoundTag tag, HolderLookup.Provider registries) {
        this.tag = tag;
        this.registries = registries;
        this.ops = registries.createSerializationContext(NbtOps.INSTANCE);
    }
    public <T> void store(String key, Codec<T> codec, T value) {
        tag.put(key, codec.encodeStart(ops, value).getOrThrow());
    }
    public <T> void storeNullable(String key, Codec<T> codec, T value) {
        if (value != null) store(key, codec, value);
    }
    public <T> TypedOutputList<T> list(String key, Codec<T> codec) {
        ListTag values = new ListTag();
        tag.put(key, values);
        return new TypedOutputList<>(values, codec, ops);
    }
    public record TypedOutputList<T>(ListTag values, Codec<T> codec, DynamicOps<Tag> ops) {
        public void add(T value) { values.add(codec.encodeStart(ops, value).getOrThrow()); }
    }
    public void putString(String key, String value) { tag.putString(key, value); }
    public void putInt(String key, int value) { tag.putInt(key, value); }
    public void putLong(String key, long value) { tag.putLong(key, value); }
    public void putFloat(String key, float value) { tag.putFloat(key, value); }
    public void putDouble(String key, double value) { tag.putDouble(key, value); }
    public void putBoolean(String key, boolean value) { tag.putBoolean(key, value); }
}
