package dev.agartha.registry;

import dev.agartha.Agartha;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class AgarthaParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(BuiltInRegistries.PARTICLE_TYPE, Agartha.MOD_ID);
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> RUNE =
            PARTICLES.register("rune", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> LIGHT_SHAFT_TEAL =
            PARTICLES.register("light_shaft_teal", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> MOTE =
            PARTICLES.register("mote", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> ASH =
            PARTICLES.register("ash", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> EMBER =
            PARTICLES.register("ember", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> DREAM_FIRE =
            PARTICLES.register("dream_fire", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> VRIL_RAIN =
            PARTICLES.register("vril_rain", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> VRIL_SPLASH =
            PARTICLES.register("vril_splash", () -> new SimpleParticleType(false));

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> LEYLINE_SPARK =
            PARTICLES.register("leyline_spark", () -> new SimpleParticleType(false));

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SUN_FLAME =
            PARTICLES.register("sun_flame", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SUN_SPARK =
            PARTICLES.register("sun_spark", () -> new SimpleParticleType(false));

    /** Falling flakes in an ash fall, and an erupting volcano's column and lava. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> ASH_FLAKE =
            PARTICLES.register("ash_flake", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> ASH_PLUME =
            PARTICLES.register("ash_plume", () -> new SimpleParticleType(true));
    /** What a rock thrown by a volcano leaves behind in the air. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BOMB_TRAIL =
            PARTICLES.register("bomb_trail", () -> new SimpleParticleType(true));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> LAVA_SPRAY =
            PARTICLES.register("lava_spray", () -> new SimpleParticleType(true));

    private AgarthaParticles() {
    }
}
