package ro.cfrsignals.railway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import ro.cfrsignals.config.SignalFacing;

final class CFRLevelCrossingTest {
    @Test
    void warnsForApproachingTrainsInBothDirections() {
        assertTrue(CFRLevelCrossing.withinWarningZone(-48, 0.5, 48, 0));
        assertTrue(CFRLevelCrossing.withinWarningZone(48, -0.5, 48, 0));
        assertFalse(CFRLevelCrossing.withinWarningZone(-49, 0.5, 48, 0));
        assertFalse(CFRLevelCrossing.withinWarningZone(49, -0.5, 48, 0));
        assertTrue(CFRLevelCrossing.withinWarningZone(-65, 0.5, 72, 0));
        assertFalse(CFRLevelCrossing.withinWarningZone(-65, 0.5, 64, 0));
    }

    @Test
    void measuresFromThePostEvenWhenTheProjectionFallsBetweenDiagonalTiles() {
        Vec3 post = new Vec3(0.5, 0, 1.5);
        Vec3 start = new Vec3(-59.5, 1, -59.5);
        Vec3 end = new Vec3(60.5, 1, 60.5);
        double fraction = CFRLevelCrossing.horizontalProjection(post, start, end);
        Vec3 projection = start.lerp(end, fraction);
        assertEquals(1, projection.x, 1e-8);
        assertEquals(1, projection.z, 1e-8);

        assertEquals(0.5, CFRLevelCrossing.horizontalProjection(new Vec3(3.5, 0, 0.5),
                new Vec3(0.5, 1, -29.5), new Vec3(0.5, 1, 30.5)), 1e-8);
    }

    @Test
    void aDiagonalTileCountsAsOneBlockAndEitherCardinalMountCanFaceIt() {
        double diagonalScale = CFRLevelCrossing.straightDistanceScale(new Vec3(1, 0, 1).normalize());
        assertTrue(CFRLevelCrossing.withinWarningZone(-48 * Math.sqrt(2) * diagonalScale, 0.5, 48, 0));
        assertFalse(CFRLevelCrossing.withinWarningZone(-48.25 * Math.sqrt(2) * diagonalScale, 0.5, 48, 0));
        assertEquals(1, CFRLevelCrossing.straightDistanceScale(new Vec3(0, 0, 1)));
        assertEquals(1, CFRLevelCrossing.frontAxis(Direction.NORTH, SignalFacing.RIGHT_45)
                .dot(CFRLevelCrossing.frontAxis(Direction.EAST, SignalFacing.LEFT_45)), 1e-8);
    }

    @Test
    void holdsWhileStoppedOverTheCrossingAndUntilTheLastWheelClears() {
        assertTrue(CFRLevelCrossing.withinWarningZone(-3, 0, 48, 4));
        assertFalse(CFRLevelCrossing.withinWarningZone(-15, 0, 48, 4));
        assertTrue(CFRLevelCrossing.withinWarningZone(-15, 0, 48, 48));
        assertFalse(CFRLevelCrossing.withinWarningZone(-49, 0, 48, 48));
        assertTrue(CFRLevelCrossing.withinWarningZone(4, 0.5, 48, 4));
        assertTrue(CFRLevelCrossing.withinWarningZone(-4, -0.5, 48, 4));
        assertFalse(CFRLevelCrossing.withinWarningZone(5, 0.5, 48, 4));
        assertFalse(CFRLevelCrossing.withinWarningZone(-5, -0.5, 48, 4));
    }

    @Test
    void passingTheNextGraphNodeCannotReopenTheApproachWindow() {
        // One endpoint's path to the crossing goes straight back along the train's edge.
        // Include sub-block positions and distance rounding on that route.
        assertFalse(CFRLevelCrossing.withinWarningZoneOnEdge(8.8, 24.9 - 0.00000001, 16.1, 16.1, 0.5, 48, 4));
        assertFalse(CFRLevelCrossing.withinWarningZoneOnEdge(24.9 - 0.00000001, 8.8, 16.1, 0, -0.5, 48, 4));
        assertTrue(CFRLevelCrossing.withinWarningZoneOnEdge(8.8, 24.9, 16.1, 16.1, -0.5, 48, 4));
        assertTrue(CFRLevelCrossing.withinWarningZoneOnEdge(24.9, 8.8, 16.1, 0, 0.5, 48, 4));
        assertFalse(CFRLevelCrossing.withinWarningZoneOnEdge(8.8, 24.9, 16.1, 2, 0, 48, 4));
        assertTrue(CFRLevelCrossing.withinWarningZoneOnEdge(8.8, 24.9, 16.1, 2, 0, 48, 48));
        assertTrue(CFRLevelCrossing.withinWarningZoneOnEdge(2, 18.1, 16.1, 1, 0, 48, 4));
    }

    @Test
    void aRepeatedWarningSampleKeepsTheOriginalTimeline() {
        var warning = CFRCrossingCycle.CLEAR.transition(true, 100);
        assertEquals(warning, warning.transition(true, 110));
        assertEquals(0F, warning.progress(120, 0));
        assertEquals(0.5F, warning.progress(135, 0));
        assertEquals(1F, warning.progress(150, 0));
        var opening = warning.transition(false, 160);
        assertEquals(0.5F, opening.progress(175, 0));
        assertEquals(0F, opening.progress(190, 0));
        assertEquals(0.5F, opening.transition(true, 175).progress(175, 0));
    }
}
