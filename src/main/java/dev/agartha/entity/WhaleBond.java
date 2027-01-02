package dev.agartha.entity;

import dev.agartha.registry.AgarthaSounds;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.agartha.crossing.AgarthaAttachments;
import dev.agartha.item.GoldenWhistleItem;
import dev.agartha.registry.AgarthaEntities;
import dev.agartha.registry.AgarthaItems;
import dev.agartha.vril.VrilField;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Which whale answers a player's golden whistle. When the whale is unloaded or dismissed,
 * one with its bond and tack arrives instead, and {@code serial} goes up so the one
 * left behind drifts away when it is next loaded. The new one takes over the old one's deck, plot and
 * all ({@link WhalePlots}); {@code deck} and {@code stores} are only read, from bonds saved before decks had plots.
 */
public record WhaleBond(Optional<UUID> whale, int serial, boolean harnessed, java.util.List<WhaleDeck.Cell> deck,
        java.util.List<WhaleDeck.Store> stores) {
    public static final WhaleBond NONE = new WhaleBond(Optional.empty(), 0, false, java.util.List.of(), java.util.List.of());
    public static final MapCodec<WhaleBond> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            UUIDUtil.CODEC.optionalFieldOf("whale").forGetter(WhaleBond::whale),
            Codec.INT.optionalFieldOf("serial", 0).forGetter(WhaleBond::serial),
            Codec.BOOL.optionalFieldOf("harnessed", false).forGetter(WhaleBond::harnessed),
            WhaleDeck.CODEC.optionalFieldOf("deck", java.util.List.of()).forGetter(WhaleBond::deck),
            WhaleDeck.STORES_CODEC.optionalFieldOf("stores", java.util.List.of()).forGetter(WhaleBond::stores)
    ).apply(i, WhaleBond::new));
    /** Height of a recalled whale above the caller or the terrain. */
    private static final int ABOVE = 46;

    public static WhaleBond of(ServerPlayer player) {
        return player.getData(AgarthaAttachments.WHALE);
    }

    /** Bond the player to the whale and give them a whistle if they lack one. */
    static void claim(ServerPlayer player, SkyWhale whale) {
        WhaleBond bond = of(player);
        whale.setOwner(player.getUUID(), bond.serial());
        player.setData(AgarthaAttachments.WHALE,
                new WhaleBond(Optional.of(whale.getUUID()), bond.serial(), whale.harnessed(), java.util.List.of(), java.util.List.of()));
        if (player.getInventory().contains(stack -> stack.is(AgarthaItems.GOLDEN_WHISTLE.get()))) return;
        player.getInventory().placeItemBackInInventory(new ItemStack(AgarthaItems.GOLDEN_WHISTLE.get()));
        player.sendSystemMessage(Component.translatable("message.agartha.sky_whale.whistle_given"));
    }

    /** Send the whale away without spilling the deck or breaking the bond. */
    public static void dismiss(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || player.isPassenger() || !GoldenWhistleItem.heldBy(player)) return;
        WhaleBond bond = of(player);
        if (bond.whale().isEmpty()) {
            player.sendOverlayMessage(Component.translatable("message.agartha.sky_whale.no_whale"));
            return;
        }
        ServerLevel level = player.level().getServer().getLevel(VrilField.AGARTHA);
        if (level == null || !(level.getEntity(bond.whale().get()) instanceof SkyWhale whale)
                || !whale.isAlive() || !whale.belongsTo(player, bond)) {
            player.sendOverlayMessage(Component.translatable("message.agartha.sky_whale.away"));
            return;
        }
        if (whale.occupied(level)) {
            player.sendOverlayMessage(Component.translatable("message.agartha.sky_whale.busy"));
            return;
        }
        player.setData(AgarthaAttachments.WHALE, whale.restingBond());
        whale.discard();
        player.sendOverlayMessage(Component.translatable("message.agartha.sky_whale.dismissed"));
    }

    /** Board the bonded whale where it is, or restore it in the sky if it is away. */
    public static SkyWhale call(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || player.isPassenger() || player.isSleeping()) return null;
        ServerLevel level = player.level();
        WhaleBond bond = of(player);
        String refusal = bond.whale().isEmpty() ? "no_whale"
                : !level.dimension().equals(VrilField.AGARTHA) ? "too_far"
                : !level.canSeeSky(player.blockPosition()) ? "no_sky" : null;
        level.playSound(null, player.blockPosition(), AgarthaSounds.cue("item.whale_whistle.blow"), SoundSource.PLAYERS, 2.0F, 1F);
        if (refusal != null) {
            player.sendOverlayMessage(Component.translatable("message.agartha.sky_whale." + refusal));
            return null;
        }
        SkyWhale whale = level.getEntity(bond.whale().get()) instanceof SkyWhale found && found.isAlive() ? found : null;
        if (whale != null) {
            if (whale.isVehicle() || !whale.belongsTo(player, bond)) {
                player.sendOverlayMessage(Component.translatable("message.agartha.sky_whale.busy"));
                return null;
            }
            if (whale.carries(player)) return null;
        } else {
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, player.getBlockX(), player.getBlockZ());
            double y = Math.min(Math.max(ground, player.getY()) + ABOVE, level.getMaxY() - 20);
            whale = AgarthaEntities.SKY_WHALE.get().create(level, EntitySpawnReason.EVENT);
            whale.snapTo(player.getX(), y, player.getZ(), player.getRandom().nextFloat() * 360F, 0F);
            WhaleBond next = new WhaleBond(Optional.of(whale.getUUID()), bond.serial() + 1, bond.harnessed(),
                    java.util.List.of(), java.util.List.of());
            whale.setOwner(player.getUUID(), next.serial());
            whale.restoreBond(bond.harnessed(), bond.deck(), bond.stores());
            if (!level.addFreshEntity(whale)) return null;
            WhalePlots plots = WhalePlots.of(level.getServer());
            if (plots != null) plots.inherit(bond.whale().get(), whale.getUUID());
            player.setData(AgarthaAttachments.WHALE, next);
        }
        return whale.boardByWhistle(player) ? whale : null;
    }
}
