package ro.cfrsignals.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

final class SignalFacingTest {
    @Test
    void autoChoosesTheNearestEndOfEitherDiagonal() {
        for (Direction front : Direction.Plane.HORIZONTAL) {
            Vec3 forward = Vec3.atLowerCornerOf(front.getNormal());
            Vec3 left = Vec3.atLowerCornerOf(front.getCounterClockWise().getNormal());
            Vec3 diagonal = forward.add(left);
            assertEquals(45, SignalFacing.AUTO.rotationDegrees(front, diagonal));
            assertEquals(45, SignalFacing.AUTO.rotationDegrees(front, diagonal.reverse()));
            assertEquals(-45, SignalFacing.AUTO.rotationDegrees(front, forward.subtract(left)));
            assertEquals(-45, SignalFacing.AUTO.rotationDegrees(front, left.subtract(forward)));
            assertEquals(0, SignalFacing.AUTO.rotationDegrees(front, forward));
            assertEquals(0, SignalFacing.AUTO.rotationDegrees(front, null));
        }
    }

    @Test
    void manualFacingWorksWithoutTrackAndSurvivesEditsAndReloads() {
        assertEquals(45, SignalFacing.LEFT_45.rotationDegrees(Direction.NORTH, null));
        assertEquals(-45, SignalFacing.RIGHT_45.rotationDegrees(Direction.NORTH, null));
        for (SignalFacing facing : SignalFacing.values()) {
            var config = CFRSignalConfiguration.defaults().withFacing(facing).withIdentificationText("X8");
            assertEquals(facing, config.facing());
            assertEquals(config, CFRSignalConfiguration.read(config.write()));
        }
    }

    @Test
    void oldWorldsAndWallMountsKeepStraightFacing() {
        var config = CFRSignalConfiguration.defaults().withFacing(SignalFacing.AUTO);
        var tag = config.write();
        tag.putInt("Version", 9);
        tag.remove("Facing");
        assertEquals(SignalFacing.STRAIGHT, CFRSignalConfiguration.read(tag).facing());
        assertEquals(SignalFacing.STRAIGHT, config.withMount(SignalMount.WALL).facing());
    }
}
