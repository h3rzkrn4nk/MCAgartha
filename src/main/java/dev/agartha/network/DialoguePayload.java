package dev.agartha.network;

import dev.agartha.Agartha;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server-to-client: show a dialogue node from a Vael NPC (who, their words and the choices that
 * apply now), or, with {@code npc < 0} ({@link #CLOSE}), end the conversation.
 */
public record DialoguePayload(int npc, Component name, Optional<Component> title, ResourceLocation texture, Component text,
        List<Component> choices) implements CustomPacketPayload {
    public static final DialoguePayload CLOSE = new DialoguePayload(-1, Component.empty(), Optional.empty(),
            ResourceLocation.withDefaultNamespace("missingno"), Component.empty(), List.of());

    public static final Type<DialoguePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "dialogue"));

    private static final StreamCodec<RegistryFriendlyByteBuf, List<Component>> CHOICES =
            ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list(16));

    public static final StreamCodec<RegistryFriendlyByteBuf, DialoguePayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.npc + 1);
                ComponentSerialization.STREAM_CODEC.encode(buf, p.name);
                ComponentSerialization.OPTIONAL_STREAM_CODEC.encode(buf, p.title);
                ResourceLocation.STREAM_CODEC.encode(buf, p.texture);
                ComponentSerialization.STREAM_CODEC.encode(buf, p.text);
                CHOICES.encode(buf, p.choices);
            },
            buf -> new DialoguePayload(buf.readVarInt() - 1, ComponentSerialization.STREAM_CODEC.decode(buf),
                    ComponentSerialization.OPTIONAL_STREAM_CODEC.decode(buf), ResourceLocation.STREAM_CODEC.decode(buf),
                    ComponentSerialization.STREAM_CODEC.decode(buf), CHOICES.decode(buf)));

    public boolean isClose() {
        return npc < 0;
    }

    @Override
    public Type<DialoguePayload> type() {
        return TYPE;
    }
}
