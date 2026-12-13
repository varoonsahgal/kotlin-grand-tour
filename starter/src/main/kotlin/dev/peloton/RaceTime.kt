package dev.peloton

/** Formats a race time given in seconds as h:mm:ss, for example 15332 → "4:15:32". */
fun formatTime(totalSeconds: Int): String = TODO("format a race time")

/** Parses an "h:mm:ss" race time back to seconds, for example "4:15:32" → 15332. */
fun parseTime(text: String): Int = TODO("parse a race time")

/** A gap behind the stage winner: 0 → "s.t." (same time), 8 → "+0:08", 3723 → "+1:02:03". */
fun formatGap(gapSeconds: Int): String = TODO("format a gap")

/** Average speed in km/h for a distance in km ridden in the given number of seconds. */
fun averageSpeed(km: Double, seconds: Int): Double = TODO("compute an average speed")
