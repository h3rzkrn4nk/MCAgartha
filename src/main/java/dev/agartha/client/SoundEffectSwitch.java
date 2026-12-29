package dev.agartha.client;

import dev.agartha.Agartha;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

/**
 * Agartha's sound effects and biome ambience are switched off for the time being; its music and all vanilla sounds
 * play. Set {@link #SOUND_EFFECTS} to true to bring them back (and take the notes out of the changelogs).
 */
public final class SoundEffectSwitch {
    static final boolean SOUND_EFFECTS = false;

    private SoundEffectSwitch() {}

    public static void onPlaySound(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        if (!SOUND_EFFECTS && sound != null && isEffect(sound.getLocation())) event.setSound(null);
    }

    /** Everything of ours except the music. */
    static boolean isEffect(ResourceLocation sound) {
        return sound.getNamespace().equals(Agartha.MOD_ID) && !sound.getPath().startsWith("music.");
    }
}
