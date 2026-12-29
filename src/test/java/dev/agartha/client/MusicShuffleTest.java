package dev.agartha.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class MusicShuffleTest {
    private static List<String> tracks(int from, int to) {
        return IntStream.range(from, to).mapToObj(Integer::toString).toList();
    }

    @Test void everyTrackPlaysBeforeOneRepeats() {
        var random = new Random(1);
        var heard = new LinkedHashSet<String>();
        var land = tracks(0, 9);
        List<String> last = List.of();
        for (int round = 0; round < 50; round++) {
            var played = new ArrayList<String>();
            // The first round holds all nine, later ones the six not heard latest and then the other three.
            for (int i = 0; i < 9; i++) played.add(MusicShuffle.next(land, heard, random::nextInt));
            if (round == 0) assertEquals(Set.copyOf(land), Set.copyOf(played));
            if (!last.isEmpty()) for (int i = 0; i < 3; i++) assertFalse(last.subList(6, 9).subList(i, 3).contains(played.get(0)), "again so soon");
            last = played;
        }
    }

    @Test void aTrackHeardOnLandWaitsInTheCavesToo() {
        var random = new Random(2);
        var heard = new LinkedHashSet<String>();
        for (int i = 0; i < 6; i++) MusicShuffle.next(tracks(0, 6), heard, random::nextInt);
        var caves = tracks(4, 8);
        assertTrue(Set.of("6", "7").contains(MusicShuffle.next(caves, heard, random::nextInt)));
        assertTrue(Set.of("6", "7").contains(MusicShuffle.next(caves, heard, random::nextInt)));
        assertTrue(Set.of("4", "5", "6", "7").contains(MusicShuffle.next(caves, heard, random::nextInt)));
        assertTrue(heard.containsAll(tracks(0, 4)), "the land's round goes on");
    }

    @Test void aSingleTrackAlwaysPlays() {
        var heard = new LinkedHashSet<String>();
        for (int i = 0; i < 3; i++) assertEquals("drums", MusicShuffle.next(List.of("drums"), heard, bound -> 0));
    }
}
