package dev.agartha.entity;

import dev.agartha.entity.CorruptedCreatures.Marking;
import dev.agartha.entity.dinosaur.DinosaurKind;
import dev.agartha.entity.wildlife.WildlifeKind;
import dev.agartha.vril.VrilData;
import dev.agartha.vril.VrilPath;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import javax.imageio.ImageIO;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CorruptedCreaturesTest {
    @Test void onlyMarkedAndWorseRollEvenInTheStrongestField() {
        for (int stage = 0; stage <= 1; stage++)
            assertEquals(0F, CorruptedCreatures.chance(stage, 3, true, true));
        for (int stage = 2; stage <= 4; stage++) {
            float base = CorruptedCreatures.chance(stage, 0, false, false);
            assertTrue(base > CorruptedCreatures.chance(stage - 1, 0, false, false));
            assertTrue(CorruptedCreatures.chance(stage, 3, false, false) > base);
            assertTrue(CorruptedCreatures.chance(stage, 0, true, false) > base);
            assertTrue(CorruptedCreatures.chance(stage, 0, false, true) > base);
            assertTrue(CorruptedCreatures.chance(stage, 3, true, true) < 1);
        }
    }

    @Test void packWindowsAreLocalAndExpire() {
        var budget = new CorruptedCreatures.Budget();
        assertTrue(budget.admit(null, BlockPos.ZERO, 2, 0));
        assertFalse(budget.admit(null, BlockPos.ZERO.east(), 2, 100));
        assertTrue(budget.admit(null, BlockPos.ZERO.west(), 2, 100));
        assertTrue(budget.admit(null, BlockPos.ZERO, 3, 100));
        assertFalse(budget.admit(null, BlockPos.ZERO, 3, 1199));
        assertTrue(budget.admit(null, BlockPos.ZERO, 2, 1200));
    }

    @Test void changingPathsCannotResetTheDailyLimit() {
        VrilData data = new VrilData();
        for (int i = 0; i < 5; i++) assertTrue(data.claimCreatureReward(12));
        data.awaken(VrilPath.HOLLOW);
        assertFalse(data.claimCreatureReward(12));
        assertTrue(data.claimCreatureReward(13));
    }

    @Test void aCreaturesMarkingsAreStableUntilCured() {
        var id = new UUID(0, 27);
        assertEquals(Marking.NONE, CorruptedCreatures.marking(id, 0));
        assertEquals(Marking.ALTERNATE, CorruptedCreatures.marking(id, 1));
        assertEquals(Marking.ALTERNATE, CorruptedCreatures.marking(UUID.fromString(id.toString()), 1));
        assertEquals(Marking.PRIMARY, CorruptedCreatures.marking(new UUID(0, 28), 1));
        assertEquals(Marking.ELITE, CorruptedCreatures.marking(id, 2));
    }

    @Test void everyKindHasDistinctOverlaysFittingItsRig() throws IOException {
        var textures = Path.of(System.getProperty("agartha.resources", "src/main/resources"), "assets/agartha/textures/entity");
        var kinds = new ArrayList<String>();
        for (var kind : DinosaurKind.values()) kinds.add("dinosaur/" + kind.id());
        for (var kind : WildlifeKind.values()) if (!kind.small()) kinds.add("wildlife/" + kind.id());
        kinds.addAll(List.of("creature/pillager", "creature/vindicator", "creature/evoker"));
        var patterns = new HashSet<BitSet>();
        for (String id : kinds) {
            boolean illager = id.startsWith("creature/");
            var skin = illager ? null : ImageIO.read(textures.resolve(id + ".png").toFile());
            for (String suffix : List.of("", "_alt", "_elite")) {
                if (illager && suffix.equals("_elite")) continue;
                var file = textures.resolve(id + "_corrupted" + suffix + ".png");
                var mask = ImageIO.read(file.toFile());
                int w = mask.getWidth(), h = mask.getHeight();
                assertEquals(2 * (illager ? 64 : skin.getWidth()), w, id);
                assertEquals(2 * (illager ? 64 : skin.getHeight()), h, id);
                var pixels = mask.getRGB(0, 0, w, h, null, 0, w);
                var painted = new BitSet(pixels.length);
                for (int i = 0; i < pixels.length; i++) if ((pixels[i] >>> 24) > 0) painted.set(i);
                assertTrue(painted.cardinality() > 100 && painted.cardinality() < pixels.length / 2, id);
                assertTrue(patterns.add(painted), "Repeated pattern in " + file);
            }
        }
    }
}
