package dev.agartha.network;

import dev.agartha.Agartha;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server-to-client: the player's journal entries ({@link dev.agartha.quest.Journal}). */
/** {@code hint} is the optional next-step nudge ({@link dev.agartha.quest.ProgressHint}); the client may hide it. */
/** {@code rituals} are the rites the player has learned; the journal writes the others as unknown rites. */
public record JournalPayload(List<Entry> entries, Component hint, List<ResourceLocation> rituals) implements CustomPacketPayload {
    public static final Type<JournalPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "journal"));

    /**
     * One journal entry: a chapter step (done or current) or a discovery. {@code detail} is the
     * longer page text read when the entry is opened; {@code progress} is a live count toward the
     * step (empty when the step has none, or is done).
     */
    public record Entry(Component title, Component description, Component detail, Component progress,
            ResourceLocation icon, int state) {
        public static final int DONE = 0, CURRENT = 1, FOUND = 2, QUEST_ACTIVE = 3, QUEST_DONE = 4,
                BIOME = 5, CREATURE = 6;

        static final StreamCodec<RegistryFriendlyByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
                ComponentSerialization.STREAM_CODEC, Entry::title,
                ComponentSerialization.STREAM_CODEC, Entry::description,
                ComponentSerialization.STREAM_CODEC, Entry::detail,
                ComponentSerialization.STREAM_CODEC, Entry::progress,
                ResourceLocation.STREAM_CODEC, Entry::icon,
                ByteBufCodecs.VAR_INT, Entry::state,
                Entry::new);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, JournalPayload> STREAM_CODEC = StreamCodec.composite(
            Entry.STREAM_CODEC.apply(ByteBufCodecs.list(512)), JournalPayload::entries,
            ComponentSerialization.STREAM_CODEC, JournalPayload::hint,
            ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list(256)), JournalPayload::rituals, JournalPayload::new);

    @Override
    public Type<JournalPayload> type() {
        return TYPE;
    }
}
