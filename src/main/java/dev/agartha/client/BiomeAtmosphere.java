package dev.agartha.client;

import dev.agartha.config.AgarthaConfig;
import dev.agartha.registry.AgarthaParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SimpleAnimatedParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

public final class BiomeAtmosphere {
    private static final Identifier AGARTHA_DIMENSION = Identifier.fromNamespaceAndPath("agartha", "agartha");

    private BiomeAtmosphere() {
    }

    public static void registerParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(
                AgarthaParticles.MOTE.get(),
                sprites -> (type, level, x, y, z, xd, yd, zd, random) -> new AtmosphereParticle(
                        level, x, y, z, xd, yd, zd, sprites, random,
                        moteColor(level, x, y, z), 0xE7E1D2, -0.003F, 60, 0.12F, 0.12F
                )
        );
        event.registerSpriteSet(
                AgarthaParticles.ASH.get(),
                sprites -> (type, level, x, y, z, xd, yd, zd, random) -> new AtmosphereParticle(
                        level, x, y, z, xd, yd, zd, sprites, random,
                        ashColor(level, x, y, z), 0x66544A, 0.001F, 72, 0.10F, 0.12F
                )
        );
        event.registerSpriteSet(AgarthaParticles.ASH_FLAKE.get(), sprites -> (type, level, x, y, z, xd, yd, zd, random) ->
                VolcanicParticle.flake(level, x, y, z, sprites, random));
        event.registerSpriteSet(AgarthaParticles.ASH_PLUME.get(), sprites -> (type, level, x, y, z, xd, yd, zd, random) ->
                VolcanicParticle.plume(level, x, y, z, sprites, random, (float) yd));
        event.registerSpriteSet(AgarthaParticles.BOMB_TRAIL.get(), sprites -> (type, level, x, y, z, xd, yd, zd, random) ->
                VolcanicParticle.trail(level, x, y, z, sprites, random));
        event.registerSpriteSet(AgarthaParticles.LAVA_SPRAY.get(), sprites -> (type, level, x, y, z, xd, yd, zd, random) ->
                VolcanicParticle.lava(level, x, y, z, sprites, random, (float) yd));
        event.registerSpriteSet(
                AgarthaParticles.EMBER.get(),
                sprites -> (type, level, x, y, z, xd, yd, zd, random) -> new AtmosphereParticle(
                        level, x, y, z, xd, yd, zd, sprites, random,
                        0xFF9A42, 0x6C3525, -0.005F, 28, 0.10F, 0.12F
                )
        );
        event.registerSpriteSet(
                AgarthaParticles.VRIL_RAIN.get(),
                sprites -> (type, level, x, y, z, xd, yd, zd, random) -> new AtmosphereParticle(
                        level, x, y, z, xd, yd, zd, sprites, random,
                        0xD4FFF1, 0x63D8C6, 0.0F, 22, 0.18F, 0.04F
                )
        );
        event.registerSpriteSet(
                AgarthaParticles.LEYLINE_SPARK.get(),
                sprites -> (type, level, x, y, z, xd, yd, zd, random) -> !AgarthaConfig.leylineSparks() ? null : new AtmosphereParticle(
                        level, x, y, z, xd, yd, zd, sprites, random,
                        0xE6C8FF, 0x7FE0D2, -0.004F, 34, 0.08F, 0.06F
                )
        );
        event.registerSpriteSet(
                AgarthaParticles.VRIL_SPLASH.get(),
                sprites -> (type, level, x, y, z, xd, yd, zd, random) -> new AtmosphereParticle(
                        level, x, y, z, xd, yd, zd, sprites, random,
                        0xB9F7EE, 0x4CAFA9, 0.0F, 8, 0.14F, 0.04F
                )
        );
    }

    public static void tickPlayer(PlayerTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = event.getEntity();
        if (minecraft.player != player
                || !(minecraft.level instanceof ClientLevel level)
                || CrossingAnimation.isInMawInterior()
                || !level.dimension().identifier().equals(AGARTHA_DIMENSION)) {
            return;
        }
        // The weather's fog and aurora do not depend on the particles below.
        String biome = VisualStateCache.INSTANCE.biomeIdAt(level, player.blockPosition());
        dev.agartha.client.biome.RegionalWeatherView.tick(level, biome);
        if (!AgarthaConfig.atmosphereParticles() || LeylineClearing.amount() > 0.5F) {
            return;
        }

        int tick = player.tickCount;
        RandomSource random = player.getRandom();

        if ((biome.equals("tropics") || biome.equals("tropics_beach"))
                && tick % 2 == 0
                && level.getRainLevel(1.0F) > 0.0F) {
            spawnVrilRain(level, player, random);
        }

        float ash = dev.agartha.client.biome.RegionalWeatherView.ash();
        if (ash > 0.0F && level.canSeeSky(player.blockPosition().above())) {
            for (int i = 0; i < 10.0F * ash; i++) {
                level.addParticle(AgarthaParticles.ASH_FLAKE.get(), player.getX() + random.nextDouble() * 32.0 - 16.0,
                        player.getY() + random.nextDouble() * 14.0, player.getZ() + random.nextDouble() * 32.0 - 16.0, 0.0, 0.0, 0.0);
            }
        }

        switch (biome) {
            case "mistwood", "foggy_hills" -> {
                if (tick % 8 == 0) {
                    spawnMote(level, player, random);
                }
            }
            case "sadistic_swamp" -> {
                if (tick % 12 == 0) {
                    spawnMote(level, player, random);
                }
            }
            case "dreaming_expanse" -> {
                if (tick % 10 == 0) {
                    spawnMote(level, player, random);
                }
            }
            case "dreaming_deep" -> {
                if (tick % 16 == 0) {
                    spawnMote(level, player, random);
                }
            }
            case "ember_basin", "volcano", "volcanic_cliffs" -> {
                if (tick % 10 == 0) {
                    spawnAsh(level, player, random);
                }
                if (tick % 30 == 0) {
                    spawnEmber(level, player, random);
                }
            }
            case "hot_springs" -> {
                if (tick % 6 == 0) {
                    spawnPoolSteam(level, player, random);
                }
                spawnSpringSurface(level, player, random);
            }
            default -> {
            }
        }
    }

    private static void spawnVrilRain(ClientLevel level, Player player, RandomSource random) {
        BlockPos playerPos = player.blockPosition();
        for (int attempt = 0; attempt < 3; attempt++) {
            double x = player.getX() + random.nextDouble() * 14.0 - 7.0;
            double z = player.getZ() + random.nextDouble() * 14.0 - 7.0;
            BlockPos ground = level.getHeightmapPos(
                    Heightmap.Types.MOTION_BLOCKING,
                    BlockPos.containing(x, playerPos.getY(), z)
            );
            if (!level.isRainingAt(ground)
                    || ground.getY() > player.getY() + 16.0
                    || ground.getY() < player.getY() - 8.0) {
                continue;
            }

            level.addParticle(
                    AgarthaParticles.VRIL_RAIN.get(),
                    x,
                    ground.getY() + 3.5,
                    z,
                    (random.nextDouble() - 0.5) * 0.015,
                    -0.28,
                    (random.nextDouble() - 0.5) * 0.015
            );
            if (random.nextInt(4) == 0) {
                level.addParticle(
                        AgarthaParticles.VRIL_SPLASH.get(),
                        x,
                        ground.getY() + 0.05,
                        z,
                        0.0,
                        0.01,
                        0.0
                );
            }
        }
    }

    private static void spawnMote(ClientLevel level, Player player, RandomSource random) {
        double angle = random.nextDouble() * Math.PI * 2.0;
        double radius = 2.0 + random.nextDouble() * 5.0;
        level.addParticle(
                AgarthaParticles.MOTE.get(),
                player.getX() + Math.cos(angle) * radius,
                player.getY() + 0.5 + random.nextDouble() * 3.0,
                player.getZ() + Math.sin(angle) * radius,
                (random.nextDouble() - 0.5) * 0.012,
                0.012 + random.nextDouble() * 0.012,
                (random.nextDouble() - 0.5) * 0.012
        );
    }

    private static void spawnAsh(ClientLevel level, Player player, RandomSource random) {
        level.addParticle(
                AgarthaParticles.ASH.get(),
                player.getX() + random.nextDouble() * 12.0 - 6.0,
                player.getY() + random.nextDouble() * 5.0,
                player.getZ() + random.nextDouble() * 12.0 - 6.0,
                (random.nextDouble() - 0.5) * 0.018,
                0.008 + random.nextDouble() * 0.018,
                (random.nextDouble() - 0.5) * 0.018
        );
    }

    private static void spawnEmber(ClientLevel level, Player player, RandomSource random) {
        level.addParticle(
                AgarthaParticles.EMBER.get(),
                player.getX() + random.nextDouble() * 8.0 - 4.0,
                player.getY() + random.nextDouble() * 4.0,
                player.getZ() + random.nextDouble() * 8.0 - 4.0,
                (random.nextDouble() - 0.5) * 0.02,
                0.015 + random.nextDouble() * 0.02,
                (random.nextDouble() - 0.5) * 0.02
        );
    }

    /** Steam wisps, bubbles and the odd splash across hot-spring water surfaces. */
    private static void spawnSpringSurface(ClientLevel level, Player player, RandomSource random) {
        for (int attempt = 0; attempt < 6; attempt++) {
            int x = (int) Math.floor(player.getX()) + random.nextInt(29) - 14;
            int z = (int) Math.floor(player.getZ()) + random.nextInt(29) - 14;
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(x, 0, z));
            BlockPos water = top.below();
            if (!level.getFluidState(water).is(FluidTags.WATER) || !level.getBlockState(top).isAir()
                    || Math.abs(top.getY() - player.getY()) > 12) {
                continue;
            }
            double px = x + random.nextDouble(), pz = z + random.nextDouble();
            int roll = random.nextInt(10);
            if (roll < 6) {
                level.addParticle(ParticleTypes.WHITE_SMOKE, px, top.getY() + 0.1, pz,
                        0.0, 0.015 + random.nextDouble() * 0.02, 0.0);
            } else if (roll < 9) {
                level.addParticle(ParticleTypes.BUBBLE_POP, px, top.getY() - 0.05, pz, 0.0, 0.02, 0.0);
            } else {
                level.addParticle(ParticleTypes.SPLASH, px, top.getY(), pz, 0.0, 0.0, 0.0);
            }
        }
    }

    private static void spawnPoolSteam(ClientLevel level, Player player, RandomSource random) {
        BlockPos origin = player.blockPosition();
        for (int attempt = 0; attempt < 12; attempt++) {
            BlockPos magma = origin.offset(
                    random.nextInt(17) - 8,
                    random.nextInt(9) - 4,
                    random.nextInt(17) - 8
            );
            if (!level.getBlockState(magma).is(Blocks.MAGMA_BLOCK)
                    || !level.getFluidState(magma.above()).is(FluidTags.WATER)) {
                continue;
            }
            level.addParticle(
                    ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    magma.getX() + 0.5,
                    magma.getY() + 1.05,
                    magma.getZ() + 0.5,
                    0.0,
                    0.035 + random.nextDouble() * 0.02,
                    0.0
            );
            return;
        }
    }

    private static int moteColor(ClientLevel level, double x, double y, double z) {
        String biome = VisualStateCache.INSTANCE.biomeIdAt(level, BlockPos.containing(x, y, z));
        if (biome.startsWith("dreaming_")) {
            return 0xC7A6F2;
        }
        return biome.equals("sadistic_swamp") ? 0xA98ABF
                : biome.equals("foggy_hills") ? 0xD0E0D9 : 0xB8E7C4;
    }

    private static int ashColor(ClientLevel level, double x, double y, double z) {
        String biome = VisualStateCache.INSTANCE.biomeIdAt(level, BlockPos.containing(x, y, z));
        return biome.equals("volcano") || biome.equals("volcanic_cliffs") ? 0xC46A50 : 0xD28A62;
    }

    private static final class AtmosphereParticle extends SimpleAnimatedParticle {
        private AtmosphereParticle(
                ClientLevel level,
                double x,
                double y,
                double z,
                double xd,
                double yd,
                double zd,
                SpriteSet sprites,
                RandomSource random,
                int color,
                int fadeColor,
                float gravity,
                int lifetime,
                float size,
                float sizeVariance
        ) {
            super(level, x, y, z, sprites, gravity);
            this.xd = xd;
            this.yd = yd;
            this.zd = zd;
            this.lifetime = lifetime + random.nextInt(20);
            this.quadSize = size + random.nextFloat() * sizeVariance;
            this.setColor(color);
            this.setFadeColor(fadeColor);
            this.setSpriteFromAge(sprites);
        }
    }
}
