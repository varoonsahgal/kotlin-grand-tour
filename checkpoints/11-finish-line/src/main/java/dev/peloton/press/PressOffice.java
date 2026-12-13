package dev.peloton.press;

import dev.peloton.Classifications;
import dev.peloton.Race;
import dev.peloton.TimeStanding;
import java.util.List;

/** The press office writes its releases in Java, and needs the results from Peloton's Kotlin code. */
public class PressOffice {

    public static String finalRelease(Race race) {
        List<TimeStanding> gc = Classifications.generalClassification(race);
        TimeStanding winner = gc.get(0);
        TimeStanding second = gc.get(1);
        return winner.getRider().getName() + " wins in " + winner.getTime()
                + ", " + second.getGap().getSeconds() + " s ahead of " + second.getRider().getName() + ".";
    }
}
