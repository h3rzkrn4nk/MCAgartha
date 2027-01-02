package dev.agartha.client.biome;

import dev.agartha.Agartha;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;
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
        if (sound == null || !sound.getIdentifier().getNamespace().equals(Agartha.MOD_ID)) return;
        String name = sound.getIdentifier().getPath();
        if (name.startsWith("ambient.") && name.endsWith(".additions") && sound.isRelative() && sound.getSource() == SoundSource.AMBIENT) {
            float gain = loudnessHere(name);
            if (gain == 0) {
                event.setSound(null);
            } else if (gain < 1) {
                // Vanilla biome additions start at unit volume and pitch. The engine resolves
                // the particular clip (and its own volume) after this event.
                event.setSound(new SimpleSoundInstance(sound.getIdentifier(), SoundSource.AMBIENT, gain, 1,
                        SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true));
            }
        }
    }

    private static float loudnessHere(String name) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return 1;
        BlockPos eye = BlockPos.containing(mc.player.getEyePosition());
        return loudness(name, mc.level.getBrightness(LightLayer.SKY, eye), mc.player.getEyeY(), mc.player.isUnderWater())
                * hour(name, night(mc.level.getOverworldClockTime()));
    }

    /** 0 by day, 1 by night, in between at dusk and dawn. */
    static float night(long clock) {
        long time = Math.floorMod(clock, 24000L);
        return time < 18000 ? Mth.clamp((time - 12000) / 1500F, 0, 1) : Mth.clamp((24000 - time) / 1500F, 0, 1);
    }

    /** Animals of the day sleep at night, and the other way round. */
    static float hour(String name, float night) {
        return name.contains(".day") ? 1 - night : name.contains(".night") ? night : 1;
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
