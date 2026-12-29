package ro.cfrsignals.config;

import java.util.Locale;
import java.util.Optional;
import ro.cfrsignals.block.CFRTracksideSignBlock.Kind;

public record TracksideInscription(String first, String second) {
    public static final String HALTA = "HALTA";
    public static final String POINT_OF_STOP = "P.O.";

    public String haltHeading() {
        return POINT_OF_STOP.equals(second) ? POINT_OF_STOP : HALTA;
    }

    public static TracksideInscription defaults(Kind kind) {
        return new TracksideInscription(kind.defaultFirst, kind.defaultSecond);
    }

    public static Optional<TracksideInscription> parse(Kind kind, String first, String second) {
        first = first.strip();
        second = second.strip();
        if (first.length() > Kind.MAX_TEXT || second.length() > Kind.MAX_TEXT) {
            return Optional.empty();
        }
        return switch (kind) {
            case KILOMETRE -> numbers(first, second, 0, 9999, 0, 0, false);
            case HECTOMETRE -> numbers(first, second, 0, 9999, 0, 9, true);
            case GRADIENT -> numbers(first, second, -99, 99, 1, 9999, true);
            case PLATFORM -> numbers(first, second, 1, 99, 0, 99, true);
            case SPEED -> first.equalsIgnoreCase("VS") ? Optional.of(new TracksideInscription("VS", ""))
                    : numbers(first, second, 1, 999, 0, 9999, true);
            case HALT, STATION, STATION_BLUE -> {
                var name = kind == Kind.HALT ? first : first.toUpperCase(Locale.ROOT);
                boolean valid = !name.isEmpty() && name.length() <= Kind.MAX_TEXT
                        && name.codePoints().allMatch(c -> Character.isLetterOrDigit(c) || " -.'/".indexOf(c) >= 0);
                if (kind == Kind.HALT && !second.isEmpty() && !HALTA.equals(second) && !POINT_OF_STOP.equals(second)) {
                    yield Optional.empty();
                }
                yield valid ? Optional.of(new TracksideInscription(name, kind == Kind.HALT ? second : "")) : Optional.empty();
            }
        };
    }

    private static Optional<TracksideInscription> numbers(String first, String second, int minFirst, int maxFirst,
            int minSecond, int maxSecond, boolean twoFields) {
        if (!validInteger(first, minFirst < 0) || twoFields && !validInteger(second, false)) {
            return Optional.empty();
        }
        int a = Integer.parseInt(first);
        int b = twoFields ? Integer.parseInt(second) : 0;
        if (a < minFirst || a > maxFirst || b < minSecond || b > maxSecond) {
            return Optional.empty();
        }
        return Optional.of(new TracksideInscription(Integer.toString(a), twoFields ? Integer.toString(b) : ""));
    }

    private static boolean validInteger(String value, boolean signed) {
        if (signed && value.startsWith("-")) {
            value = value.substring(1);
        }
        return !value.isEmpty() && value.length() <= 4 && value.chars().allMatch(c -> c >= '0' && c <= '9');
    }
}
