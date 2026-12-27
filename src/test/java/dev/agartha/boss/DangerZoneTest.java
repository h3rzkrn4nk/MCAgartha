package dev.agartha.boss;

import static org.junit.jupiter.api.Assertions.*;

import dev.agartha.entity.HollowKing.Action;
import dev.agartha.network.DangerZonePayload;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.function.BiPredicate;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;

/** What the players see marked on the floor is what the server strikes. */
class DangerZoneTest {
    /** Compares marking and rule on a grid, leaving out points on the edge itself. */
    private static void matches(String what, List<DangerZone> zones, double extent, BiPredicate<Double, Double> hits) {
        int inside = 0;
        for (double x = -extent + .013; x < extent; x += .21) for (double z = -extent + .017; z < extent; z += .21) {
            double best = -99, px = x, pz = z;
            for (DangerZone zone : zones) best = Math.max(best, zone.depth(px, pz));
            if (Math.abs(best) < .02) continue;
            if (best > 0) inside++;
            assertEquals(hits.test(x, z), best > 0, what + " at " + x + ", " + z);
        }
        assertTrue(inside > 20, what + " marks something");
    }

    @Test void overchargePatternsAreMarkedWhereTheyBurn() {
        for (int pattern = 0; pattern < SunwardenFight.PATTERNS; pattern++) for (int half = 0; half < 24; half++) {
            int p = pattern, h = half;
            // Points nearest the wall belong to nobody: players can't stand there.
            matches("pattern " + p + "/" + h, List.of(SunwardenFight.patternZone(p, h, 0, 0, 0, 20)), 6.7,
                    (x, z) -> SunwardenFight.burns(p, h, x, z));
        }
    }

    @Test void shadeBehindAPillarIsMarkedSafe() {
        for (int[] pillar : SunwardenFight.PILLAR_SPOTS) {
            DangerZone shade = SunwardenFight.shadeZone(0, 0, 0, pillar[0], pillar[1], 40);
            assertEquals(DangerZone.Kind.SAFE, shade.kind());
            int inside = 0;
            for (double x = -10; x <= 10; x += .1) for (double z = -10; z <= 10; z += .1) {
                if (shade.depth(x, z) < .02) continue;
                inside++;
                assertTrue(SunwardenFight.shaded(0, 0, x, z, pillar[0], pillar[1]), "marked safe but burned at " + x + ", " + z);
            }
            assertTrue(inside > 100, "there is room to stand");
        }
    }

    @Test void kingsAttacksAreMarkedWhereTheyHit() {
        for (Action attack : new Action[]{Action.BOLT, Action.FORK, Action.CLEAVE})
            for (double turn = 0; turn < Math.PI * 2; turn += .7) {
                double tx = Math.cos(turn) * 5, tz = Math.sin(turn) * 5;
                matches(attack + " " + turn, HollowKingFight.zones(attack, 0, 0, 0, tx, tz), 9.5,
                        (x, z) -> HollowKingFight.hits(attack, x, z, Math.atan2(tz, tx), 5 + HollowKingFight.BOLT_OVERSHOOT));
            }
    }

    @Test void avatarsBeamAndCollapseAreMarkedWhereTheyHit() {
        double bx = 3, bz = -4;
        matches("beam", List.of(DangerZone.lane(DangerZone.Kind.DANGER, 0, 0, 0, Math.atan2(bz, bx), HeartSite.CHAMBER_RADIUS,
                AvatarFight.BEAM_WIDTH, 30)), 20, (x, z) -> AvatarFight.inBeam(bx, bz, x, z));
        matches("inner collapse", List.of(DangerZone.disc(DangerZone.Kind.DANGER, 0, 0, 0, AvatarFight.INNER_RING, 75)), 20,
                (x, z) -> AvatarFight.collapseBurns(false, Math.hypot(x, z)));
        matches("outer collapse", List.of(DangerZone.ring(DangerZone.Kind.DANGER, 0, 0, 0, AvatarFight.INNER_RING, 38, 75)), 25,
                (x, z) -> AvatarFight.collapseBurns(true, Math.hypot(x, z)));
    }

    @Test void windbreaksShelterWhereMarked() {
        for (double a = 0; a < Math.PI * 2; a += .5) {
            double wx = Math.cos(a), wz = Math.sin(a);
            DangerZone lee = DangerZone.lane(DangerZone.Kind.SAFE, 0, 0, 0, a, GaleFight.SHELTER_LENGTH, SunwardenFight.SHADE, 40);
            for (double x = -5; x <= 5; x += .1) for (double z = -5; z <= 5; z += .1) {
                // The windbreak itself, and the rounded end past the shelter's reach, are not places to stand.
                double along = x * wx + z * wz;
                if (lee.depth(x, z) < .06 || along < .5 || Math.hypot(x, z) >= GaleFight.SHELTER_LENGTH) continue;
                assertTrue(GaleFight.sheltered(x, z, 0, 0, wx, wz), "marked safe but blown away at " + x + ", " + z);
            }
        }
    }

