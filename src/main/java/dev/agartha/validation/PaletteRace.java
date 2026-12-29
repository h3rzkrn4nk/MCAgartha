package dev.agartha.validation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.LongAdder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.MissingPaletteEntryException;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.Strategy;
import net.minecraft.world.level.chunk.UpgradeData;

/**
 * Checks the fixes for worlds that froze while generating (enabled with {@code agartha.validate.palettes}), with the
 * mixins as they load in a game: a thread reads chunk sections while another fills them with new blocks, as the light
 * engine and features do; and the light engine carries on after an update has failed.
 * {@code agartha.validate.palette_seconds} sets how long each palette size is hammered (20).
 */
final class PaletteRace {
    private static final int SECTIONS = 400, READERS = 2;

    private PaletteRace() {}

    static JsonObject run(ServerLevel level) {
        JsonObject out = new JsonObject();
        JsonArray problems = new JsonArray();
        // Up to 16 different blocks a section keeps them in a LinearPalette, up to 256 in a HashMapPalette.
        out.add("linear", hammer(15, problems));
        out.add("hash_map", hammer(200, problems));
        out.add("light", light(level, problems));
        out.add("problems", problems);
        return out;
    }

    private static JsonObject hammer(int values, JsonArray problems) {
        BlockState[] states = new BlockState[values + 1];
        int filled = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            if (filled <= values) states[filled++] = block.defaultBlockState();
        }
        Strategy<BlockState> strategy = Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY);
        AtomicReference<PalettedContainer<BlockState>[]> current = new AtomicReference<>();
        AtomicBoolean stop = new AtomicBoolean();
        AtomicInteger at = new AtomicInteger();
        LongAdder reads = new LongAdder(), missing = new LongAdder(), nulls = new LongAdder(), wrong = new LongAdder(), other = new LongAdder();
        Runnable reader = () -> {
            var random = java.util.concurrent.ThreadLocalRandom.current();
            while (!stop.get()) {
                var sections = current.get();
                if (sections == null) continue;
                int near = at.getPlain();
                for (int i = 0; i < 64; i++) {
                    int p = random.nextInt(values);
                    try {
                        BlockState state = sections[Math.min(SECTIONS - 1, near + (i & 1))].get(p & 15, p >> 8, p >> 4 & 15);
                        if (state == null) nulls.increment();
                        else if (state != states[0] && state != states[p + 1]) wrong.increment();
                    } catch (MissingPaletteEntryException e) {
                        missing.increment();
                    } catch (RuntimeException e) {
                        other.increment();
                    }
                }
                reads.add(64);
            }
        };
        Thread[] threads = new Thread[READERS];
        for (int i = 0; i < READERS; i++) {
            threads[i] = new Thread(reader, "Agartha palette reader " + i);
            threads[i].setDaemon(true);
            threads[i].start();
        }
        long writes = 0, end = System.nanoTime() + TimeUnit.SECONDS.toNanos(Integer.getInteger("agartha.validate.palette_seconds", 20));
        while (System.nanoTime() < end) {
            @SuppressWarnings("unchecked") PalettedContainer<BlockState>[] sections = new PalettedContainer[SECTIONS];
            for (int i = 0; i < SECTIONS; i++) sections[i] = new PalettedContainer<>(states[0], strategy);
            at.setPlain(0);
            current.set(sections);
            for (int i = 0; i < SECTIONS; i++) {
                at.setPlain(i);
                for (int p = 0; p < values; p++, writes++) sections[i].getAndSetUnchecked(p & 15, p >> 8, p >> 4 & 15, states[p + 1]);
            }
        }
        stop.set(true);
        try {
            for (Thread thread : threads) thread.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        JsonObject out = new JsonObject();
        out.addProperty("writes", writes);
        out.addProperty("reads", reads.sum());
        out.addProperty("missing_entry", missing.sum());
        out.addProperty("null", nulls.sum());
        out.addProperty("wrong_block", wrong.sum());
        out.addProperty("other_errors", other.sum());
        long bad = missing.sum() + nulls.sum() + wrong.sum() + other.sum();
        if (bad > 0) problems.add(bad + " bad reads of sections with " + values + " blocks while they were written to");
        return out;
    }

    /** Makes three light updates in a row fail, then expects the chunk that waits for them to be finished. */
    private static JsonObject light(ServerLevel level, JsonArray problems) {
        var engine = level.getChunkSource().getLightEngine();
        AtomicInteger failures = new AtomicInteger();
        // Far from anything that generates.
        ProtoChunk chunk = new ProtoChunk(new ChunkPos(1_500_000, 1_500_000), UpgradeData.EMPTY, level, level.palettedContainerFactory(), null) {
            @Override public LevelChunkSection[] getSections() {
                if (failures.getAndIncrement() < 3) throw new IllegalStateException("Agartha validation: a light update that fails on purpose");
                return super.getSections();
            }
        };
        failures.set(0);
        CompletableFuture<ChunkAccess> future = engine.initializeLight(chunk, false);
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
        while (!future.isDone() && System.nanoTime() < end) {
            engine.tryScheduleUpdate();
            java.util.concurrent.locks.LockSupport.parkNanos(1_000_000);
        }
        JsonObject out = new JsonObject();
        out.addProperty("failed_updates", Math.min(3, failures.get()));
        out.addProperty("finished", future.isDone());
        if (!future.isDone()) problems.add("the light engine stopped for good after a failed update");
        return out;
    }
}
