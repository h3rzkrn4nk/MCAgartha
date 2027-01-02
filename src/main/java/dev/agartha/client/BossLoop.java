package dev.agartha.client;

import dev.agartha.boss.BossPhaseMusic;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.client.event.sound.PlayStreamingSourceEvent;

/** Fade the outgoing phase to silence before the music manager starts its replacement. */
public final class BossLoop extends SimpleSoundInstance {
    private final Music music;
    private final long bar;
    private volatile long started;
    private final FadeOut fade = new FadeOut();

    public BossLoop(Music music) {
        super(music.sound().value().location(), SoundSource.MUSIC, 1, 1,
                SoundInstance.createUnseededRandom(), true, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
        this.music = music;
        this.bar = barNanos(getIdentifier().getPath().substring(BossPhaseMusic.PREFIX.length()));
    }

    /** The audio thread starts playback after asynchronous stream loading. Music continues in pause menus. */
    public static void onStreamStart(PlayStreamingSourceEvent event) {
        if (event.getSound() instanceof BossLoop loop) loop.started = System.nanoTime();
    }

    // Frames per 4/4 bar in the 48 kHz region renders. Rounded BPM would drift across long fights.
    static long barNanos(String phase) {
        int frames = switch (phase) {
            case "blade_of_noon", "mirror_court", "undertow" -> 129438;
            case "overcharge" -> 125217;
            case "court", "drain" -> 138795;
            case "collapse", "fracture" -> 128000;
            case "crosswinds", "eye" -> 123871;
            case "sighting" -> 132414;
            case "corona" -> 140488;
            case "eclipse", "black_noon" -> 133953;
            case "wreck" -> 145823;
            case "awakening" -> 147692;
            default -> throw new IllegalArgumentException(phase);
        };
        return Math.round(frames * (1_000_000_000.0 / 48000));
    }

    public Music music() {
        return music;
    }

    /** Until the fade completes, keep the current stream as the manager's sole music instance. */
    public boolean finished(boolean changing, SoundManager sounds) {
        long start = started;
        if (start == 0) return false;
        long now = System.nanoTime();
        float gain = fade.gain(changing, start, now, bar);
        if (volume != gain) {
            volume = gain;
            sounds.refreshCategoryVolume(SoundSource.MUSIC);
        }
        return fade.finished(now);
    }

    static long nextBoundary(long start, long now, long bar) {
        return now + bar - Math.floorMod(now - start, bar);
    }

    static final class FadeOut {
        private static final long SILENCE_NANOS = 250_000_000L;
        private long silentSince;
        private long begin;
        private long end;

        float gain(boolean changing, long start, long now, long bar) {
            if (!changing) {
                silentSince = 0;
                end = 0;
                return 1;
            }
            if (end == 0) {
                long boundary = nextBoundary(start, now, bar);
                begin = Math.max(now, boundary - bar / 4);
                // Allow at least three client ticks for a last-instant request.
                end = Math.max(boundary, begin + 150_000_000L);
            }
            if (now <= begin) return 1;
            if (now >= end) {
                // Start the gap on the tick we actually mute the stream, even after a frame hitch.
                if (silentSince == 0) silentSince = now;
                return 0;
            }
            double progress = (double) (now - begin) / (end - begin);
            return (float) Math.cos(progress * Math.PI / 2);
        }

        boolean finished(long now) {
            return silentSince != 0 && now - silentSince >= SILENCE_NANOS;
        }
    }
}
