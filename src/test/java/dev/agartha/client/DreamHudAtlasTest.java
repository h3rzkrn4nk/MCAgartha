package dev.agartha.client;

import static org.junit.jupiter.api.Assertions.*;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** 1.21.1 looks block sprites up by the atlas texture path (26.1 used logical atlas IDs). */
class DreamHudAtlasTest {
    @Test void fireOverlayLooksUpTheBlockAtlas() throws Exception {
        Path resources=Path.of(System.getProperty("agartha.resources","src/main/resources"));
        String source=Files.readString(resources.getParent().resolve("java/dev/agartha/client/dream/DreamHud.java"));
        assertTrue(source.contains("getTextureAtlas(TextureAtlas.LOCATION_BLOCKS)"));
    }

    @Test void dreamfireSpritesAreReusableAnimatedBlockAndParticleAssets() throws Exception {
        assertEquals("agartha:block/fire_0",dev.agartha.client.dream.DreamFireTextures.BLOCK_FLAME_0.toString());
        assertEquals("agartha:block/fire_1",dev.agartha.client.dream.DreamFireTextures.BLOCK_FLAME_1.toString());
        assertEquals("agartha:dream_fire_0",dev.agartha.client.dream.DreamFireTextures.PARTICLE_FLAME_0.toString());
        Path resources=Path.of(System.getProperty("agartha.resources","src/main/resources"));
        Path assets=resources.resolve("assets/agartha");
        for(String name:new String[]{"fire_0","fire_1"}) {
            BufferedImage image=ImageIO.read(assets.resolve("textures/block/"+name+".png").toFile());
            assertNotNull(image);
            assertEquals(16,image.getWidth());
            assertEquals(512,image.getHeight());
            assertTrue(Files.exists(assets.resolve("textures/block/"+name+".png.mcmeta")));
        }
        assertTrue(Files.exists(assets.resolve("blockstates/dream_fire.json")));
        assertTrue(Files.exists(assets.resolve("models/block/dream_fire_floor0.json")));
        assertTrue(Files.exists(assets.resolve("particles/dream_fire.json")));
    }
}
