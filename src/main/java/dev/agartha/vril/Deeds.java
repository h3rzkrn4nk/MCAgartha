package dev.agartha.vril;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Glyphs learned by deeds ({@link Glyph.Source#DEED}), counted only once the glyph's Path is
 * awakened: Truesight after mining {@link #ORES_EACH} of each ore, Reveal after opening
 * {@link #CHESTS} containers that world generation filled.
 */
public final class Deeds {
    /** Truesight: this many of each ore kind. */
    public static final int ORES_EACH = 3;
    /** Reveal: this many world-generated containers opened. */
    public static final int CHESTS = 20;
    /** The ores Truesight asks for, with their common tags. */
    public static final List<String> ORE_KINDS = List.of("coal", "copper", "iron", "gold", "redstone", "lapis",
            "diamond", "emerald");
    private static final List<TagKey<Block>> ORE_TAGS = List.of(Tags.Blocks.ORES_COAL, Tags.Blocks.ORES_COPPER,
            Tags.Blocks.ORES_IRON, Tags.Blocks.ORES_GOLD, Tags.Blocks.ORES_REDSTONE, Tags.Blocks.ORES_LAPIS,
            Tags.Blocks.ORES_DIAMOND, Tags.Blocks.ORES_EMERALD);
    public static final String CHEST_KEY = "chests";

    private Deeds() {
    }

    public static String oreKey(String kind) {
        return "ore/" + kind;
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, BlockEvent.BreakEvent.class, e -> {
            if (e.getPlayer() instanceof ServerPlayer p && !p.isCreative()) mined(p, e.getState());
        });
    }

    /** Whether the deed teaching glyph {@code glyph} (by path) is done. */
    public static boolean done(VrilData data, String glyph) {
        return switch (glyph) {
            case "truesight" -> ORE_KINDS.stream().allMatch(k -> data.deed(oreKey(k)) >= ORES_EACH);
            case "reveal" -> data.deed(CHEST_KEY) >= CHESTS;
            default -> false;
        };
    }

    /** The ore kind of {@code state}, or null when it is none of {@link #ORE_KINDS}. */
    static String oreKind(BlockState state) {
        for (int i = 0; i < ORE_KINDS.size(); i++) if (state.is(ORE_TAGS.get(i))) return ORE_KINDS.get(i);
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (!id.getNamespace().equals(dev.agartha.Agartha.MOD_ID)) return null;
        // Agartha's stone variants carry the kind in their name ("vael_stone_iron_ore").
        for (String kind : ORE_KINDS) if (id.getPath().endsWith("_" + kind + "_ore")) return kind;
        return null;
    }

    private static void mined(ServerPlayer p, BlockState state) {
        VrilData data = Spells.data(p);
        if (!data.awakened(VrilPath.SEEKER) || done(data, "truesight")) return;
        String kind = oreKind(state);
        if (kind == null || data.deed(oreKey(kind)) >= ORES_EACH) return;
        int count = data.countDeed(oreKey(kind));
        if (count == ORES_EACH) {
            long kinds = ORE_KINDS.stream().filter(k -> data.deed(oreKey(k)) >= ORES_EACH).count();
            p.displayClientMessage(Component.translatable("message.agartha.deed.ore", Component.translatable(
                    "message.agartha.deed.ore." + kind), kinds, ORE_KINDS.size()), true);
        }
        if (done(data, "truesight")) Spells.grantUnlocked(p);
    }

    /** Loot was rolled for {@code p} (LootTableTriggerMixin): a world chest, barrel or minecart opened. */
    public static void lootGenerated(ServerPlayer p, ResourceKey<LootTable> table) {
        if (table == null || !table.location().getPath().startsWith("chests/")) return;
        VrilData data = Spells.data(p);
        if (!data.awakened(VrilPath.SEEKER) || done(data, "reveal")) return;
        int count = data.countDeed(CHEST_KEY);
        if (count % 5 == 0 && count < CHESTS) {
            p.displayClientMessage(Component.translatable("message.agartha.deed.chests", count, CHESTS), true);
        }
        if (done(data, "reveal")) Spells.grantUnlocked(p);
    }
}
