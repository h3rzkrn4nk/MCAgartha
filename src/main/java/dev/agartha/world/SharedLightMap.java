package dev.agartha.world;

import it.unimi.dsi.fastutil.HashCommon;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.objects.ObjectCollection;
import java.util.Arrays;
import java.util.Map;

/**
 * The light of every loaded section, by section key, with a cheap {@link #clone}. Minecraft clones this map after every batch
 * of light updates, so that other threads can read it while the light engine works on. In Agartha, 48 sections high, a plain
 * copy is several megabytes at a high render distance, several times a tick, and arrays of that size make the garbage
 * collector stop the game more often.
 *
 * <p>Here the sections lie in shards by chunk column. A clone shares them all, and either side copies a shard before it first
 * writes to it. A clone that is only read may be read by any thread once it is published safely, as with the plain map.
 */
public final class SharedLightMap<V> extends Long2ObjectOpenHashMap<V> {
    private static final int SHARDS = 1024;

    private final Long2ObjectOpenHashMap<V>[] shards;
    /** The shards that no clone shares. */
    private final boolean[] own = new boolean[SHARDS];
    private int count;

    @SuppressWarnings("unchecked")
    public SharedLightMap() {
        super(0);
        shards = new Long2ObjectOpenHashMap[SHARDS];
    }

    public SharedLightMap(Long2ObjectOpenHashMap<V> entries) {
        this();
        entries.long2ObjectEntrySet().fastForEach(e -> put(e.getLongKey(), e.getValue()));
    }

    private SharedLightMap(SharedLightMap<V> other) {
        super(0);
        shards = other.shards.clone();
        count = other.count;
        defRetValue = other.defRetValue;
    }

    /** The lowest 20 bits of a section key are its height. */
    private static int shard(long key) {
        return (int) HashCommon.mix(key >>> 20) & SHARDS - 1;
    }

    private Long2ObjectOpenHashMap<V> writable(int index) {
        var shard = shards[index];
        if (!own[index]) {
            shards[index] = shard = shard == null ? new Long2ObjectOpenHashMap<>() : shard.clone();
            own[index] = true;
        }
        return shard;
    }

    @Override
    public V get(long key) {
        var shard = shards[shard(key)];
        V value = shard == null ? null : shard.get(key);
        return value == null ? defRetValue : value;
    }

    @Override
    public boolean containsKey(long key) {
        var shard = shards[shard(key)];
        return shard != null && shard.containsKey(key);
    }

    @Override
    public V put(long key, V value) {
        var shard = writable(shard(key));
        int before = shard.size();
        V old = shard.put(key, value);
        count += shard.size() - before;
        return old == null ? defRetValue : old;
    }

    @Override
    public V remove(long key) {
        int index = shard(key);
        if (shards[index] == null || !shards[index].containsKey(key)) return defRetValue;
        count--;
        return writable(index).remove(key);
    }

    @Override
    public SharedLightMap<V> clone() {
        Arrays.fill(own, false);
        return new SharedLightMap<>(this);
    }

    @Override
    public int size() {
        return count;
    }

    @Override
    public boolean isEmpty() {
        return count == 0;
    }

    @Override
    public void clear() {
        Arrays.fill(shards, null);
        Arrays.fill(own, false);
        count = 0;
    }

    @Override
    public void putAll(Map<? extends Long, ? extends V> entries) {
        entries.forEach((key, value) -> put(key.longValue(), value));
    }

    /** Minecraft never walks this map. Should a mod do so, it gets a plain copy, for reading. */
    private Long2ObjectOpenHashMap<V> plain() {
        var all = new Long2ObjectOpenHashMap<V>(count);
        for (var shard : shards) if (shard != null) all.putAll(shard);
        return all;
    }

    @Override
    public Long2ObjectMap.FastEntrySet<V> long2ObjectEntrySet() {
        return plain().long2ObjectEntrySet();
    }

    @Override
    public LongSet keySet() {
        return plain().keySet();
    }

    @Override
    public ObjectCollection<V> values() {
        return plain().values();
    }
}
