package dev.agartha.client;

import dev.agartha.Agartha;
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
        var options = Minecraft.getInstance().options;
        // With the music turned down nothing is heard, so nothing is ticked off.
        if (events == null || options.getSoundSourceVolume(SoundSource.MUSIC) <= 0 || options.getSoundSourceVolume(SoundSource.MASTER) <= 0) return events;
        var tracks = new HashMap<String, Sound>();
        for (var entry : ((WeighedSoundEventsAccessor) events).agartha$list()) {
            Sound track = entry.getSound(random);
            tracks.put(track.getLocation().toString(), track);
        }
        if (tracks.isEmpty()) return events;
        if (heard == null) heard = load();
        sound = tracks.get(next(List.copyOf(tracks.keySet()), heard, random::nextInt));
        save();
        return events;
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
