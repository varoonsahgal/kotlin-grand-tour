package dev.peloton

/** Formats a race time given in seconds as h:mm:ss, for example 15332 → "4:15:32". */
fun formatTime(totalSeconds: Int): String {
    val hours = totalSeconds / 3600
    val minutes = totalSeconds % 3600 / 60
    val seconds = totalSeconds % 60
    return "$hours:${twoDigits(minutes)}:${twoDigits(seconds)}"
}

/** Parses an "h:mm:ss" race time back to seconds, for example "4:15:32" → 15332. */
fun parseTime(text: String): Int {
    val parts = text.trim().split(":")
    require(parts.size == 3) { "Expected h:mm:ss but got '$text'" }
    val (hours, minutes, seconds) = parts.map { it.toInt() }
    require(minutes in 0..59 && seconds in 0..59) { "Minutes and seconds must be 0–59 in '$text'" }
    return hours * 3600 + minutes * 60 + seconds
}

/** A gap behind the stage winner: 0 → "s.t." (same time), 8 → "+0:08", 3723 → "+1:02:03". */
fun formatGap(gapSeconds: Int): String = when {
    gapSeconds == 0 -> "s.t."
    gapSeconds < 3600 -> "+${gapSeconds / 60}:${twoDigits(gapSeconds % 60)}"
    else -> "+${formatTime(gapSeconds)}"
}

/** Average speed in km/h for a distance in km ridden in the given number of seconds. */
fun averageSpeed(km: Double, seconds: Int): Double = km / (seconds / 3600.0)

private fun twoDigits(n: Int): String = n.toString().padStart(2, '0')

/**
 * A race time or a gap, in whole seconds. At run time it's a plain Int: the wrapper costs nothing,
 * but the compiler won't let you mix it up with a bib number or a points total.
 */
@JvmInline
value class RaceTime(val seconds: Int) : Comparable<RaceTime> {
    operator fun plus(other: RaceTime) = RaceTime(seconds + other.seconds)
    operator fun minus(other: RaceTime) = RaceTime(seconds - other.seconds)
    override fun compareTo(other: RaceTime) = seconds.compareTo(other.seconds)
    override fun toString() = formatTime(seconds)

    companion object {
        val ZERO = RaceTime(0)
        fun parse(text: String) = RaceTime(parseTime(text))
    }
}

/** This time shown as a gap behind the winner: "s.t.", "+0:08" or "+1:02:03". */
fun RaceTime.asGap(): String = formatGap(seconds)

val Int.seconds: RaceTime get() = RaceTime(this)
val Int.minutes: RaceTime get() = RaceTime(this * 60)

/** Like [RaceTime.parse], but returns null instead of throwing for text that isn't a time. */
fun RaceTime.Companion.parseOrNull(text: String): RaceTime? = runCatching { parse(text) }.getOrNull()
