package ro.cfrsignals.config;

import java.util.Locale;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

public enum SignalFacing {
    AUTO,
    STRAIGHT,
    LEFT_45,
    RIGHT_45;

    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static SignalFacing fromSerializedName(String name) {
        for (SignalFacing facing : values()) {
            if (facing.getSerializedName().equals(name)) {
                return facing;
            }
        }
        return STRAIGHT;
    }

    public static boolean isValidNetworkId(int id) {
        return id >= 0 && id < values().length;
    }

    public static SignalFacing fromNetworkId(int id) {
        return values()[id];
    }

    public float rotationDegrees(Direction front, Vec3 trackAxis) {
        return switch (this) {
            case STRAIGHT -> 0;
            case LEFT_45 -> 45;
            case RIGHT_45 -> -45;
            case AUTO -> diagonalRotation(front, trackAxis);
        };
    }

    private static float diagonalRotation(Direction front, Vec3 axis) {
        if (axis == null || axis.x == 0 || Math.abs(axis.x) != Math.abs(axis.z)) {
            return 0;
        }
        // A rail axis is bidirectional. Choose the end in front of the support.
        double forward = axis.x * front.getStepX() + axis.z * front.getStepZ();
        Direction left = front.getCounterClockWise();
        double sideways = axis.x * left.getStepX() + axis.z * left.getStepZ();
        return forward * sideways > 0 ? 45 : -45;
    }
}
