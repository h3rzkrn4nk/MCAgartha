package dev.agartha.network;

import dev.agartha.Agartha;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server-to-client: opens the box to name the lit shrine at {@code pos} in; {@code place} is its biome. */
public record ShrineNamePayload(BlockPos pos, Component place, String name) implements CustomPacketPayload {
    public static final Type<ShrineNamePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "shrine_name"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShrineNamePayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, ShrineNamePayload::pos,
            ComponentSerialization.STREAM_CODEC, ShrineNamePayload::place,
            ByteBufCodecs.STRING_UTF8, ShrineNamePayload::name,
            ShrineNamePayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
