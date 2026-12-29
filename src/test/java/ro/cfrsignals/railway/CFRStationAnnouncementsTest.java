package ro.cfrsignals.railway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import ro.cfrsignals.railway.CFRStationAnnouncements.Mode;
import ro.cfrsignals.railway.CFRStationAnnouncements.Transition;

class CFRStationAnnouncementsTest {
    private static final UUID INTERREGIO = UUID.fromString("185a514c-178c-44db-ab00-1ff91db5b8c2");

    @Test
    void announcesEachTransitionOnce() {
        var tracker = new CFRStationAnnouncements();
        assertNull(tracker.sample(null, Mode.BOTH));
        assertEquals(new Transition(INTERREGIO, true), tracker.sample(INTERREGIO, Mode.BOTH));
        assertNull(tracker.sample(INTERREGIO, Mode.BOTH));
        assertEquals(new Transition(INTERREGIO, false), tracker.sample(null, Mode.BOTH));
        assertNull(tracker.sample(null, Mode.BOTH));
    }

    @Test
    void reloadingAnOccupiedStationEstablishesABaseline() {
        var tracker = new CFRStationAnnouncements();
        tracker.sample(null, Mode.BOTH);
        tracker.reset();
        assertNull(tracker.sample(INTERREGIO, Mode.BOTH));
        assertEquals(new Transition(INTERREGIO, false), tracker.sample(null, Mode.BOTH));
    }

    @Test
    void respectsTheAnnouncementMode() {
        var tracker = new CFRStationAnnouncements();
        tracker.sample(null, Mode.DEPARTURES);
        assertNull(tracker.sample(INTERREGIO, Mode.DEPARTURES));
        assertEquals(new Transition(INTERREGIO, false), tracker.sample(null, Mode.DEPARTURES));
        assertEquals(new Transition(INTERREGIO, true), tracker.sample(INTERREGIO, Mode.ARRIVALS));
        assertNull(tracker.sample(null, Mode.ARRIVALS));
    }
}
