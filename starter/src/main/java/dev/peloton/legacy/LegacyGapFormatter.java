package dev.peloton.legacy;

/**
 * The old timing team's gap formatter, written in Java before Peloton moved to Kotlin.
 * A gap is how far a rider finished behind the stage winner.
 */
public class LegacyGapFormatter {

    public static String format(int gapSeconds) {
        if (gapSeconds == 0) {
            return "s.t.";
        }
        int hours = gapSeconds / 3600;
        int minutes = (gapSeconds % 3600) / 60;
        int seconds = gapSeconds % 60;
        if (hours > 0) {
            return String.format("+%d:%02d:%02d", hours, minutes, seconds);
        }
        return String.format("+%d:%02d", minutes, seconds);
    }
}
