package dev.agartha.boss;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.junit.jupiter.api.Test;

class GaleFightTest {
    @Test void phasesFollowHealth() {
        assertEquals("", GaleFight.nextPhase(GaleFight.CROSSWINDS, GaleFight.MAX_HEALTH));
        assertEquals(GaleFight.SIGHTING, GaleFight.nextPhase(GaleFight.CROSSWINDS, GaleFight.phaseFloor(GaleFight.CROSSWINDS)));
        assertEquals(GaleFight.EYE, GaleFight.nextPhase(GaleFight.SIGHTING, GaleFight.phaseFloor(GaleFight.SIGHTING)));
        assertEquals("", GaleFight.nextPhase(GaleFight.EYE, 1));
        for (String phase : GaleFight.PHASES) assertTrue(GaleFight.phaseHealth(phase) > GaleFight.phaseFloor(phase), phase);
    }

    /** Wherever the Gale drifts, every sighting post has a heading that can lock onto it. */
    @Test void everyPostCanSightTheGaleAnywhere() {
        for (int degrees = 0; degrees < 360; degrees += 3) {
            double a = Math.toRadians(degrees), gx = Math.cos(a) * GaleFight.DRIFT, gz = Math.sin(a) * GaleFight.DRIFT;
            for (int angle : GaleFight.POST_ANGLES) {
                int[] o = GaleFight.around(angle, GaleFight.POST_RADIUS);
                boolean any = false;
                for (int heading = 0; heading < 8; heading++) any |= GaleFight.aimed(o[0], o[1], heading, gx, gz);
                assertTrue(any, "post at " + angle + " with the Gale at " + degrees);
            }
        }
    }

    @Test void markersAimWithinTheirTolerance() {
        // Heading 0 points south (+z).
        assertTrue(GaleFight.aimed(0, 0, 0, 0, 10));
        assertTrue(GaleFight.aimed(0, 0, 0, 3, 10), "16 degrees off");
        assertFalse(GaleFight.aimed(0, 0, 0, 10, 10), "45 degrees off");
        assertFalse(GaleFight.aimed(0, 0, 4, 0, 10), "the opposite way");
    }

    @Test void crouchingAndWindbreaksHoldOffGusts() {
        assertEquals(GaleFight.GUST_PUSH, GaleFight.push(false, false));
        assertTrue(GaleFight.push(true, false) < GaleFight.GUST_PUSH / 2);
        assertEquals(0, GaleFight.push(true, true));
        assertEquals(0, GaleFight.push(false, true));
    }

    @Test void shockwavesAreJumped() {
        assertTrue(GaleFight.waveHits(5, 5.3, true));
        assertFalse(GaleFight.waveHits(5, 5.3, false), "in the air");
        assertFalse(GaleFight.waveHits(5, 7, true));
    }

    /** The Broken Ring as generated (generate_gale_ring.py), keyed by offset from its centre floor block. */
    private static java.util.Map<BlockPos, String> ring() throws java.io.IOException {
        try (var in = GaleFightTest.class.getResourceAsStream("/data/agartha/structure/castle_in_the_sky/broken_ring.nbt")) {
            assertNotNull(in, "broken_ring.nbt is missing");
            var tag = net.minecraft.nbt.NbtIo.readCompressed(in, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
            var palette = tag.getListOrEmpty("palette");
            var out = new java.util.HashMap<BlockPos, String>();
            for (var entry : tag.getListOrEmpty("blocks")) {
                var block = (net.minecraft.nbt.CompoundTag) entry;
                var pos = block.getListOrEmpty("pos");
                out.put(new BlockPos(pos.getIntOr(0, 0), pos.getIntOr(1, 0), pos.getIntOr(2, 0)).offset(GaleFight.TEMPLATE_MIN),
                        palette.getCompoundOrEmpty(block.getIntOr("state", 0)).getStringOr("Name", ""));
            }
            return out;
        }
    }

    @Test void theRingHasAFloorAndABrokenRim() throws Exception {
        var ring = ring();
        assertEquals("minecraft:sea_lantern", ring.get(BlockPos.ZERO), "the lantern heart (GaleFight.standing)");
        int rim = 0, gaps = 0;
        for (int dx = -GaleFight.RING; dx <= GaleFight.RING; dx++)
            for (int dz = -GaleFight.RING; dz <= GaleFight.RING; dz++) {
                double r = Math.hypot(dx, dz);
                if (r <= GaleFight.RING - .5) assertNotNull(ring.get(new BlockPos(dx, 0, dz)), dx + "," + dz + " is a hole in the floor");
                else if (r <= GaleFight.RING + .5) { rim++; if (ring.get(new BlockPos(dx, 0, dz)) == null) gaps++; }
            }
        assertTrue(gaps > 0 && gaps < rim / 3, gaps + " gaps in a rim of " + rim);
    }

    @Test void windbreaksAndPostsStandWhereTheFightLooks() throws Exception {
        var ring = ring();
        for (int angle : GaleFight.BREAK_ANGLES) {
            int[] o = GaleFight.around(angle, GaleFight.BREAK_RADIUS);
            for (int y = 1; y <= GaleFight.BREAK_HEIGHT; y++) assertNotNull(ring.get(new BlockPos(o[0], y, o[1])), "windbreak at " + angle);
        }
        for (int angle : GaleFight.POST_ANGLES) {
            int[] o = GaleFight.around(angle, GaleFight.POST_RADIUS);
            assertEquals("minecraft:cut_copper", ring.get(new BlockPos(o[0], 0, o[1])), "sighting post at " + angle);
            assertNull(ring.get(new BlockPos(o[0], 1, o[1])), "room for the marker at " + angle);
        }
    }

    @Test void theRingIsLit() throws Exception {
        long lights = ring().values().stream().filter(n -> n.endsWith("copper_bulb") || n.endsWith("lantern")).count();
        assertTrue(lights >= 30, lights + " lights");
    }

    @Test void theRingSitsInsideTheCastle() {
        BoundingBox castle = new BoundingBox(0, 0, 0, SkyCastle.SIZE_X - 1, SkyCastle.SIZE_Y - 1, SkyCastle.SIZE_Z - 1);
        BlockPos low = SkyCastle.RING_OFFSET.offset(GaleFight.TEMPLATE_MIN);
        assertTrue(castle.isInside(low) && castle.isInside(low.offset(44, 31, 44)), "the template fits the castle's box");
        assertTrue(SkyCastle.onRing(SkyCastle.RING_OFFSET, new net.minecraft.world.phys.Vec3(281.5 + 10, 163, 173.5)));
        assertFalse(SkyCastle.onRing(SkyCastle.RING_OFFSET, new net.minecraft.world.phys.Vec3(281.5 + 30, 163, 173.5)));
    }
}
