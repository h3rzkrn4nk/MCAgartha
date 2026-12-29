package dev.agartha.client;

import dev.agartha.Agartha;
import dev.agartha.config.MusicSettings;
import dev.agartha.mixin.client.WeighedSoundEventsAccessor;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.IntUnaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.neoforged.fml.loading.FMLPaths;

/**
 * Plays Agartha's playlists like a shuffled record: no track comes again before the rest of its playlist has been heard.
 * Minecraft's pieces and ours take turns by the share set in the settings, and each kind goes through its own round.
 * Minecraft draws one at random each time. What was heard is kept in a small file, so a new session goes on from there.
 */
public final class MusicShuffle extends SimpleSoundInstance {
    /** The tracks heard, oldest first; null until the first is chosen. */
    private static LinkedHashSet<String> heard;

    public MusicShuffle(SoundEvent event) {
        super(event.getLocation(), SoundSource.MUSIC, 1, 1, SoundInstance.createUnseededRandom(), false, 0,
                SoundInstance.Attenuation.NONE, 0, 0, 0, true);
    }

    @Override
    public WeighedSoundEvents resolve(SoundManager manager) {
        WeighedSoundEvents events = super.resolve(manager);
        if (events == null) return null;
        var ours = new HashMap<String, Sound>();
        var vanilla = new HashMap<String, Sound>();
        for (var entry : ((WeighedSoundEventsAccessor) events).agartha$list()) {
            Sound track = entry.getSound(random);
            var file = track.getLocation();
            if (!MusicSettings.plays(location.getPath(), file.getPath())) continue;
            (file.getNamespace().equals("minecraft") ? vanilla : ours).put(file.toString(), track);
        }
        var tracks = MusicSettings.vanillaNext(!ours.isEmpty(), !vanilla.isEmpty(), random.nextInt(100)) ? vanilla : ours;
        var playlist = List.copyOf(tracks.keySet());
        if (playlist.isEmpty()) {
            sound = SoundManager.INTENTIONALLY_EMPTY_SOUND;
            return events;
        }
        // With the music turned down nothing is heard, so nothing is ticked off.
        if (muted()) {
            sound = tracks.get(playlist.get(random.nextInt(playlist.size())));
            return events;
        }
        if (heard == null) heard = load();
        sound = tracks.get(next(playlist, heard, random::nextInt));
        save();
        return events;
    }

    static boolean muted() {
        var options = Minecraft.getInstance().options;
        return options.getSoundSourceVolume(SoundSource.MUSIC) <= 0 || options.getSoundSourceVolume(SoundSource.MASTER) <= 0;
    }

    /** A track of the playlist that hasn't been heard. After the last one a new round begins, without the third heard latest. */
    static String next(List<String> playlist, LinkedHashSet<String> heard, IntUnaryOperator random) {
        var fresh = new ArrayList<>(playlist);
        fresh.removeAll(heard);
        if (fresh.isEmpty()) {
            fresh.addAll(heard);
            fresh.retainAll(playlist);
            fresh.subList(fresh.size() - fresh.size() / 3, fresh.size()).clear();
            heard.removeAll(fresh);
        }
        String track = fresh.get(random.applyAsInt(fresh.size()));
        heard.add(track);
        return track;
    }

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("agartha-music-heard.txt");
    }

    private static LinkedHashSet<String> load() {
        try {
            return Files.exists(file()) ? new LinkedHashSet<>(Files.readAllLines(file())) : new LinkedHashSet<>();
        } catch (IOException e) {
            Agartha.LOGGER.warn("Could not read the tracks already heard", e);
            return new LinkedHashSet<>();
        }
    }

    private static void save() {
        try {
            Files.write(file(), heard);
        } catch (IOException e) {
            Agartha.LOGGER.warn("Could not save the tracks already heard", e);
        }
    }
}
