package de.fitnesscoach.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Zeitraum eines Rückblicks. */
enum class RecapPeriod(val months: Int) { MONTH(1), QUARTER(3), HALF(6), YEAR(12) }

/** Start (inklusive) und Ende (exklusiv) eines Zeitraums. */
data class RecapRange(val start: LocalDate, val endExclusive: LocalDate)

/** Eingabe: ein abgeschlossenes Arbeitssatz-Datensatz (ohne Aufwärmsätze). */
data class RecapSet(
    val sessionId: String,
    val startedAt: Long,
    val exerciseId: String,
    val reps: Int,
    val weightKg: Double,
)

/** Eingabe: ein abgeschlossenes Training. */
data class RecapSession(val id: String, val startedAt: Long, val activeMillis: Long)

/** Ergebnis eines Rückblicks, alles was die Folien zeigen. */
data class RecapResult(
    val trainings: Int,
    val exercises: Int,
    val sets: Int,
    val reps: Long,
    val kg: Double,
    val activeMinutes: Long,
    /** Trainings je Wochentag, Index 0 = Montag. */
    val trainingsPerWeekday: List<Int>,
    /** Muskelgruppen nach Belastung (Zielmuskel voll, Hilfsmuskel halb), absteigend. */
    val muscles: List<Pair<String, Double>>,
    /** Häufigste Übungen: id und Anzahl Trainings, in denen sie vorkam. */
    val topExercises: List<Pair<String, Int>>,
) {
    val isEmpty get() = trainings == 0
}

/** Gegenstände, Tiere und Fahrzeuge für den Gewichts-Vergleich (ungefähre Masse in kg). */
enum class Comparison(val kg: Double) {
    DOG(25.0), SUITCASE(23.0), BIKE(15.0), PIANO(400.0), HORSE(500.0), CAR(1400.0),
    BUS(12_000.0), TRUCK(25_000.0), ELEPHANT(5_000.0), PLANE(80_000.0), WHALE(130_000.0);

    companion object {
        /** Größtes Objekt, von dem es mindestens zwei gibt. Null, wenn keins passt. */
        fun best(kg: Double): Pair<Comparison, Int>? =
            entries.sortedByDescending { it.kg }
                .map { it to (kg / it.kg).toInt() }
                .firstOrNull { it.second >= 2 }
    }
}

object Recap {
    private val zone: ZoneId = ZoneId.systemDefault()

    /** Zeitraum, der [anchor] enthält. */
    fun range(period: RecapPeriod, anchor: LocalDate): RecapRange {
        val monthStart = anchor.withDayOfMonth(1)
        val start = when (period) {
            RecapPeriod.MONTH -> monthStart
            RecapPeriod.QUARTER -> monthStart.minusMonths(((anchor.monthValue - 1) % 3).toLong())
            RecapPeriod.HALF -> monthStart.minusMonths(((anchor.monthValue - 1) % 6).toLong())
            RecapPeriod.YEAR -> LocalDate.of(anchor.year, 1, 1)
        }
        return RecapRange(start, start.plusMonths(period.months.toLong()))
    }

    /** Nächster (+1) oder vorheriger (-1) Zeitraum gleicher Art. */
    fun shift(period: RecapPeriod, range: RecapRange, direction: Int): RecapRange =
        range(period, range.start.plusMonths(direction * period.months.toLong()))

    /**
     * Berechnet den Rückblick für [range].
     * @param muscles liefert (Zielmuskeln, Hilfsmuskeln) je Übungs-ID.
     */
    fun compute(
        range: RecapRange,
        sessions: List<RecapSession>,
        sets: List<RecapSet>,
        muscles: (String) -> Pair<List<String>, List<String>>,
    ): RecapResult {
        fun inRange(t: Long): Boolean {
            val d = Instant.ofEpochMilli(t).atZone(zone).toLocalDate()
            return !d.isBefore(range.start) && d.isBefore(range.endExclusive)
        }

        val daySessions = sessions.filter { inRange(it.startedAt) }
        val daySets = sets.filter { inRange(it.startedAt) }

        val perWeekday = MutableList(7) { 0 }
        daySessions.forEach { s ->
            val idx = Instant.ofEpochMilli(s.startedAt).atZone(zone).dayOfWeek.value - 1
            perWeekday[idx]++
        }

        // Anzahl Sätze je (Training, Übung), für Muskel-Belastung und Übungs-Häufigkeit
        val setsPerPair = daySets.groupBy { it.sessionId to it.exerciseId }.mapValues { it.value.size }

        val raw = HashMap<String, Double>()
        setsPerPair.forEach { (pair, count) ->
            val (primary, secondary) = muscles(pair.second)
            primary.forEach { raw[it] = (raw[it] ?: 0.0) + count }
            secondary.forEach { raw[it] = (raw[it] ?: 0.0) + count * 0.5 }
        }

        val topExercises = setsPerPair.keys
            .groupingBy { it.second }.eachCount()
            .entries.sortedByDescending { it.value }
            .take(3)
            .map { it.key to it.value }

        return RecapResult(
            trainings = daySessions.size,
            exercises = setsPerPair.size,
            sets = daySets.size,
            reps = daySets.sumOf { it.reps.toLong() },
            kg = daySets.sumOf { it.reps * it.weightKg },
            activeMinutes = daySessions.sumOf { it.activeMillis } / 60_000,
            trainingsPerWeekday = perWeekday,
            muscles = raw.entries.sortedByDescending { it.value }.map { it.key to it.value },
            topExercises = topExercises,
        )
    }
}
