package dev.agartha.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class TextureIdentityTest {
    private static final Path TEXTURES = Path.of(System.getProperty("agartha.resources", "src/main/resources"))
            .resolve("assets/agartha/textures");

    private static BufferedImage read(String path, int size) throws IOException {
        var image = ImageIO.read(TEXTURES.resolve(path + ".png").toFile());
        assertNotNull(image, path);
        assertEquals(size, image.getWidth(), path);
        assertEquals(size, image.getHeight(), path);
        return image;
    }

    private static BitSet silhouette(BufferedImage image) {
        BitSet mask = new BitSet();
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if (image.getRGB(x, y) >>> 24 != 0) mask.set(y * image.getWidth() + x);
            }
        }
        return mask;
    }

    @Test void statusEffectsRemainDistinctWithoutColor() throws IOException {
        Set<BitSet> shapes = new HashSet<>();
        for (String id : List.of("ward", "blessing", "bane", "fear", "lure", "slumber", "silence", "last_light",
                "hover", "stride", "waterstride", "shadowstep", "veil", "marked", "edge", "truesight", "hollow_omen")) {
            var mask = silhouette(read("mob_effect/" + id, 18));
            assertTrue(!mask.isEmpty() && shapes.add(mask), id);
        }
    }

    @Test void drownedWardenGlowStaysOnTheSkin() throws IOException {
        var skin = silhouette(read("entity/creature/drowned_warden", 64));
        var glow = silhouette(read("entity/creature/drowned_warden_glow", 64));
        assertTrue(glow.get(12 * 64 + 9), "eye");
        assertTrue(glow.get(21 * 64 + 23), "throat");
        glow.andNot(skin);
        assertTrue(glow.isEmpty(), "glow outside the painted UV islands");
    }
}
