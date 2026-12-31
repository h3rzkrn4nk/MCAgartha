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

    /** Whoever it dives past has time to cross the whole ring and strike it, without sprinting. */
    @Test void theGaleLiesOnTheRimUntilItCanBeStruck() {
        double walk = 4.3 / 20;
        assertTrue(2 * GaleFight.RING / walk < GaleFight.PERCH_AT_MOST - 20);
        assertFalse(GaleFight.takesOff(GaleFight.PERCH - 1, true), "a hit does not cut the time short");
        assertTrue(GaleFight.takesOff(GaleFight.PERCH, true));
        assertFalse(GaleFight.takesOff(GaleFight.PERCH, false), "it waits for the blow");
        assertTrue(GaleFight.takesOff(GaleFight.PERCH_AT_MOST, false), "but not forever");
    }

    /** In the middle of the ring there is room to stand between two blades, and the outer ones cover the ways out to the side. */
    @Test void windBladesLeaveGaps() {
        var fan = GaleFight.fan(1, 0);
        assertEquals(GaleFight.BLADES, fan.size());
        assertArrayEquals(new double[]{1, 0}, fan.get(GaleFight.BLADES / 2), 1e-9, "the middle one flies at its target");
        for (int i = 1; i < fan.size(); i++) {
            double[] a = fan.get(i - 1), b = fan.get(i);
            double apart = Math.hypot(a[0] - b[0], a[1] - b[1]) * GaleFight.ORBIT;
            assertTrue(apart > 2 * GaleFight.BLADE_WIDTH + 1.2, "gap " + apart);
        }
        // Two fans and their warnings fit in one round, and the second is over before the dive is marked.
        assertTrue(GaleFight.FIRST_BLADES - GaleFight.BLADE_TELEGRAPH > GaleFight.SECOND_BLADES);
        assertTrue(GaleFight.SECOND_BLADES > GaleFight.BLADE_TELEGRAPH);
        assertTrue(GaleFight.ANGRY_AT > GaleFight.SIGHTING_AT && GaleFight.ANGRY_AT < 1);
    }

    @Test void markersAimWithinTheirTolerance() {
        // Heading 0 points south (+z).
        assertTrue(GaleFight.aimed(0, 0, 0, 0, 10));
        assertTrue(GaleFight.aimed(0, 0, 0, 3, 10), "16 degrees off");
        assertFalse(GaleFight.aimed(0, 0, 0, 10, 10), "45 degrees off");
        assertFalse(GaleFight.aimed(0, 0, 4, 0, 10), "the opposite way");
    }

    /** Sightings do not hold on to the Gale, so wherever it drifts all three markers must have a heading that points at it, and long enough to be of use. */
    @Test void allThreeMarkersCanAlwaysPointAtTheGale() {
        java.util.Map<String, Integer> ticks = new java.util.HashMap<>();
        int lap = (int) (Math.PI * 2 / GaleFight.DRIFT_SPEED);
        for (int t = 0; t < lap; t++) {
            double x = Math.cos(t * GaleFight.DRIFT_SPEED) * GaleFight.DRIFT, z = Math.sin(t * GaleFight.DRIFT_SPEED) * GaleFight.DRIFT;
            StringBuilder set = new StringBuilder();
            for (int degrees : GaleFight.POST_ANGLES) {
                int[] o = GaleFight.around(degrees, GaleFight.POST_RADIUS);
                int found = java.util.stream.IntStream.range(0, 8).filter(h -> GaleFight.aimed(o[0], o[1], h, x, z)).findFirst().orElse(-1);
                assertTrue(found >= 0, "no heading from " + degrees + " at tick " + t);
                set.append(found);
            }
            ticks.merge(set.toString(), 1, Integer::sum);
        }
        assertTrue(ticks.values().stream().filter(n -> n >= 40).count() >= 8, "places to catch it for two seconds: " + ticks);
        assertTrue(GaleFight.LOCK <= 20, "a sighting slips at once when the Gale has drifted off");
    }

    @Test void aMarkersBeamEndsOnTheGalesPath() {
        double reach = GaleFight.toCircle(11, 0, 0, 1, 18);
        assertEquals(18, Math.hypot(11, reach), 1e-9);
        assertEquals(7, GaleFight.toCircle(11, 0, 1, 0, 18), 1e-9);
        assertEquals(29, GaleFight.toCircle(11, 0, -1, 0, 18), 1e-9);
    }

    /** At a walk there is still time to leave the circle of a bolt. */
    @Test void lightningCanBeOutrun() {
        assertTrue(GaleFight.STRIKE_TELEGRAPH * 4.317 / 20 > GaleFight.STRIKE_RADIUS * 2);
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
        return template("broken_ring", GaleFight.TEMPLATE_MIN);
    }

    private static java.util.Map<BlockPos, String> template(String name, BlockPos corner) throws java.io.IOException {
        try (var in = GaleFightTest.class.getResourceAsStream("/data/agartha/structure/castle_in_the_sky/" + name + ".nbt")) {
            assertNotNull(in, name + ".nbt is missing");
            var tag = net.minecraft.nbt.NbtIo.readCompressed(in, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
            var palette = tag.getListOrEmpty("palette");
            var out = new java.util.HashMap<BlockPos, String>();
            for (var entry : tag.getListOrEmpty("blocks")) {
                var block = (net.minecraft.nbt.CompoundTag) entry;
                var pos = block.getListOrEmpty("pos");
                out.put(new BlockPos(pos.getIntOr(0, 0), pos.getIntOr(1, 0), pos.getIntOr(2, 0)).offset(corner),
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

    /** Only the stones that drift beside the rim float free. Nothing hangs over the ring. */
    @Test void nothingHangsLooseOverTheRing() throws Exception {
        var ring = ring();
        for (BlockPos pos : ring.keySet()) {
            assertTrue(pos.getY() <= GaleFight.BREAK_HEIGHT, pos + " " + ring.get(pos));
            boolean held = false;
            for (var side : net.minecraft.core.Direction.values()) held |= ring.containsKey(pos.relative(side));
            assertTrue(held, pos + " " + ring.get(pos));
        }
    }

    /** Where the rim has crumbled there is nothing left to land on. */
    @Test void crumblingTakesTheUndersideToo() throws Exception {
        for (BlockPos pos : ring().keySet()) {
            double r = Math.hypot(pos.getX(), pos.getZ());
            if (r > GaleFight.MIN_RING + .5 && r <= GaleFight.RING + .5) assertTrue(pos.getY() >= -GaleFight.BREAK_DEPTH, pos.toString());
        }
    }

    /** The ladder inside the tree runs unbroken from the garden to the hatch in the floor, walled all the way above its room. */
    @Test void theLadderComesUpInsideTheTree() throws Exception {
        var ring = ring();
        var way = template("ring_climb", SkyCastle.CLIMB_MIN);
        way.keySet().forEach(pos -> assertFalse(ring.containsKey(pos), "both templates hold " + pos));
        way.putAll(ring);
        BlockPos hatch = new BlockPos(0, 0, 4);
        assertEquals("minecraft:waxed_copper_trapdoor", way.get(hatch));
        assertTrue(Math.hypot(hatch.getX(), hatch.getZ()) < GaleFight.MIN_RING, "the hatch survives the crumbling");
        int foot = SkyCastle.CLIMB_MIN.getY() + 1; // under the room lies the path from the garden
        for (int y = foot; y < 0; y++) {
            BlockPos at = hatch.atY(y);
            assertEquals("minecraft:ladder", way.get(at), at.toString());
            assertNotNull(way.get(at.south()), "no wall behind the ladder at " + y);
            if (y >= foot + 4) for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL)
                assertFalse("minecraft:air".equals(way.getOrDefault(at.relative(side), "minecraft:air")), "a gap in the shaft at " + y);
        }
        assertEquals("minecraft:air", way.get(hatch.atY(foot).north()), "the room at the ladder's foot");
    }

    @Test void theGaleGlidesInsteadOfJumping() {
        var from = new net.minecraft.world.phys.Vec3(0, 0, 0);
        var to = new net.minecraft.world.phys.Vec3(3, 0, 4);
        assertEquals(1, GaleFight.glide(from, to, 1).length(), 1e-9);
        assertEquals(to, GaleFight.glide(from, to, 6), "arrives without overshooting");
        assertTrue(GaleFight.FLY_SPEED > GaleFight.ORBIT * GaleFight.ORBIT_SPEED * 2, "fast enough to catch up with its circle");
        // Within the warning it reaches the place its dive starts from.
        assertTrue(GaleFight.FLY_SPEED * GaleFight.DIVE_TELEGRAPH > GaleFight.DRAW_BACK + 8);
    }

    @Test void theRingIsLit() throws Exception {
        long lights = ring().values().stream().filter(n -> n.endsWith("copper_bulb") || n.endsWith("lantern")).count();
        assertTrue(lights >= 30, lights + " lights");
    }

    @Test void theRingSitsInsideTheCastle() {
        BoundingBox castle = new BoundingBox(0, 0, 0, SkyCastle.SIZE_X - 1, SkyCastle.SIZE_Y - 1, SkyCastle.SIZE_Z - 1);
        BlockPos low = SkyCastle.RING_OFFSET.offset(GaleFight.TEMPLATE_MIN);
        assertTrue(castle.isInside(low) && castle.isInside(low.offset(35, 30, 35)), "the template fits the castle's box");
        assertTrue(SkyCastle.onRing(SkyCastle.RING_OFFSET, new net.minecraft.world.phys.Vec3(125.5 + 10, 310, 237.5)));
        assertFalse(SkyCastle.onRing(SkyCastle.RING_OFFSET, new net.minecraft.world.phys.Vec3(125.5 + 30, 310, 237.5)));
    }

    /** A castle generated lower down has room for the ring over its tree; one at the old height limit keeps the old place. */
    @Test void aCastleAtTheBuildLimitKeepsItsOldRing() {
        assertTrue(SkyCastle.fitsRing(400, 767));
        assertTrue(SkyCastle.fitsRing(442, 767));
        assertFalse(SkyCastle.fitsRing(464, 767));
    }
}
