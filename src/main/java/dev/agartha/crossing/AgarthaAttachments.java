package dev.agartha.crossing;

import dev.agartha.Agartha;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class AgarthaAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Agartha.MOD_ID);
    /** Mirrors the world's confirmed ending to the local player for sky rendering. */
    public static final java.util.function.Supplier<AttachmentType<String>> SUN_ENDING =
            ATTACHMENTS.register("sun_ending", () -> AttachmentType.builder(() -> "")
                    .sync((holder, to) -> holder == to, net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8).build());

    /** Mirrors the world's sun stage (SunStages: how many of the Sun's wardens have fallen) to the local player. */
    public static final java.util.function.Supplier<AttachmentType<Integer>> SUN_STAGE =
            ATTACHMENTS.register("sun_stage", () -> AttachmentType.builder(() -> 0)
                    .sync((holder, to) -> holder == to, net.minecraft.network.codec.ByteBufCodecs.VAR_INT).build());

    /** Variant rank, saved with the animal and visible to every tracking client. */
    public static final java.util.function.Supplier<AttachmentType<Integer>> CREATURE_CORRUPTION =
            ATTACHMENTS.register("creature_corruption", () -> AttachmentType.builder(() -> 0)
                    .serialize(com.mojang.serialization.Codec.INT.fieldOf("rank"))
                    .sync(net.minecraft.network.codec.ByteBufCodecs.VAR_INT).build());
    public static final java.util.function.Supplier<AttachmentType<dev.agartha.entity.CorruptedCreatures.Budget>> CORRUPTION_BUDGET =
            ATTACHMENTS.register("corruption_budget", () -> AttachmentType.builder(dev.agartha.entity.CorruptedCreatures.Budget::new).build());

    /** Transient arena animation, sent to tracking clients on pose changes. */
    public static final java.util.function.Supplier<AttachmentType<dev.agartha.boss.BossPose>> BOSS_POSE =
            ATTACHMENTS.register("boss_pose", () -> AttachmentType.builder(() -> dev.agartha.boss.BossPose.NONE)
                    .sync(net.minecraft.network.codec.ByteBufCodecs.VAR_INT.map(
                            i -> dev.agartha.boss.BossPose.values()[i], dev.agartha.boss.BossPose::ordinal)).build());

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

    /** Rites this player has learned beyond the starters ({@link dev.agartha.vril.RitualKnowledge}). */
    public static final java.util.function.Supplier<AttachmentType<java.util.List<net.minecraft.resources.Identifier>>> KNOWN_RITUALS =
            ATTACHMENTS.register("known_rituals", () -> AttachmentType.<java.util.List<net.minecraft.resources.Identifier>>builder(
                    () -> java.util.List.of()).serialize(com.mojang.serialization.Codec.list(net.minecraft.resources.Identifier.CODEC)
                    .fieldOf("rituals")).copyOnDeath()
                    // The recipe viewer shows learned rites only.
                    .sync((holder, to) -> holder == to, net.minecraft.resources.Identifier.STREAM_CODEC.apply(
                            net.minecraft.network.codec.ByteBufCodecs.list())).build());

    /** Fish shadows this player has stepped into; the whales only show themselves after a few. */
    public static final java.util.function.Supplier<AttachmentType<Integer>> SHADOWS_MET =
            ATTACHMENTS.register("shadows_met", () -> AttachmentType.builder(() -> 0)
                    .serialize(com.mojang.serialization.Codec.INT.fieldOf("count")).copyOnDeath().build());

    /** What the journal's Biomes and Creatures tabs hold for this player ({@link dev.agartha.quest.FieldGuide}). */
    public static final java.util.function.Supplier<AttachmentType<java.util.List<String>>> FIELD_GUIDE =
            ATTACHMENTS.register("field_guide", () -> AttachmentType.<java.util.List<String>>builder(() -> java.util.List.of())
                    .serialize(dev.agartha.quest.FieldGuide.CODEC.fieldOf("found")).copyOnDeath().build());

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

    /** The world (Agartha or the Overworld) this player last entered the Nether from; absent until they do ({@link NetherLinks}). */
    public static final java.util.function.Supplier<AttachmentType<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>>> NETHER_ORIGIN =
            ATTACHMENTS.register("nether_origin", () -> AttachmentType.builder(() -> net.minecraft.world.level.Level.OVERWORLD)
                    .serialize(net.minecraft.resources.ResourceKey.codec(net.minecraft.core.registries.Registries.DIMENSION).fieldOf("world"))
                    .copyOnDeath().build());

    private AgarthaAttachments() {
    }
}
