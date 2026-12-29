package dev.agartha.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class NowPlayingTest {
    private static void assertTitle(String track, String key, String fallback) {
        var title = (TranslatableContents) NowPlaying.title(ResourceLocation.parse(track)).getContents();
        assertEquals(key, title.getKey());
        assertEquals(fallback, title.getFallback());
    }

    @Test void tracksGoByTheirTitles() {
        assertTitle("agartha:music/river_road", "agartha.music.river_road", "River Road");
        assertTitle("minecraft:music/game/sweden", "music.game.sweden", "Sweden");
        assertTitle("minecraft:music/game/creative/aria_math", "music.game.creative.aria_math", "Aria Math");
        assertTitle("othermod:music/first_light", "othermod.music.first_light", "First Light");
    }
}
