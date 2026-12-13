package dev.peloton.transponder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Reads the timing company's transponder logs. It was written in Java years ago,
 * and Peloton calls it from Kotlin. A reading line looks like "T|41|151.2|15107".
 */
@NullMarked
public class TransponderLog {

    /** Parses one line. Returns null for heartbeats, comments and lines it can't read. */
    public static @Nullable TransponderReading parseLine(String line) {
        String[] parts = line.split("\\|");
        if (parts.length != 4 || !parts[0].equals("T")) {
            return null;
        }
        try {
            return new TransponderReading(
                    Integer.parseInt(parts[1]), Double.parseDouble(parts[2]), Integer.parseInt(parts[3]));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Reads every reading in a log file and skips the lines it can't read. */
    public static List<TransponderReading> readAll(Path file) throws IOException {
        List<TransponderReading> readings = new ArrayList<>();
        for (String line : Files.readAllLines(file)) {
            @Nullable TransponderReading reading = parseLine(line);
            if (reading != null) {
                readings.add(reading);
            }
        }
        return readings;
    }
}
