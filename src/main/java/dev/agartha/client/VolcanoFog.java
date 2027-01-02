package dev.agartha.client;

import dev.agartha.config.AgarthaConfig;
import dev.agartha.network.VolcanoFogPayload;
import dev.agartha.registry.AgarthaParticles;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * A waking volcano as seen and felt: the ash rising from its crater, the fog around its tip while it rumbles, and
 * the fountain of lava, the burning rocks and the shaking ground of the eruption, which blows the fog away.
 * Volcanic country is clear air otherwise.
 */
public final class VolcanoFog {
    public static final int COLOR = 0x5A4B46;
    /** How far one sees in the thick of it, in blocks. */
    private static final float VIEW = 24.0F;
    /** Most the ash can thicken or thin in a tick. */
    private static final float EASE = 0.005F;
    /** Ticks without word from the server after which a cloud starts to clear. */
    private static final int STALE = 40;
    /** Ticks after which it is forgotten: the last rocks have come down by then. */
    private static final int GONE = 200;
    /** How far from the crater the ground shakes, in blocks. */
    private static final double SHAKES = 260;

    private static final class Cloud {
        VolcanoFogPayload told;
        float strength;
        int silent;
    }

    private static final Map<BlockPos, Cloud> CLOUDS = new HashMap<>();
    private static ClientLevel level;

    private VolcanoFog() {
    }

