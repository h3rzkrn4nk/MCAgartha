package dev.agartha.compat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;

/** Codec-aware reader for the 1.21.1 compound-tag persistence API. */
public final class ValueInput {
    public final CompoundTag tag;
    public final HolderLookup.Provider registries;
    private final DynamicOps<Tag> ops;
    public ValueInput(CompoundTag tag, HolderLookup.Provider registries) {
        this.tag = tag;
        this.registries = registries;
        this.ops = registries.createSerializationContext(NbtOps.INSTANCE);
    }
    public <T> Optional<T> read(String key, Codec<T> codec) {
        Tag value = tag.get(key);
        return value == null ? Optional.empty() : codec.parse(ops, value).result();
    }
    public <T> List<T> listOrEmpty(String key, Codec<T> codec) {
        return read(key, codec.listOf()).orElse(List.of());
    }
    public Optional<String> getString(String key) {
        return tag.contains(key, Tag.TAG_STRING) ? Optional.of(tag.getString(key)) : Optional.empty();
    }
    public String getStringOr(String key, String fallback) { return tag.contains(key, Tag.TAG_STRING) ? tag.getString(key) : fallback; }
    public int getIntOr(String key, int fallback) { return tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getInt(key) : fallback; }
    public long getLongOr(String key, long fallback) { return tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getLong(key) : fallback; }
    public float getFloatOr(String key, float fallback) { return tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getFloat(key) : fallback; }
    public double getDoubleOr(String key, double fallback) { return tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getDouble(key) : fallback; }
    public boolean getBooleanOr(String key, boolean fallback) { return tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getBoolean(key) : fallback; }
}
