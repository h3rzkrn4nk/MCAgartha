package dev.agartha.network;

import dev.agartha.Agartha;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server-to-client: opens the list of lit shrines to travel to from {@code from} (26.1 sends a vanilla dialog instead). */
public record ShrineTravelPayload(BlockPos from, List<Goal> goals) implements CustomPacketPayload {
    /** One shrine: its button's text and tooltip. */
    public record Goal(BlockPos pos, Component label, Component tooltip) {
        static final StreamCodec<RegistryFriendlyByteBuf, Goal> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Goal::pos,
                ComponentSerialization.STREAM_CODEC, Goal::label,
                ComponentSerialization.STREAM_CODEC, Goal::tooltip,
                Goal::new);
    }

    public static final Type<ShrineTravelPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "shrine_travel"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShrineTravelPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, ShrineTravelPayload::from,
            Goal.STREAM_CODEC.apply(ByteBufCodecs.list()), ShrineTravelPayload::goals,
            ShrineTravelPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
