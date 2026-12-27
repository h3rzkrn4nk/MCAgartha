package dev.agartha.client.entity;

import static org.junit.jupiter.api.Assertions.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import dev.agartha.boss.BossPose;

class GuardianIronGolemRendererTest {
    @Test void sentinelRaisesItsArmsThenExposesTheCoreAndResets() {
        var model = new ThresholdModel();
        var state = new GuardianIronGolemRenderer.State();
        var torso = model.root().getChild("torso");
        var arm = torso.getChild("arm0");
        var head = torso.getChild("mask");
        state.guardianPhase = 2;
        state.poseId = BossPose.CHARGE;
        model.setupAnim(state);
        assertTrue(arm.xRot < -2.8F);
        state.poseId = BossPose.IDLE;
        state.attackTicksRemaining = 5;
        model.setupAnim(state);
        assertTrue(arm.xRot > -2F && arm.xRot < -1F);
        state.poseId = BossPose.DOWN;
        state.attackTicksRemaining = 10;
        model.setupAnim(state);
        assertEquals(-5F, torso.getChild("heart").z);
        state.attackTicksRemaining = 0;
        model.setupAnim(state);
        assertTrue(head.xRot > .4F && arm.zRot > .3F);
        assertTrue(torso.getChild("heart").z < -7);
        assertTrue(torso.getChild("shutter0").x < -6);
        state.poseId = BossPose.IDLE;
        state.attackTicksRemaining = 0;
        model.setupAnim(state);
        assertEquals(-5F, torso.getChild("heart").z);
        assertEquals(0F, head.xRot, .0001F);
    }

    @Test void onlyTheScriptedDreamGolemSelectsCustomTextures() {
        for(int phase=1;phase<=4;phase++) assertEquals(phase,GuardianIronGolemRenderer.guardianPhase(true,phase));
        assertEquals(0,GuardianIronGolemRenderer.guardianPhase(false,2),"an ordinary golem keeps vanilla textures");
        assertEquals(0,GuardianIronGolemRenderer.guardianPhase(true,0));
        assertEquals(0,GuardianIronGolemRenderer.guardianPhase(true,5));
    }

    @Test void emissionStaysInsidePaintedFaces() throws IOException {
        Path textures = Path.of(System.getProperty("agartha.resources","src/main/resources"))
                .resolve("assets/agartha/textures/entity/boss");
        for (int phase = 1; phase <= 4; phase++) {
            String name = "guardian_phase" + phase;
            var base = ImageIO.read(textures.resolve(name + ".png").toFile());
            var glow = ImageIO.read(textures.resolve(name + "_emissive.png").toFile());
            for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++)
                if ((glow.getRGB(x,y) >>> 24) > 0) assertEquals(255, base.getRGB(x,y) >>> 24);
            assertEquals(255, glow.getRGB(5,69) >>> 24, "heart center");
        }
    }

    @Test void allGuardianSheetsMatchTheThresholdAtlas() throws IOException {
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
