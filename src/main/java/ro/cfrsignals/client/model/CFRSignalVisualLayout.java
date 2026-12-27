package ro.cfrsignals.client.model;

import ro.cfrsignals.config.CFRSignalConfiguration;
import ro.cfrsignals.config.CFRSignalConfiguration.SignalFamily;
import ro.cfrsignals.config.AuxiliaryIndicator;
import ro.cfrsignals.config.IdentificationPlatePosition;
import ro.cfrsignals.config.SignalHeadAlignment;
import ro.cfrsignals.config.SignalMount;

public final class CFRSignalVisualLayout {
    private static final double SIDE_HEAD_OFFSET_X = 8.5D / 16.0D;
    // The rear rail meets the mounting bracket. Leave the housing clear of the pole.
    private static final double HEAD_FORWARD_OFFSET_Z = -3.5D / 16.0D;
    // Inline semaphore housings are much deeper than electric heads. Move the complete
    // mechanism six model units forward, leaving only its rear edge on the pole.
    private static final double MECHANICAL_INLINE_FORWARD_OFFSET_Z = -6.0D / 16.0D;
    private static final double DWARF_HEAD_OFFSET_Y = 0.29D;
    private static final float MECHANICAL_SEMAPHORE_SCALE = 1.15F;
    private static final float IDENTIFICATION_PLATE_SCALE = 1.6F;
    private static final float BRIDGE_IDENTIFICATION_PLATE_SCALE = 1.2F;
    private static final float IDENTIFICATION_TEXT_BASE_SCALE = 0.0125F;
    private static final float IDENTIFICATION_TEXT_MAX_WIDTH = 0.33F;
    private static final double IDENTIFICATION_TEXT_OFFSET_Z = 0.32D;
    private static final float IDENTIFICATION_TEXT_Y_ROTATION = 180.0F;
    private static final double IDENTIFICATION_TEXT_RENDER_DISTANCE = 48.0D;

    private CFRSignalVisualLayout() {
    }

    public static double headOffsetX(SignalHeadAlignment alignment) {
        return switch (alignment) {
            case LEFT -> -SIDE_HEAD_OFFSET_X;
            case CENTER -> 0.0D;
            case RIGHT -> SIDE_HEAD_OFFSET_X;
        };
    }

    public static double headForwardOffsetZ() {
        return HEAD_FORWARD_OFFSET_Z;
    }

    public static double headForwardOffsetZ(SignalMount mount) {
        return switch (mount) {
            case CANTILEVER -> -6.0 / 16;
            case WALL -> HEAD_FORWARD_OFFSET_Z;
            default -> -5.25 / 16;
        };
    }

    public static double mechanicalInlineForwardOffsetZ() {
        return MECHANICAL_INLINE_FORWARD_OFFSET_Z;
    }

    public static double dwarfHeadOffsetY() {
        return DWARF_HEAD_OFFSET_Y;
    }

    /** Face dimensions in blocks, measured from the mounting origin before the mast translation. */
    public record HeadLayout(float scale, double originY, double bottom, double top,
            boolean hasLowerPanel, boolean hasUpperPanel) {
        public double lowerPanelY() {
            return (bottom - originY) / scale + 5.0 / 16;
        }

        public double upperPanelY() {
            return (top - originY) / scale;
        }
    }

    public static HeadLayout headLayout(CFRSignalConfiguration configuration) {
        SignalFamily family = configuration.family();
        float scale = switch (family) {
            case TWO_LIGHT, THREE_LIGHT, TMV -> 1.6F;
            case SHUNTING, LEGACY_DWARF_ENTRY -> 1.25F;
            case REPEATER, EMERGENCY -> 1.3F;
            case MECHANICAL_SEMAPHORE -> throw new IllegalArgumentException("Semaphore uses its own pivot");
        };
        double lower = switch (family) {
            case THREE_LIGHT -> -1;
            case TMV -> 0;
            case REPEATER -> 2;
            case EMERGENCY -> 8 - 4.5 * Math.sqrt(2);
            default -> 0.5;
        };
        double upper = switch (family) {
            case THREE_LIGHT -> 18.5;
            case TMV -> 16;
            case REPEATER -> 14;
            case EMERGENCY -> 8 + 4.5 * Math.sqrt(2);
            default -> 15.5;
        };
        // A hanging head grows down from the collar. Other heads grow up from the lower mount.
        double origin = configuration.mount() == SignalMount.CANTILEVER
                ? (15.5 - upper * scale) / 16
                : (0.5 - lower * scale) / 16;
        AuxiliaryIndicator indicator = configuration.auxiliaryIndicator();
        boolean upperPanel = family == SignalFamily.TMV && configuration.mount() != SignalMount.CANTILEVER
                && switch (indicator) {
                    case SPEED_30, SPEED_60, SPEED_80, SPEED_100 -> true;
                    default -> false;
                };
        boolean lowerPanel = family == SignalFamily.TMV || indicator.visible();
        // The panel model's origin is its upper edge. Keep a gap for the two mounting lugs.
        double panelTop = lower - 0.75;
        double upperPanelTop = upper + 5.75;
        double bottom = origin + (lowerPanel ? panelTop - 5 : lower) * scale / 16;
        double top = origin + (upperPanel ? upperPanelTop : upper) * scale / 16;
        return new HeadLayout(scale, origin, bottom, top, lowerPanel, upperPanel);
    }

