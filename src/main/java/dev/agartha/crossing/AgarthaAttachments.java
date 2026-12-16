package dev.agartha.crossing;

import dev.agartha.Agartha;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class AgarthaAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Agartha.MOD_ID);
    public static final java.util.function.Supplier<AttachmentType<CrossingAttachment>> CROSSING =
            ATTACHMENTS.register("crossing", () ->
                    AttachmentType.serializable(CrossingAttachment::new).copyOnDeath().build());
    /** Vril magic state: saved, kept on death, synced to its own player only. */
    public static final java.util.function.Supplier<AttachmentType<dev.agartha.vril.VrilData>> VRIL =
            ATTACHMENTS.register("vril", () ->
                    AttachmentType.serializable(dev.agartha.vril.VrilData::new).copyOnDeath()
                            .sync((holder, to) -> holder == to, dev.agartha.vril.VrilData.STREAM_CODEC)
                            .build());
    /** The Wayfarer's Satchel: saved, kept on death, never synced (its menu syncs what it shows). */
    public static final java.util.function.Supplier<AttachmentType<dev.agartha.vril.SatchelData>> SATCHEL =
            ATTACHMENTS.register("satchel", () ->
                    AttachmentType.serializable(dev.agartha.vril.SatchelData::new).copyOnDeath().build());
    /** Adventure advancement counters, persisted across logout and death without client sync. */
    public static final java.util.function.Supplier<AttachmentType<dev.agartha.quest.AdventureProgress>> ADVENTURE =
            ATTACHMENTS.register("adventure", () -> AttachmentType.serializable(dev.agartha.quest.AdventureProgress::new)
                    .copyOnDeath().build());

    /** The sky whale that answers the player's golden whistle. */
    public static final java.util.function.Supplier<AttachmentType<dev.agartha.entity.WhaleBond>> WHALE =
            ATTACHMENTS.register("whale", () -> AttachmentType.builder(() -> dev.agartha.entity.WhaleBond.NONE)
                    .serialize(dev.agartha.entity.WhaleBond.CODEC).copyOnDeath().build());

    /** Fish shadows this player has stepped into; the whales only show themselves after a few. */
    public static final java.util.function.Supplier<AttachmentType<Integer>> SHADOWS_MET =
            ATTACHMENTS.register("shadows_met", () -> AttachmentType.builder(() -> 0)
                    .serialize(com.mojang.serialization.Codec.INT.fieldOf("count")).copyOnDeath().build());

    /** Quest progress and story choices. */
    public static final java.util.function.Supplier<AttachmentType<dev.agartha.quest.QuestLog>> QUESTS =
            ATTACHMENTS.register("quests", () -> AttachmentType.builder(() -> new dev.agartha.quest.QuestLog())
                    .serialize(dev.agartha.quest.QuestLog.CODEC).copyOnDeath().build());

    /** The UUID of the Spirit Skiff this player called last ("" for none); older Skiffs fade on their own. */
    public static final java.util.function.Supplier<AttachmentType<String>> ACTIVE_SKIFF =
            ATTACHMENTS.register("active_skiff", () ->
                    AttachmentType.builder(() -> "")
                            .serialize(com.mojang.serialization.Codec.STRING.fieldOf("skiff"), s -> !s.isEmpty())
                            .copyOnDeath().build());

    public static final java.util.function.Supplier<AttachmentType<dev.agartha.boss.DreamProgress>> DREAM =
            ATTACHMENTS.register("dream", () -> AttachmentType.serializable(dev.agartha.boss.DreamProgress::new)
                    .copyOnDeath().build());

    private AgarthaAttachments() {
    }
}
