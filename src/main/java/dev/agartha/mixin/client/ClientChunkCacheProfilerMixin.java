package dev.agartha.mixin.client;

import dev.agartha.Agartha;
import dev.agartha.world.WorldgenProfiler;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData.BlockEntityTagOutput;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientChunkCache.class)
public abstract class ClientChunkCacheProfilerMixin {
    static {
        Agartha.LOGGER.info("[AgarthaWorldgen] mixin injected ClientChunkCacheProfilerMixin");
    }

    @Inject(method = "replaceWithPacketData", at = @At("HEAD"))
    private void agartha$startChunkReceive(
        int chunkX,
        int chunkZ,
        FriendlyByteBuf buffer,
        Map<Heightmap.Types, long[]> heightmaps,
        Consumer<BlockEntityTagOutput> consumer,
        CallbackInfoReturnable<LevelChunk> cir
    ) {
        if (WorldgenProfiler.isEnabled()) agartha$receiveStart.set(System.nanoTime());
    }

    private final ThreadLocal<Long> agartha$receiveStart = new ThreadLocal<>();

    @Inject(method = "replaceWithPacketData", at = @At("RETURN"))
    private void agartha$finishChunkReceive(
        int chunkX,
        int chunkZ,
        FriendlyByteBuf buffer,
        Map<Heightmap.Types, long[]> heightmaps,
        Consumer<BlockEntityTagOutput> consumer,
        CallbackInfoReturnable<LevelChunk> cir
    ) {
        Long started = agartha$receiveStart.get();
        agartha$receiveStart.remove();
        if (WorldgenProfiler.isEnabled() && started != null) {
            WorldgenProfiler.recordClientChunkReceive(chunkX, chunkZ, System.nanoTime() - started);
        }
    }
}
