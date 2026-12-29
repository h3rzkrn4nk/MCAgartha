package dev.agartha.boss;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.registry.AgarthaItems;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * What the bosses leave behind (docs/bosses/README.md, "Boss rewards"). Each of the four keepers of the
 * Sun-Song (the Sunwarden, the Guardian of the Threshold, the Hollow King and the Unsung Gale) gives up
 * its <b>verse</b>; a player carrying all four wakes the Black Sun's Avatar ({@link HeartOfTheSun}).
 * Each boss, the Avatar included, also leaves a <b>relic</b>, a Curios charm ({@link RelicEffects}),
 * once per player.
 */
public final class BossRewards {
    /** Persistent-data prefix: a relic already given, by boss. */
    static final String RELIC_TAG = "agartha_relic.";

    public enum Boss {
        SUNWARDEN, GUARDIAN, HOLLOW_KING, GALE, AVATAR;

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private BossRewards() {
    }

    /** The four verses, in the Sun-Song's order. */
    public static List<Item> verses() {
        return List.of(AgarthaItems.EMBER_VERSE.get(), AgarthaItems.THRESHOLD_VERSE.get(),
                AgarthaItems.HOLLOW_VERSE.get(), AgarthaItems.SKY_VERSE.get());
    }

    public static @org.jspecify.annotations.Nullable Item verse(Boss boss) {
        return switch (boss) {
            case SUNWARDEN -> AgarthaItems.EMBER_VERSE.get();
            case GUARDIAN -> AgarthaItems.THRESHOLD_VERSE.get();
            case HOLLOW_KING -> AgarthaItems.HOLLOW_VERSE.get();
            case GALE -> AgarthaItems.SKY_VERSE.get();
            case AVATAR -> null;
        };
    }

    public static Item relic(Boss boss) {
        return switch (boss) {
            case SUNWARDEN -> AgarthaItems.SUNWARDEN_SIGNET.get();
            case GUARDIAN -> AgarthaItems.THRESHOLD_WARD.get();
            case HOLLOW_KING -> AgarthaItems.HOLLOW_COURT_BRACELET.get();
            case GALE -> AgarthaItems.GALEFEATHER_CLOAK.get();
            case AVATAR -> AgarthaItems.CORONA_CHARM.get();
        };
    }

    /** How many different verses the player carries. */
    public static int verseCount(Player player) {
        int n = 0;
        for (Item verse : verses()) if (player.getInventory().contains(stack -> stack.is(verse))) n++;
        return n;
    }

    public static boolean hasAllVerses(Player player) {
        return verseCount(player) == verses().size();
    }

    /**
     * A victory over {@code boss}: its verse, unless the player already carries one (a lost verse comes
     * back with the next win, so the finale can't be locked away), and its relic the first time.
     */
    /** Whether the player has helped beat this boss: they got its relic, or they carry its verse. */
    public static boolean beaten(Player player, Boss boss) {
        if (player.getPersistentData().getBooleanOr(RELIC_TAG + boss.id(), false)) return true;
        Item verse = verse(boss);
        return verse != null && player.getInventory().contains(stack -> stack.is(verse));
    }

    public static void grant(ServerPlayer player, Boss boss) {
        Item verse = verse(boss);
        if (verse != null && !player.getInventory().contains(stack -> stack.is(verse))) {
            give(player, new ItemStack(verse));
            player.sendSystemMessage(Component.translatable("message.agartha.verse.gained",
                    new ItemStack(verse).getHoverName(), verseCount(player), verses().size()).withStyle(ChatFormatting.GOLD));
        }
        String tag = RELIC_TAG + boss.id();
        if (!player.getPersistentData().getBooleanOr(tag, false)) {
            player.getPersistentData().putBoolean(tag, true);
            Item relic = relic(boss);
            give(player, new ItemStack(relic));
            player.sendSystemMessage(Component.translatable("message.agartha.relic.gained", new ItemStack(relic).getHoverName())
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        player.level().playSound(null, player.blockPosition(), AgarthaSounds.cue("entity.boss.reward"), SoundSource.PLAYERS, 1F, 1F);
    }

    /** Into the inventory, or at the player's feet when it is full. */
    static void give(ServerPlayer player, ItemStack stack) {
        player.getInventory().placeItemBackInInventory(stack);
    }
}