    @Test void rollingWaveIsMarkedWhereItIs() {
        DangerZone wave = DangerZone.ring(DangerZone.Kind.JUMP, 0, 0, 0, 1 - GaleFight.WAVE_WIDTH, 1 + GaleFight.WAVE_WIDTH, 0)
                .rolling(GaleFight.WAVE_SPEED, 30);
        for (int age = 0; age < 30; age++) {
            double at = 1 + age * GaleFight.WAVE_SPEED;
            for (double d = 0; d < 18; d += .13) {
                double depth = wave.grown(age).depth(d, 0);
                if (Math.abs(depth) > .01) assertEquals(GaleFight.waveHits(at, d, true), depth > 0, "age " + age + " distance " + d);
            }
        }
    }

    @Test void theFillArrivesWithTheBlow() {
        DangerZone disc = DangerZone.disc(DangerZone.Kind.DANGER, 5, 0, 5, 4, 20);
        assertEquals(0, disc.front(5, 5), 1e-6);
        assertEquals(1, disc.front(9, 5), 1e-6);
        DangerZone lane = DangerZone.lane(DangerZone.Kind.DANGER, 0, 0, 0, Math.PI / 2, 10, 1, 20);
        assertEquals(.5, lane.front(0, 5), 1e-6);
    }

    /** A sprinting player who takes a third of a second to notice still gets out of every blow in time. */
    @Test void everyWarningLeavesTimeToGetOut() {
        double sprint = 5.6 / 20;
        int notice = 7;
        record Blow(String name, double distance, int ticks) {}
        double sentinel = GuardianFight.SENTINEL_RADIUS;
        for (Blow blow : List.of(
                new Blow("spear", SunwardenFight.SPEAR_WIDTH, SunwardenFight.SPEAR_TELEGRAPH),
                new Blow("flare", SunwardenFight.FLARE_RADIUS, SunwardenFight.FLARE_TELEGRAPH),
                new Blow("quickest overcharge", 5, SunwardenFight.LAST_TELEGRAPH),
                new Blow("bolt", HollowKingFight.BOLT_WIDTH, HollowKingFight.BOLT_TELEGRAPH),
                new Blow("cleave", HollowKingFight.CLEAVE_RADIUS, HollowKingFight.CLEAVE_TELEGRAPH),
                new Blow("falling stone", HollowKingFight.FALL_RADIUS, HollowKingFight.FALL_TELEGRAPH),
                new Blow("dive", GaleFight.DIVE_WIDTH, GaleFight.DIVE_TELEGRAPH),
                new Blow("lightning", GaleFight.STRIKE_RADIUS, GaleFight.STRIKE_TELEGRAPH),
                new Blow("sunfall", AvatarFight.SUNFALL_RADIUS, AvatarFight.SUNFALL_TELEGRAPH),
                new Blow("solar bolts", AvatarFight.BOLT_RADIUS, AvatarFight.BOLT_TELEGRAPH + AvatarFight.boltFlight(6)),
                new Blow("beam", AvatarFight.BEAM_WIDTH, AvatarFight.BEAM_TELEGRAPH),
                new Blow("collapse", AvatarFight.INNER_RING, AvatarFight.COLLAPSE_TELEGRAPH),
                new Blow("astral", GuardianFight.ASTRAL_RADIUS, GuardianFight.ASTRAL_TELEGRAPH),
                new Blow("sentinel", sentinel, GuardianFight.FORMS_TELEGRAPH),
                new Blow("volley", sentinel, GuardianFight.TELEGRAPH)))
            assertTrue((blow.ticks - notice) * sprint >= blow.distance, blow.name + " gives " + blow.ticks + " ticks for " + blow.distance + " blocks");
    }

    @Test void survivesTheNetwork() {
        for (DangerZone zone : new DangerZone[]{
                DangerZone.rays(1.5, 64, -2.25, 2, 9.6, .2, 12, 30), DangerZone.ball(0, 3, 0, 3.5, 40),
                DangerZone.lane(DangerZone.Kind.SAFE, 30000000.5, -10, 5, 1, 4, .8, 40).holding(9),
                DangerZone.ring(DangerZone.Kind.JUMP, 0, 0, 0, .3F, 1.7F, 0).rolling(.5, 30), null}) {
            var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
            var sent = new DangerZonePayload(77, zone == null ? DangerZonePayload.ALL : 16, zone);
            DangerZonePayload.STREAM_CODEC.encode(buf, sent);
            assertEquals(sent, DangerZonePayload.STREAM_CODEC.decode(buf));
            assertEquals(0, buf.readableBytes());
        }
    }
}
