package ro.cfrsignals.config;

import org.junit.jupiter.api.Test;
import ro.cfrsignals.block.CFRTracksideSignBlock.Kind;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TracksideInscriptionTest {
    @Test
    void platformBoardsValidatePlatformAndOptionalTrackNumbers() {
        assertEquals(new TracksideInscription("2", "0"),
                TracksideInscription.parse(Kind.PLATFORM, "02", "0").orElseThrow());
        assertEquals(new TracksideInscription("2", "4"),
                TracksideInscription.parse(Kind.PLATFORM, "2", "4").orElseThrow());
        assertTrue(TracksideInscription.parse(Kind.PLATFORM, "0", "4").isEmpty());
        assertTrue(TracksideInscription.parse(Kind.PLATFORM, "1", "100").isEmpty());
    }

    @Test
    void distanceMarkersValidateEachPart() {
        assertEquals(new TracksideInscription("32", ""), TracksideInscription.parse(Kind.KILOMETRE, "0032", "").orElseThrow());
        assertEquals(new TracksideInscription("32", "9"), TracksideInscription.parse(Kind.HECTOMETRE, "32", "9").orElseThrow());
        assertTrue(TracksideInscription.parse(Kind.HECTOMETRE, "32", "10").isEmpty());
        assertTrue(TracksideInscription.parse(Kind.KILOMETRE, "-32", "").isEmpty());
    }

    @Test
    void gradientAndSpeedValidateDifferentRanges() {
        assertEquals(new TracksideInscription("-8", "750"), TracksideInscription.parse(Kind.GRADIENT, "-8", "750").orElseThrow());
        assertTrue(TracksideInscription.parse(Kind.GRADIENT, "0", "0").isEmpty());
        assertEquals(new TracksideInscription("60", "0"), TracksideInscription.parse(Kind.SPEED, "60", "0").orElseThrow());
        assertEquals(new TracksideInscription("VS", ""), TracksideInscription.parse(Kind.SPEED, "vs", "").orElseThrow());
        assertTrue(TracksideInscription.parse(Kind.SPEED, "2147483648", "0").isEmpty());
    }

    @Test
    void haltNamesPreserveCaseAndSupportBothHeadings() {
        var old = TracksideInscription.parse(Kind.HALT, "NEPTUN", "").orElseThrow();
        assertEquals("HALTA", old.haltHeading());
        for (String heading : new String[]{"P.O.", "HALTA"}) {
            var sign = TracksideInscription.parse(Kind.HALT, "  Negreni Șes  ", heading).orElseThrow();
            assertEquals("Negreni Șes", sign.first());
            assertEquals(heading, sign.haltHeading());
        }
        assertTrue(TracksideInscription.parse(Kind.HALT, "Negreni", "Other").isEmpty());
    }

    @Test
    void namesKeepRomanianDiacriticsAndRejectFormattingCodes() {
        assertEquals(new TracksideInscription("BUCUREȘTI NORD", ""),
                TracksideInscription.parse(Kind.STATION, " București Nord ", "").orElseThrow());
        assertTrue(TracksideInscription.parse(Kind.HALT, "§1Neptun", "").isEmpty());
        assertTrue(TracksideInscription.parse(Kind.STATION, "A".repeat(33), "").isEmpty());
    }
}
