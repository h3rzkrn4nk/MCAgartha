package dev.agartha.client;

import dev.agartha.Agartha;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

/**
 * One switch for all of Agartha's sound effects and biome ambience; its music and all vanilla sounds always play.
 * With {@link #SOUND_EFFECTS} at false they are silent. Their files are in Agartha Assets either way.
 */
public final class SoundEffectSwitch {
    static final boolean SOUND_EFFECTS = true;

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
