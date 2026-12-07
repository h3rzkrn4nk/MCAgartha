package dev.agartha.client.entity;

import static org.junit.jupiter.api.Assertions.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class GuardianIronGolemRendererTest {
    @Test void onlyTheScriptedDreamGolemSelectsCustomTextures() {
        for(int phase=1;phase<=4;phase++) assertEquals(phase,GuardianIronGolemRenderer.guardianPhase(true,phase));
        assertEquals(0,GuardianIronGolemRenderer.guardianPhase(false,2),"an ordinary golem keeps vanilla textures");
        assertEquals(0,GuardianIronGolemRenderer.guardianPhase(true,0));
        assertEquals(0,GuardianIronGolemRenderer.guardianPhase(true,5));
    }

    @Test void allGuardianSheetsMatchTheVanillaIronGolemAtlas() throws IOException {
        Path textures=Path.of(System.getProperty("agartha.resources","src/main/resources"))
                .resolve("assets/agartha/textures/entity/boss");
        for(int phase=1;phase<=4;phase++) for(String suffix:new String[]{"","_emissive"}) {
            Path path=textures.resolve("guardian_phase"+phase+suffix+".png");
            assertTrue(path.toFile().isFile(),"missing "+path);
            BufferedImage image=ImageIO.read(path.toFile());
            assertNotNull(image,"invalid PNG "+path);
            assertEquals(128,image.getWidth(),path.toString());
            assertEquals(128,image.getHeight(),path.toString());
            assertTrue(image.getColorModel().hasAlpha(),"texture should preserve transparent UV regions: "+path);
        }
    }
}
