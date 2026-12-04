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

    private AgarthaAttachments() {
    }
}
