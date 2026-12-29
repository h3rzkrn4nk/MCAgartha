package dev.agartha.mixin.client;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;

/** The burning rocks a volcano throws are seen from its foot and beyond; falling blocks usually vanish after 64 blocks. */
@Mixin(FallingBlockEntity.class)
abstract class FallingBlockEntityMixin extends Entity {
    private FallingBlockEntityMixin(EntityType<?> type, Level level) {
        super(type, level);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return isOnFire() ? distance < 256 * 256 : super.shouldRenderAtSqrDistance(distance);
    }
}
