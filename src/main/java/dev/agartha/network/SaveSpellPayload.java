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
 * Client-to-server: save a spell to one of the glyph wheel's slots (0-based), or clear the slot
 * with an empty list. The server validates the spell as it does a prepared one ({@link Spells#saveSlot}).
 */
public record SaveSpellPayload(int slot, List<ResourceLocation> glyphs) implements CustomPacketPayload {
    public static final Type<SaveSpellPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "save_spell"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SaveSpellPayload> STREAM_CODEC =
            StreamCodec.of(SaveSpellPayload::encode, SaveSpellPayload::decode);

    private static void encode(RegistryFriendlyByteBuf buf, SaveSpellPayload p) {
        buf.writeVarInt(p.slot);
        buf.writeVarInt(p.glyphs.size());
        p.glyphs.forEach(buf::writeResourceLocation);
    }

    private static SaveSpellPayload decode(RegistryFriendlyByteBuf buf) {
        int slot = buf.readVarInt();
        int size = buf.readVarInt();
        if (size < 0 || size > SpellGrammar.MAX_LENGTH) throw new IllegalArgumentException("Spell too long: " + size);
        List<ResourceLocation> glyphs = new ArrayList<>(size);
        for (int i = 0; i < size; i++) glyphs.add(buf.readResourceLocation());
        return new SaveSpellPayload(slot, List.copyOf(glyphs));
    }

    public static void handle(SaveSpellPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) Spells.saveSlot(player, payload.slot(), payload.glyphs());
    }

    @Override
    public Type<SaveSpellPayload> type() {
        return TYPE;
    }
}
