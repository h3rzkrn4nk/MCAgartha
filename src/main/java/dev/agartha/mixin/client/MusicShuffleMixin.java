package dev.agartha.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.agartha.Agartha;
import dev.agartha.boss.BossPhaseMusic;
import dev.agartha.client.BossLoop;
import dev.agartha.client.MusicShuffle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.MusicManager;
import net.minecraft.sounds.Music;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Shuffle area playlists and fade out boss phases on the final beat of a bar. */
@Mixin(MusicManager.class)
public abstract class MusicShuffleMixin {
    @Shadow private SoundInstance currentMusic;
    @Shadow public abstract void stopPlaying();

    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/client/ClientHooks;selectMusic(Lnet/minecraft/sounds/Music;Lnet/minecraft/client/resources/sounds/SoundInstance;)Lnet/minecraft/sounds/Music;"))
    private Music agartha$fadeOut(Music requested) {
        if (!(currentMusic instanceof BossLoop loop)) return requested;
        var sounds = Minecraft.getInstance().getSoundManager();
        if (requested == null || !BossPhaseMusic.isLoop(requested.sound().value().location())
                || !sounds.isActive(loop)) return requested;
        boolean changing = !loop.getIdentifier().equals(requested.sound().value().location());
        if (!loop.finished(changing, sounds)) return loop.music();
        // Clear the old stream before vanilla schedules the zero-delay replacement.
        stopPlaying();
        return requested;
    }

    @ModifyExpressionValue(method = "startPlaying", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/resources/sounds/SimpleSoundInstance;forMusic(Lnet/minecraft/sounds/SoundEvent;)Lnet/minecraft/client/resources/sounds/SimpleSoundInstance;"))
    private SimpleSoundInstance agartha$shuffle(SimpleSoundInstance original, @Local(argsOnly = true) Music music) {
        // A zero-delay loop uses Minecraft's streaming loop reader. Keep it out of playlist history.
        if (BossPhaseMusic.isLoop(original.getIdentifier())) {
            return new BossLoop(music);
        }
        return original.getIdentifier().getNamespace().equals(Agartha.MOD_ID) ? new MusicShuffle(music.sound().value()) : original;
    }
}
