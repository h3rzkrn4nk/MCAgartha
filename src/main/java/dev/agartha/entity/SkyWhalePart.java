package dev.agartha.entity;

import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;

/**
 * One stretch of a whale's length, so that all of it can be touched: an entity this large would
 * otherwise only answer near its middle. Using or striking a part is using or striking the whale.
 */
public final class SkyWhalePart extends PartEntity<SkyWhale> {
    /** How far ahead of the whale's middle it sits (negative toward the tail). */
    final double ahead;
    private final EntityDimensions size;

    SkyWhalePart(SkyWhale whale, double ahead, float width, float height) {
        super(whale);
        this.ahead = ahead;
        this.size = EntityDimensions.fixed(width, height);
        refreshDimensions();
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 at) {
        return getParent().interact(player, hand, at);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return getParent().hurtServer(level, source, amount);
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean is(net.minecraft.world.entity.Entity other) {
        return this == other || getParent() == other;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return size;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity entity) {
        throw new UnsupportedOperationException();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
