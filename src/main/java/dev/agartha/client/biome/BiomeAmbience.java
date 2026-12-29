package dev.agartha.client.biome;

import dev.agartha.Agartha;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

/**
 * Biomes reach far below ground, but their birds and waves shouldn't. Quietens Agartha's ambience indoors, under water
 * and in caves, and the sea high above the waterline.
 */
public final class BiomeAmbience {
    private static final int SEA_LEVEL = 105;

    private BiomeAmbience() {
    }

    public static void onPlaySound(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        if (sound == null || !sound.getLocation().getNamespace().equals(Agartha.MOD_ID)) return;
        String name = sound.getLocation().getPath();
        if (name.startsWith("ambient.") && name.endsWith(".additions") && sound.isRelative() && sound.getSource() == SoundSource.AMBIENT) {
            float gain = loudnessHere(name);
            if (gain == 0) {
                event.setSound(null);
            } else if (gain < 1) {
                // Vanilla biome additions start at unit volume and pitch. The engine resolves
                // the particular clip (and its own volume) after this event.
                event.setSound(new SimpleSoundInstance(sound.getLocation(), SoundSource.AMBIENT, gain, 1,
                        SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true));
            }
        }
    }

    /** As in the Nether. */
    private static final double NETHER_CHANCE = 0.0111;

    /** A biome names only one occasional sound here (26.1: any number). Those with the loop of a Nether biome have its other sounds too. */
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused() || mc.level.random.nextDouble() >= NETHER_CHANCE) return;
        var biome = mc.level.getBiome(BlockPos.containing(mc.player.getEyePosition()));
        if (!biome.is(key -> key.location().getNamespace().equals(Agartha.MOD_ID))) return;
        biome.value().getAmbientLoop().ifPresent(loop -> BuiltInRegistries.SOUND_EVENT.getOptional(additions(loop.value().getLocation()))
                .ifPresent(sound -> mc.getSoundManager().play(SimpleSoundInstance.forAmbientAddition(sound))));
    }

    public static ResourceLocation additions(ResourceLocation loop) {
        return loop.withPath(path -> path.replace(".loop", ".additions"));
    }

    private static float loudnessHere(String name) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return 1;
        BlockPos eye = BlockPos.containing(mc.player.getEyePosition());
        return loudness(name, mc.level.getBrightness(LightLayer.SKY, eye), mc.player.getEyeY(), mc.player.isUnderWater());
    }

    /** 0 to 1, for a listener at height {@code y} with {@code sky} (0 to 15) sky light. */
    static float loudness(String name, int sky, double y, boolean underWater) {
        float loudness = underWater ? 0.15F : 1;
        // Caves have ambience of their own, which needs no sky.
        if (name.startsWith("ambient.cave.")) return loudness;
        loudness *= Mth.clamp(sky / 12F, 0, 1);
        if (name.startsWith("ambient.shore.") || name.startsWith("ambient.cliffs.")) {
            loudness *= (float) Mth.clamp(1 - (y - SEA_LEVEL - 10) / 120, 0.3, 1);
        }
        return loudness;
    }
}