    public static double plateOffset(CFRSignalConfiguration configuration) {
        SignalMount mount = configuration.mount();
        IdentificationPlatePosition position = configuration.identificationPlatePosition();
        double offset = identificationPlateOffsetFromHead(mount, position);
        if (configuration.family() == SignalFamily.MECHANICAL_SEMAPHORE) {
            return offset;
        }
        double bottom = headLayout(configuration).bottom();
        double plateTop = 3 * plateScale(mount) / 16;
        if (mount == SignalMount.CANTILEVER) {
            double gap = switch (position) {
                case HIGH -> 0.025;
                case NORMAL -> 0.1;
                case LOW -> 0.2;
            };
            return bottom - plateTop - gap;
        }
        // Allow space for the speed panel below the lamps, including the permanently fitted TMV panel.
        double adjusted = offset + Math.min(0, bottom - 0.5 / 16);
        return Math.min(adjusted, bottom - plateTop - 0.02);
    }

    public static float plateScale(SignalMount mount) {
        return switch (mount) {
            case WALL -> 0.85F;
            case CANTILEVER, POLE_INLINE -> bridgeIdentificationPlateScale();
            default -> identificationPlateScale();
        };
    }

    public static float mechanicalSemaphoreScale() {
        return MECHANICAL_SEMAPHORE_SCALE;
    }

    public static float mechanicalArmScaleX(SignalHeadAlignment alignment) {
        return alignment == SignalHeadAlignment.LEFT ? -1.0F : 1.0F;
    }

    public static float identificationPlateScale() {
        return IDENTIFICATION_PLATE_SCALE;
    }

    public static float bridgeIdentificationPlateScale() {
        return BRIDGE_IDENTIFICATION_PLATE_SCALE;
    }

    public static float identificationTextScale(int pixelWidth) {
        if (pixelWidth <= 0) {
            return IDENTIFICATION_TEXT_BASE_SCALE;
        }
        return Math.min(
                IDENTIFICATION_TEXT_BASE_SCALE,
                IDENTIFICATION_TEXT_MAX_WIDTH / pixelWidth
        );
    }

    public static boolean shouldRenderIdentificationText(double squaredDistance) {
        return squaredDistance <= IDENTIFICATION_TEXT_RENDER_DISTANCE * IDENTIFICATION_TEXT_RENDER_DISTANCE;
    }

    public static double identificationTextOffsetZ() {
        return IDENTIFICATION_TEXT_OFFSET_Z;
    }

    public static float identificationTextYRotation() {
        return IDENTIFICATION_TEXT_Y_ROTATION;
    }

    public static double identificationPlateOffsetY(
            SignalFamily family,
            int renderedMastHeight,
            IdentificationPlatePosition position
    ) {
        double normalOffset = family == SignalFamily.MECHANICAL_SEMAPHORE ? 1.95D : 0.95D;
        double positionOffset = switch (position) {
            case HIGH -> family == SignalFamily.MECHANICAL_SEMAPHORE ? 0.6D : 0.15D;
            case NORMAL -> 0.0D;
            case LOW -> -0.6D;
        };
        return renderedMastHeight - normalOffset + positionOffset;
    }

    /** Plate position relative to the physical signal-head block. */
    public static double identificationPlateOffsetFromHead(
            SignalMount mount,
            IdentificationPlatePosition position
    ) {
        double normalOffset = switch (mount) {
            case WALL -> -0.35D;
            case CANTILEVER, POLE_INLINE -> -0.25D;
            default -> -0.55D;
        };
        double positionOffset = switch (position) {
            case HIGH -> mount == SignalMount.CANTILEVER || mount == SignalMount.POLE_INLINE
                    ? 0.10D
                    : 0.30D;
            case NORMAL -> 0.0D;
            case LOW -> mount == SignalMount.CANTILEVER || mount == SignalMount.POLE_INLINE
                    ? -0.10D
                    : -0.30D;
        };
        return normalOffset + positionOffset;
    }

    public static boolean needsSideBracket(SignalHeadAlignment alignment) {
        return alignment != SignalHeadAlignment.CENTER;
    }

    public static boolean mirrorSideBracket(SignalHeadAlignment alignment) {
        return alignment == SignalHeadAlignment.LEFT;
    }
}
