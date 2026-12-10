package dev.agartha.mixin;

import dev.agartha.vril.Deeds;
import net.minecraft.advancements.critereon.LootTableTrigger;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A container's loot is rolled the first time a player opens it (chests, barrels and minecarts
 * placed by world generation): the moment the Seeker's Reveal deed counts it ({@link Deeds}).
 */
@Mixin(LootTableTrigger.class)
public abstract class LootTableTriggerMixin {
    @Inject(method = "trigger(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/resources/ResourceKey;)V", at = @At("HEAD"))
    private void agartha$countChest(ServerPlayer player, ResourceKey<LootTable> lootTable, CallbackInfo ci) {
        Deeds.lootGenerated(player, lootTable);
    }
}
