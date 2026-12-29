package ro.cfrsignals.railway;

import java.util.Objects;
import java.util.UUID;

public final class CFRStationAnnouncements {
    private boolean observed;
    private UUID previous;

    public void reset() {
        observed = false;
        previous = null;
    }

    public Transition sample(UUID present, Mode mode) {
        UUID before = previous;
        previous = present;
        if (!observed) {
            observed = true;
            return null;
        }
        if (Objects.equals(before, present)) {
            return null;
        }
        if (present != null && mode != Mode.DEPARTURES) {
            return new Transition(present, true);
        }
        return before != null && mode != Mode.ARRIVALS ? new Transition(before, false) : null;
    }

    public enum Mode { BOTH, ARRIVALS, DEPARTURES }

    public record Transition(UUID train, boolean arrival) {}
}
