package dev.peloton

fun main(args: Array<String>) {
    println("🚴 Peloton · Kotlin ${KotlinVersion.CURRENT} · JDK ${Runtime.version().feature()}")
    when (args.firstOrNull()) {
        "stage" -> printStage(args.getOrNull(1)?.toIntOrNull() ?: 1)
        else -> println("Usage: stage <number>")
    }
}

fun printStage(stage: Int) {
    val riders = readRiders().associateBy { it.bib }
    val results = readResults(stage)
    val winnerTime = requireNotNull(results.first().time) { "The stage winner has no time" }

    println("🏁 Stage $stage · ${results.size} riders")
    results.take(10).forEachIndexed { index, result ->
        println(resultLine(index + 1, result, riders[result.bib], winnerTime))
    }
    for (result in results.filter { it.status != null }) {
        println("   ${result.status}  ${riders[result.bib]?.name ?: "Unknown rider #${result.bib}"}")
    }
}

fun resultLine(place: Int, result: StageResult, rider: Rider?, winnerTime: Int): String {
    val name = rider?.name ?: "Unknown rider"
    val nation = rider?.nation ?: "—"
    val team = rider?.team ?: ""
    val time = when {
        result.time == null -> result.status ?: "?"
        place == 1 -> formatTime(result.time)
        else -> formatGap(result.time - winnerTime)
    }
    return "${place.toString().padStart(3)}  ${name.padEnd(20)} ${nation.padEnd(3)}  ${team.padEnd(20)} ${time.padStart(8)}"
}
