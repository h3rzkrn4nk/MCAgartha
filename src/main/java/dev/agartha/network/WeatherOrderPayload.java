package dev.agartha.network;

import dev.agartha.Agartha;
import dev.agartha.world.weather.RegionalWeather;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server-to-client: {@code /agartha weather} overruled the schedule of one {@link RegionalWeather.Kind}. */
public record WeatherOrderPayload(int kind, boolean on, long until) implements CustomPacketPayload {
    public static final Type<WeatherOrderPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "weather_order"));
    public static final StreamCodec<ByteBuf, WeatherOrderPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, WeatherOrderPayload::kind,
            ByteBufCodecs.BOOL, WeatherOrderPayload::on,
            ByteBufCodecs.VAR_LONG, WeatherOrderPayload::until,
            WeatherOrderPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
