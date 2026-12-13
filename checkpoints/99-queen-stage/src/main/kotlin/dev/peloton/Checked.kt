package dev.peloton

/** One thing wrong with one line of a results file. */
sealed interface Problem {
    val line: Int
    val message: String

    data class MissingFields(override val line: Int, val found: Int) : Problem {
        override val message get() = "expected 6 fields but found $found"
    }

    data class NotANumber(override val line: Int, val field: String, val text: String) : Problem {
        override val message get() = "$field '$text' is not a number"
    }

    data class NegativeNumber(override val line: Int, val field: String, val value: Int) : Problem {
        override val message get() = "$field can't be negative ($value)"
    }

    data class MissingTime(override val line: Int) : Problem {
        override val message get() = "a rider who finished needs a time"
    }

    data class BadTime(override val line: Int, val text: String) : Problem {
        override val message get() = "'$text' is not a time (h:mm:ss)"
    }

    data class UnknownStatus(override val line: Int, val status: String) : Problem {
        override val message get() = "unknown status '$status' (expected DNF, DNS or OTL)"
    }

    data class UnknownRider(override val line: Int, val bib: Int) : Problem {
        override val message get() = "bib $bib is not on the start list"
    }

    data class DuplicateRider(override val line: Int, val bib: Int, val firstLine: Int) : Problem {
        override val message get() = "bib $bib already appears on line $firstLine"
    }
}

/**
 * Either a value, or every problem that stopped us building it.
 * `out T` and `Nothing` let one Invalid stand in for any Checked<T>.
 */
sealed interface Checked<out T> {
    data class Valid<T>(val value: T) : Checked<T>
    data class Invalid(val problems: List<Problem>) : Checked<Nothing>
}

/** Checks a whole results file and reports every problem, instead of stopping at the first. */
fun checkResults(lines: List<String>, race: Race): Checked<List<StageResult>> {
    val results = mutableListOf<StageResult>()
    val problems = mutableListOf<Problem>()
    val firstLineOf = mutableMapOf<Int, Int>()

    for ((index, text) in lines.withIndex()) {
        val lineNumber = index + 1
        if (text.isBlank() || text.startsWith("#") || text.startsWith("bib,")) continue
        when (val checked = checkLine(lineNumber, text, race)) {
            is Checked.Invalid -> problems += checked.problems
            is Checked.Valid -> {
                val result = checked.value
                val first = firstLineOf.putIfAbsent(result.bib, lineNumber)
                if (first != null) problems += Problem.DuplicateRider(lineNumber, result.bib, first)
                else results += result
            }
        }
    }
    return if (problems.isEmpty()) Checked.Valid(results) else Checked.Invalid(problems)
}

/** Checks one line: collects every problem on it, and builds the result only if there are none. */
fun checkLine(line: Int, text: String, race: Race): Checked<StageResult> {
    val fields = text.split(",").map { it.trim() }
    if (fields.size != 6) return Checked.Invalid(listOf(Problem.MissingFields(line, fields.size)))
    val (bibText, timeText, bonusText, sprintText, komText) = fields
    val status = fields[5]

    val problems = buildList {
        fun checkNumber(field: String, text: String): Int? {
            val value = text.toIntOrNull()
            when {
                value == null -> add(Problem.NotANumber(line, field, text))
                value < 0 -> add(Problem.NegativeNumber(line, field, value))
            }
            return value
        }

        val bib = checkNumber("bib", bibText)
        if (bib != null && race.rider(bib) == null) add(Problem.UnknownRider(line, bib))
        when {
            timeText.isEmpty() && status in setOf("", "OTL") -> add(Problem.MissingTime(line))
            timeText.isNotEmpty() && RaceTime.parseOrNull(timeText) == null -> add(Problem.BadTime(line, timeText))
        }
        checkNumber("bonus", bonusText)
        checkNumber("sprint", sprintText)
        checkNumber("kom", komText)
        if (status !in setOf("", "DNF", "DNS", "OTL")) add(Problem.UnknownStatus(line, status))
    }

    if (problems.isNotEmpty()) return Checked.Invalid(problems)
    val result = parseResult(text) ?: error("Line $line passed every check but didn't parse")
    return Checked.Valid(result)
}
