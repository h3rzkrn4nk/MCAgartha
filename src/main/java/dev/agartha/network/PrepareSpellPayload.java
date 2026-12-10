package dev.agartha.network;

import dev.agartha.Agartha;
import dev.agartha.vril.SpellGrammar;
import dev.agartha.vril.Spells;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client-to-server: the glyphs the player drew on the glyph wheel, in order. Ids only; the server
 * validates the spell against the player's known glyphs and the grammar ({@link Spells#prepare}).
 */
public record PrepareSpellPayload(List<ResourceLocation> glyphs) implements CustomPacketPayload {
    public static final Type<PrepareSpellPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "prepare_spell"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PrepareSpellPayload> STREAM_CODEC =
            StreamCodec.of(PrepareSpellPayload::encode, PrepareSpellPayload::decode);

    private static void encode(RegistryFriendlyByteBuf buf, PrepareSpellPayload p) {
        buf.writeVarInt(p.glyphs.size());
        p.glyphs.forEach(buf::writeResourceLocation);
    }

    private static PrepareSpellPayload decode(RegistryFriendlyByteBuf buf) {
        int size = buf.readVarInt();
        if (size < 0 || size > SpellGrammar.MAX_LENGTH) {
            throw new IllegalArgumentException("Spell too long: " + size);
        }
        List<ResourceLocation> glyphs = new ArrayList<>(size);
        for (int i = 0; i < size; i++) glyphs.add(buf.readResourceLocation());
        return new PrepareSpellPayload(List.copyOf(glyphs));
    }

    public static void handle(PrepareSpellPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;
        // The glyph wheel draws only with a focus to hand (a lesson dream lends its spells without one).
        if (!dev.agartha.item.VrilFocusItem.hasFocus(player) && !dev.agartha.boss.DreamLessons.castsWithoutFocus(player)) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.agartha.glyph_wheel.no_focus"), true);
            return;
        }
        Spells.prepare(player, payload.glyphs());
    }

    @Override
    public Type<PrepareSpellPayload> type() {
        return TYPE;
    }
}
