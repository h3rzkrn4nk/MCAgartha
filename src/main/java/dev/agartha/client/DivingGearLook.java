package dev.agartha.client;

import dev.agartha.item.DivingGear;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

/** A player's diving suit shows only while they are under water. An armor stand always shows it. */
final class DivingGearLook extends AvatarRenderStateModifier {
    static void register(RegisterRenderStateModifiersEvent event) {
        event.registerAvatarEntityModifier(new DivingGearLook());
    }

    @Override
    public <T extends Avatar & ClientAvatarEntity> void accept(T player, AvatarRenderState state) {
        if (player.isUnderWater()) return;
        state.headEquipment = shown(state.headEquipment);
        state.chestEquipment = shown(state.chestEquipment);
        state.legsEquipment = shown(state.legsEquipment);
        state.feetEquipment = shown(state.feetEquipment);
    }

    private static ItemStack shown(ItemStack worn) {
        return DivingGear.is(worn) ? ItemStack.EMPTY : worn;
    }
}
