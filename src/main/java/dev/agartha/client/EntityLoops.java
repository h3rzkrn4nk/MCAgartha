package dev.agartha.client;

import dev.agartha.entity.SkyWhale;
import dev.agartha.entity.SpiritSkiff;
import dev.agartha.entity.VaelTidefarer;
import dev.agartha.entity.WhaleDeckPhysics;
import dev.agartha.registry.AgarthaSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** The sound of the great whale and the boats on the move, louder the faster they go. */
public final class EntityLoops extends AbstractTickableSoundInstance {
    private final Entity mover;
    /** Blocks a tick at which it is loudest. */
    private final double fullSpeed;
    private Vec3 lastPosition;

    private EntityLoops(Entity mover, String name, double fullSpeed) {
        super(AgarthaSounds.cue(name), mover.getSoundSource(), SoundInstance.createUnseededRandom());
        this.mover = mover;
        this.fullSpeed = fullSpeed;
        looping = true;
        delay = 0;
        volume = 0;
        lastPosition = mover.position();
        x = mover.getX();
        y = mover.getY();
        z = mover.getZ();
    }

    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide()) return;
        EntityLoops loop = switch (event.getEntity()) {
            case SkyWhale whale -> new EntityLoops(whale, "entity.sky_whale.swim", 0.4);
            case SpiritSkiff skiff -> new EntityLoops(skiff, "entity.spirit_skiff.glide", 0.4);
            case VaelTidefarer boat -> new EntityLoops(boat, "entity.vael_tidefarer.sailing", 0.5);
            default -> null;
        };
        if (loop != null) Minecraft.getInstance().getSoundManager().queueTickingSound(loop);
    }

    @Override
    public void tick() {
        if (mover.isRemoved()) {
            stop();
            return;
        }
        Vec3 position = mover.position();
        double speed = mover instanceof SkyWhale ? position.distanceTo(lastPosition)
                : Math.hypot(position.x - lastPosition.x, position.z - lastPosition.z);
        lastPosition = position;
        // The detached camera can be farther from the whale than the swim sound carries.
        // Keep the sound with its riders, but measure speed from the whale itself.
        if (mover instanceof SkyWhale whale) {
            Minecraft client = Minecraft.getInstance();
            Entity viewer = client.getCameraEntity();
            if (viewer != null && (viewer.getVehicle() == whale || WhaleDeckPhysics.under(viewer) == whale)) {
                position = client.gameRenderer.getMainCamera().position();
            }
        }
        x = position.x;
        y = position.y;
        z = position.z;
        // A boat on dry land or dragged by a teleport makes no wash.
        boolean moving = mover instanceof SkyWhale || mover.isInWater();
        float goal = moving && speed < 5 ? (float) Mth.clamp(speed / fullSpeed, 0, 1) : 0;
        volume = Mth.lerp(0.1F, volume, goal);
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public boolean canPlaySound() {
        return !mover.isSilent();
    }
}
