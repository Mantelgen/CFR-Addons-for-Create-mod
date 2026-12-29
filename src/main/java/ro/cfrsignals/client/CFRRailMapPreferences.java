package ro.cfrsignals.client;

import net.neoforged.neoforge.common.ModConfigSpec;
import ro.cfrsignals.network.RailMapPayload.Kind;

public final class CFRRailMapPreferences {
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.EnumValue<Stops> STOPS;
    private static final ModConfigSpec.BooleanValue LABELS;

    static {
        var builder = new ModConfigSpec.Builder();
        STOPS = builder.defineEnum("stopMarkers", Stops.CREATE);
        LABELS = builder.define("showLabels", true);
        SPEC = builder.build();
    }

    private CFRRailMapPreferences() {}

    public static Stops stops() {
        return STOPS.get();
    }

    public static void setStops(Stops stops) {
        STOPS.set(stops);
        SPEC.save();
    }

    public static boolean labels() {
        return LABELS.get();
    }

    public static void setLabels(boolean labels) {
        LABELS.set(labels);
        SPEC.save();
    }

    public enum Stops {
        CREATE, CFR, BOTH;

        public boolean shows(Kind kind) {
            return !kind.stop() || switch (this) {
                case CREATE -> kind == Kind.STATION;
                case CFR -> kind != Kind.STATION;
                case BOTH -> true;
            };
        }

        public Stops next() {
            return switch (this) {
                case CREATE -> CFR;
                case CFR -> BOTH;
                case BOTH -> CREATE;
            };
        }
    }
}
