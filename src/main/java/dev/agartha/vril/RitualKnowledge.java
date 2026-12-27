package dev.agartha.vril;

import dev.agartha.Agartha;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.attachment.AttachmentType;

/**
 * Which rites a player has learned: the journal's Rituals tab writes those out in full and the rest
 * as unknown rites. Learning never gates a rite: a correct offering runs one the caster has not
 * learned, and performing it teaches it. Rite Scrolls ({@link dev.agartha.item.RiteScrollItem}),
 * sold by the faction elders and found in chests, teach one without performing it.
 */
public final class RitualKnowledge {
    /** Known from the start: the two rites the first steps need. */
    public static final Set<ResourceLocation> STARTERS = Set.of(id("kindling"), id("binding"));

    public static final Supplier<AttachmentType<List<ResourceLocation>>> KNOWN = dev.agartha.crossing.AgarthaAttachments.KNOWN_RITUALS;

    private RitualKnowledge() {}

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, path);
    }

    public static boolean knows(ServerPlayer player, ResourceLocation ritual) {
        return STARTERS.contains(ritual) || player.getData(KNOWN).contains(ritual);
    }

    /** Every rite the player knows, starters included. */
    public static List<ResourceLocation> known(ServerPlayer player) {
        List<ResourceLocation> all = new ArrayList<>(STARTERS);
        for (ResourceLocation id : player.getData(KNOWN)) if (!all.contains(id)) all.add(id);
        return all;
    }

    /** Teaches {@code ritual}; returns false if it was already known. Tells the player when it is new. */
    public static boolean learn(ServerPlayer player, ResourceLocation ritual) {
        if (knows(player, ritual)) return false;
        List<ResourceLocation> next = new ArrayList<>(player.getData(KNOWN));
        next.add(ritual);
        player.setData(KNOWN, List.copyOf(next));
        player.sendSystemMessage(Component.translatable("message.agartha.ritual.learned", name(ritual)));
        player.level().playSound(null, player.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.8F, 1.2F);
        return true;
    }

    /** Forgets every learned rite (the starters stay). For testing. */
    public static void forgetAll(ServerPlayer player) {
        player.setData(KNOWN, List.of());
    }

    public static Component name(ResourceLocation ritual) {
        return Component.translatable(ritual.toLanguageKey("ritual"));
    }
}
