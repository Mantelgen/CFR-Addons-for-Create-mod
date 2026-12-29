package ro.cfrsignals.client.screen;

import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphics;
import ro.cfrsignals.config.CFRSignalConfiguration.SignalFamily;
import ro.cfrsignals.network.RailMapPayload.Kind;
import ro.cfrsignals.network.RailMapPayload.Marker;
import ro.cfrsignals.network.RailMapPayload.Status;

final class CFRRailMapSymbols {
    private static final int CASE = 0xFF101A20;
    private static final int EDGE = 0xFF637681;
    private static final int DARK = 0xFF283841;
    private static final int RED = 0xFFFF574E;
    private static final int AMBER = 0xFFFFD75C;
    private static final int GREEN = 0xFF69F59F;
    private static final int BLUE = 0xFF6DADFF;
    private static final int WHITE = 0xFFFFF1D2;

    private CFRRailMapSymbols() {}

    static int aspect(Marker marker) {
        return switch (marker.status()) {
            case RED -> marker.family() == SignalFamily.SHUNTING ? BLUE : RED;
            case GREEN -> switch (marker.family()) {
                case SHUNTING, LEGACY_DWARF_ENTRY -> WHITE;
                case EMERGENCY -> DARK;
                default -> GREEN;
            };
            case YELLOW -> AMBER;
            default -> DARK;
        };
    }

    static String aspectKey(Marker marker) {
        if (marker.kind() == Kind.SIGNAL) {
            if (marker.family() == SignalFamily.SHUNTING && marker.status() == Status.RED) {
                return "blue_stop";
            }
            if ((marker.family() == SignalFamily.SHUNTING || marker.family() == SignalFamily.LEGACY_DWARF_ENTRY)
                    && marker.status() == Status.GREEN) {
                return "white_proceed";
            }
            if (marker.family() == SignalFamily.EMERGENCY && marker.status() == Status.GREEN) {
                return "off";
            }
        }
        return marker.status().name().toLowerCase(java.util.Locale.ROOT);
    }

    static void signal(GuiGraphics g, Marker marker, int x, int y) {
        int active = aspect(marker);
        boolean stop = marker.status() == Status.RED;
        boolean clear = marker.status() == Status.GREEN;
        switch (marker.family()) {
            case MECHANICAL_SEMAPHORE -> {
                g.fill(x - 4, y - 5, x - 2, y + 6, EDGE);
                g.pose().pushPose();
                g.pose().translate(x - 3, y + 1, 0);
                if (clear) {
                    g.pose().mulPose(Axis.ZP.rotationDegrees(-45));
                }
                g.fill(-1, -2, 7, 2, stop ? RED : 0xFFB34338);
                g.fill(0, -1, 5, 1, WHITE);
                g.pose().popPose();
            }
            case EMERGENCY -> {
                for (int i = -4; i <= 4; i++) {
                    int half = 4 - Math.abs(i);
                    g.fill(x - half, y + i, x + half + 1, y + i + 1, EDGE);
                }
                lamp(g, x, y, active);
            }
            case REPEATER -> {
                g.fill(x - 5, y - 5, x + 5, y + 5, EDGE);
                g.fill(x - 4, y - 4, x + 4, y + 4, CASE);
                if (marker.status() != Status.OFF) {
                    g.fill(x - 2, y - 3, x, y + 3, active);
                    if (!clear) {
                        g.fill(x, y - 3, x + 3, y - 1, active);
                    }
                    if (stop) {
                        g.fill(x, y + 1, x + 3, y + 3, active);
                    }
                }
            }
            default -> {
                boolean triple = marker.family().supportsYellow();
                int top = y - (triple ? 7 : 5);
                g.fill(x - 4, top, x + 5, y + 7, EDGE);
                g.fill(x - 3, top + 1, x + 4, y + 6, CASE);
                if (triple) {
                    lamp(g, x, y - 4, marker.status() == Status.YELLOW ? active : DARK);
                }
                lamp(g, x, triple ? y : y - 2, clear ? active : DARK);
                lamp(g, x, triple ? y + 4 : y + 3, stop ? active : DARK);
                switch (marker.family()) {
                    case TMV -> g.fill(x - 3, y + 7, x + 4, y + 9, AMBER);
                    case LEGACY_DWARF_ENTRY -> g.fill(x - 5, y + 6, x + 6, y + 8, EDGE);
                    default -> {}
                }
            }
        }
        if (!marker.live()) {
            g.fill(x + 4, y + 4, x + 7, y + 7, EDGE);
        }
    }

    static void stop(GuiGraphics g, Kind kind, int x, int y, int color) {
        if (kind == Kind.STATION) {
            g.fill(x - 5, y - 4, x + 5, y + 4, CASE);
            g.fill(x - 4, y - 3, x + 4, y + 3, color);
            g.hLine(x - 2, x + 1, y, CASE);
        } else {
            g.fill(x - 5, y - 4, x + 6, y + 3, color);
            g.fill(x - 4, y - 3, x + 5, y + 2, 0xFF224865);
            g.hLine(x - 2, x + 2, y - 1, color);
            if (kind == Kind.POINT_OF_STOP) {
                g.fill(x - 3, y + 3, x - 2, y + 5, color);
                g.fill(x + 3, y + 3, x + 4, y + 5, color);
            }
        }
    }

    private static void lamp(GuiGraphics g, int x, int y, int color) {
        if (color != DARK) {
            g.fill(x - 2, y - 2, x + 3, y + 3, 0x60000000 | (color & 0xFFFFFF));
        }
        g.fill(x - 1, y - 1, x + 2, y + 2, color);
    }
}