    static void register(IEventBus modBus) {
        modBus.addListener(RegisterClientPayloadHandlersEvent.class, event -> event.register(VolcanoFogPayload.TYPE,
                (payload, context) -> context.enqueueWork(() -> onPayload(payload))));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> tick());
        // After the biome's own fog, before the sky takes the fog's colour.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, VolcanoFog::closeIn);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, VolcanoFog::tint);
        NeoForge.EVENT_BUS.addListener(VolcanoFog::shake);
    }

    private static void onPayload(VolcanoFogPayload payload) {
        // By column: the crater's lava may rise or fall a block.
        Cloud cloud = CLOUDS.computeIfAbsent(payload.tip().atY(0), key -> new Cloud());
        cloud.told = payload;
        cloud.silent = 0;
    }

    private static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != level) {
            CLOUDS.clear();
            level = minecraft.level;
        }
        if (level == null || CLOUDS.isEmpty() || minecraft.isPaused()) return;
        CLOUDS.values().removeIf(cloud -> {
            float goal = ++cloud.silent > STALE ? 0 : cloud.told.strength();
            cloud.strength = Math.max(0, cloud.strength + Math.clamp(goal - cloud.strength, -EASE, EASE));
            spew(cloud);
            return cloud.strength <= 0 && cloud.silent > GONE;
        });
        trail(level.getRandom());
    }

    /** What rises from the crater: ash from the first rumble on, and with the eruption a fountain of lava. */
    private static void spew(Cloud cloud) {
        RandomSource random = level.getRandom();
        boolean told = cloud.silent <= STALE;
        float fury = told ? cloud.told.fury() : 0;
        double wide = cloud.told.crater() * 0.5;
        float puffs = fury > 0 ? 0.6F + 4 * fury : told ? 0.3F : 0;
        for (float left = puffs; left > 0; left--) {
            if (left < 1 && random.nextFloat() >= left) break;
            rise(AgarthaParticles.ASH_PLUME.get(), cloud, wide, fury, random);
        }
        for (float left = 24 * fury; left > 0; left--) rise(AgarthaParticles.LAVA_SPRAY.get(), cloud, wide * 0.6, fury, random);
    }

    private static void rise(SimpleParticleType type, Cloud cloud, double wide, float fury, RandomSource random) {
        BlockPos tip = cloud.told.tip();
        level.addParticle(type, true, true, tip.getX() + 0.5 + (random.nextDouble() - 0.5) * 2 * wide, tip.getY() + 1,
                tip.getZ() + 0.5 + (random.nextDouble() - 0.5) * 2 * wide, 0, fury, 0);
    }

    /** Fire and smoke behind every rock in the air. */
    private static void trail(RandomSource random) {
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().position();
        for (Entity entity : level.entitiesForRendering()) {
            if (!(entity instanceof FallingBlockEntity rock) || !rock.isOnFire()) continue;
            // Two to a tick up close, as a fast rock covers two blocks in one. From afar one looks the same.
            for (double back = 0; back < 1; back += rock.distanceToSqr(eye) < 48 * 48 ? 0.5 : 1) {
                level.addParticle(AgarthaParticles.BOMB_TRAIL.get(), true, true, rock.getX() - rock.getDeltaMovement().x * back + (random.nextDouble() - 0.5) * 0.5,
                        rock.getY() + 0.5 - rock.getDeltaMovement().y * back, rock.getZ() - rock.getDeltaMovement().z * back + (random.nextDouble() - 0.5) * 0.5, 0, 0, 0);
            }
        }
    }

    /** The ground trembles with the rumble and shakes with each blast, less with distance and with "Distortion Effects". */
    private static void shake(ViewportEvent.ComputeCameraAngles event) {
        if (CLOUDS.isEmpty() || Minecraft.getInstance().level != level) return;
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().position();
        float most = 0;
        for (Cloud cloud : CLOUDS.values()) {
            if (cloud.silent > STALE) continue;
            float near = (float) Math.clamp(1 - Math.sqrt(eye.distanceToSqr(Vec3.atCenterOf(cloud.told.tip()))) / SHAKES, 0, 1);
            most = Math.max(most, near * Math.max(0.12F * cloud.told.strength(), cloud.told.fury() * cloud.told.fury()));
        }
        most *= Minecraft.getInstance().options.screenEffectScale().get().floatValue();
        if (most <= 0) return;
        double time = level.getGameTime() % 24_000 + event.getPartialTick();
        event.setPitch(event.getPitch() + (float) (Math.sin(time * 2.3) + Math.sin(time * 3.7)) * 0.4F * most);
        event.setRoll(event.getRoll() + (float) (Math.sin(time * 1.9) + Math.sin(time * 3.1)) * 0.3F * most);
    }

    /** How much of the ash is around a point {@code distance} blocks from the tip: all within half its reach, none beyond it. */
    static float share(double distance, float reach) {
        float t = (float) Math.clamp((reach - distance) / (reach * 0.5), 0.0, 1.0);
        return t * t * (3 - 2 * t);
    }

    /** How thick the ash is around the camera, 0 to 1. */
    public static float amount() {
        if (CLOUDS.isEmpty() || !AgarthaConfig.biomeFog() || Minecraft.getInstance().level != level) return 0;
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().position();
        float most = 0;
        for (Cloud cloud : CLOUDS.values()) {
            most = Math.max(most, cloud.strength * share(Math.sqrt(eye.distanceToSqr(Vec3.atCenterOf(cloud.told.tip()))), cloud.told.reach()));
        }
        return most * (1 - HeartClearing.amount());
    }

    private static void closeIn(ViewportEvent.RenderFog event) {
        if (event.getType() != FogType.ATMOSPHERIC) return;
        float amount = amount();
        if (amount <= 0) return;
        var player = Minecraft.getInstance().player;
        boolean clearSight = player != null && player.hasEffect(dev.agartha.registry.AgarthaVrilItems.CLEAR_SIGHT);
        float view = Math.min(event.getFarPlaneDistance(), clearSight ? VIEW * 3 : VIEW);
        // By ratio, so that it closes in evenly from any view distance.
        float far = (float) (event.getFarPlaneDistance() * Math.pow(view / event.getFarPlaneDistance(), amount));
        event.setFarPlaneDistance(far);
        event.setNearPlaneDistance(Math.min(event.getNearPlaneDistance() * (1 - amount), far - 1));
    }

    private static void tint(ViewportEvent.ComputeFogColor event) {
        if (event.getCamera().getFluidInCamera() != FogType.NONE) return;
        float amount = amount();
        if (amount <= 0) return;
        // As dark as the air it hangs in.
        float light = Math.clamp(Math.max(event.getRed(), Math.max(event.getGreen(), event.getBlue())) * 1.6F, 0.1F, 1);
        event.setRed(blend(event.getRed(), (COLOR >> 16 & 0xFF) / 255F * light, amount));
        event.setGreen(blend(event.getGreen(), (COLOR >> 8 & 0xFF) / 255F * light, amount));
        event.setBlue(blend(event.getBlue(), (COLOR & 0xFF) / 255F * light, amount));
    }

    private static float blend(float from, float to, float amount) {
        return from + (to - from) * amount;
    }
}
