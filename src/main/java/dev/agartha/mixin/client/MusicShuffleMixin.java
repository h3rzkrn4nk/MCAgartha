package dev.agartha.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.agartha.Agartha;
import dev.agartha.boss.BossPhaseMusic;
import dev.agartha.client.MusicShuffle;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.MusicManager;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.Music;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Agartha's own playlists don't repeat a track until the others have played. */
@Mixin(MusicManager.class)
public abstract class MusicShuffleMixin {
    @ModifyExpressionValue(method = "startPlaying", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/resources/sounds/SimpleSoundInstance;forMusic(Lnet/minecraft/sounds/SoundEvent;)Lnet/minecraft/client/resources/sounds/SimpleSoundInstance;"))
    private SimpleSoundInstance agartha$shuffle(SimpleSoundInstance original, @Local(argsOnly = true) Music music) {
        // A zero-delay loop uses Minecraft's streaming loop reader. Keep it out of playlist history.
        if (BossPhaseMusic.isLoop(original.getIdentifier())) {
            return new SimpleSoundInstance(original.getIdentifier(), SoundSource.MUSIC, 1, 1,
                    SoundInstance.createUnseededRandom(), true, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
        }
        return original.getIdentifier().getNamespace().equals(Agartha.MOD_ID) ? new MusicShuffle(music.sound().value()) : original;
    }
}
