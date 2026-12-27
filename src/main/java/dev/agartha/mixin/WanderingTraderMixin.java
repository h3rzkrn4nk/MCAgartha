package dev.agartha.mixin;

import dev.agartha.Agartha;
import dev.agartha.npc.OverworldTraders;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A Wandering Trader met in Agartha carries Overworld goods ({@link OverworldTraders}). */
@Mixin(WanderingTrader.class)
public abstract class WanderingTraderMixin extends AbstractVillager {
    private WanderingTraderMixin(EntityType<? extends AbstractVillager> type, Level level) {
        super(type, level);
    }

    @Inject(method = "updateTrades", at = @At("HEAD"), cancellable = true)
    private void agartha$overworldGoods(ServerLevel level, CallbackInfo ci) {
        if (!level.dimension().equals(Agartha.AGARTHA_LEVEL)) return;
        var offers = getOffers();
        for (var set : OverworldTraders.WARES) addOffersFromTradeSet(level, offers, set);
        ci.cancel();
    }
}
