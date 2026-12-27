package dev.agartha.client;

import static org.junit.jupiter.api.Assertions.*;

import dev.agartha.client.ExecutionerSwing.Pose;
import org.junit.jupiter.api.Test;

class ExecutionerSwingTest {
    @Test void bothViewsReturnToRestAfterTheCut() {
        Pose rest = new Pose(0, 0, 0);
        assertEquals(rest, Pose.at(0));
        assertEquals(1, Pose.at(.14F).lift());
        assertEquals(1, Pose.at(.28F).extension());
        assertEquals(1, Pose.at(.45F).follow());
        assertTrue(Pose.at(.75F).follow() > .4F);
        assertEquals(rest, Pose.at(1));
    }

    @Test void handDoesNotDipDuringTheTransferAcrossTheBody() {
        for (int i = 14; i <= 49; i++) {
            Pose pose = Pose.at(i / 100F);
            assertEquals(1F, pose.lift() + pose.follow(), 1e-6);
        }
    }
}
