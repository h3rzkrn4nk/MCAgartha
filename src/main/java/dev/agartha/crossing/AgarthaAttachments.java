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

    private AgarthaAttachments() {
    }
}
