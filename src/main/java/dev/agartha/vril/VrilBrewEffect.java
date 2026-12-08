package dev.agartha.vril;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.InstantenousMobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.jspecify.annotations.Nullable;

/**
 * The instant brews (Focuses and Items.md, "Brews and foods"): the Dreamroot tonic, which marks
 * the nearest structure the drinker hasn't explored, and the Vril tonic, +20 Vril on the shared
 * Vril-food cooldown.
 */
public final class VrilBrewEffect extends InstantenousMobEffect {
    public enum Kind { DREAM_SIGHT, VRIL_SURGE }

    /** Structures the Dreamroot tonic can point to. */
    public static final TagKey<Structure> DREAM_SIGHT_TARGETS = TagKey.create(Registries.STRUCTURE,
            Identifier.fromNamespaceAndPath(dev.agartha.Agartha.MOD_ID, "dreamroot_tonic_targets"));
    /** How long the tonic's waypoint lasts, and how far it looks (in chunks: 1,000 blocks). */
    private static final int DREAM_MARK_TICKS = 12000, DREAM_RANGE_CHUNKS = 63;

    private final Kind kind;

    public VrilBrewEffect(Kind kind, int color) {
        super(MobEffectCategory.BENEFICIAL, color);
        this.kind = kind;
    }

    @Override
    public void applyInstantenousEffect(ServerLevel level, @Nullable Entity source, @Nullable Entity owner,
            LivingEntity mob, int amplification, double scale) {
        applyEffectTick(level, mob, amplification);
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplification) {
        if (!(mob instanceof ServerPlayer player)) return true;
        VrilData data = Spells.data(player);
        switch (kind) {
            case VRIL_SURGE -> VrilItemEvents.vrilFood(player, VrilBalance.VRIL_TONIC_VRIL);
            case DREAM_SIGHT -> {
                BlockPos found = level.findNearestMapStructure(DREAM_SIGHT_TARGETS, player.blockPosition(),
                        DREAM_RANGE_CHUNKS, false);
                if (found == null) {
                    player.sendSystemMessage(Component.translatable("message.agartha.brew.dream_sight.none"));
                } else {
                    BlockPos at = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, found);
                    data.addWaypoint(at.asLong(), level.getGameTime() + DREAM_MARK_TICKS, 12);
                    player.sendSystemMessage(Component.translatable("message.agartha.brew.dream_sight",
                            (int) Math.sqrt(at.distSqr(player.blockPosition()))));
                    Spells.sync(player);
                }
            }
        }
        return true;
    }
}
