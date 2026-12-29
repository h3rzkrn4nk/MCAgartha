package dev.agartha.entity;

import dev.agartha.registry.AgarthaSounds;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.agartha.crossing.AgarthaAttachments;
import dev.agartha.registry.AgarthaEntities;
import dev.agartha.registry.AgarthaItems;
import dev.agartha.vril.VrilField;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Which whale answers a player's golden whistle. A whale that is far off, or in unloaded land, is
 * not fetched: one with its bond and tack arrives instead, and {@code serial} goes up so the one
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
    /** How far off and how high the called whale appears before it comes down. */
    private static final int AWAY = 80, ABOVE = 46;

    public static WhaleBond of(ServerPlayer player) {
        return player.getData(AgarthaAttachments.WHALE);
    }

    /** {@code whale} is now the player's: the whistle calls it, and they get one if they lack it. */
    static void claim(ServerPlayer player, SkyWhale whale) {
        WhaleBond bond = of(player);
        whale.setOwner(player.getUUID(), bond.serial());
        player.setData(AgarthaAttachments.WHALE,
                new WhaleBond(Optional.of(whale.getUUID()), bond.serial(), whale.harnessed(), java.util.List.of(), java.util.List.of()));
        if (player.getInventory().contains(new ItemStack(AgarthaItems.GOLDEN_WHISTLE.get()))) return;
        player.getInventory().placeItemBackInInventory(new ItemStack(AgarthaItems.GOLDEN_WHISTLE.get()));
        player.sendSystemMessage(Component.translatable("message.agartha.sky_whale.whistle_given"));
    }

    /** The whistle was blown. Returns the whale that is coming, or null with the reason said. */
    public static SkyWhale call(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        WhaleBond bond = of(player);
        String refusal = bond.whale().isEmpty() ? "no_whale"
                : !level.dimension().equals(VrilField.AGARTHA) ? "too_far"
                : !level.canSeeSky(player.blockPosition()) ? "no_sky" : null;
        level.playSound(null, player.blockPosition(), AgarthaSounds.cue("item.whale_whistle.blow"), SoundSource.PLAYERS, 2.0F, 1F);
        if (refusal != null) {
            player.displayClientMessage(Component.translatable("message.agartha.sky_whale." + refusal), true);
            return null;
        }
        double angle = player.getRandom().nextDouble() * Math.PI * 2;
        double x = player.getX() + Math.cos(angle) * AWAY, z = player.getZ() + Math.sin(angle) * AWAY;
        if (!level.isLoaded(BlockPos.containing(x, player.getY(), z))) {
            x = player.getX();
            z = player.getZ();
        }
        double y = Math.min(Math.max(level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) x, (int) z), player.getY())
                + ABOVE, level.getMaxBuildHeight() - 1 - 20);
        SkyWhale whale = level.getEntity(bond.whale().get()) instanceof SkyWhale found && found.isAlive() ? found : null;
        if (whale != null) {
            if (whale.isVehicle()) {
                player.displayClientMessage(Component.translatable("message.agartha.sky_whale.busy"), true);
                return null;
            }
            // Already close by: let it swim over.
            if (whale.distanceToSqr(player) > 150 * 150) whale.teleportTo(x, y, z);
        } else {
            whale = AgarthaEntities.SKY_WHALE.get().create(level);
            whale.moveTo(x, y, z, player.getRandom().nextFloat() * 360F, 0F);
            WhaleBond next = new WhaleBond(Optional.of(whale.getUUID()), bond.serial() + 1, bond.harnessed(),
                    java.util.List.of(), java.util.List.of());
            WhalePlots plots = WhalePlots.of(level.getServer());
            if (plots != null) plots.inherit(bond.whale().get(), whale.getUUID());
            player.setData(AgarthaAttachments.WHALE, next);
            whale.setOwner(player.getUUID(), next.serial());
            whale.restoreBond(bond.harnessed(), bond.deck(), bond.stores());
            level.addFreshEntity(whale);
        }
        whale.comeTo(player);
        player.displayClientMessage(Component.translatable("message.agartha.sky_whale.called"), true);
        return whale;
    }
}
