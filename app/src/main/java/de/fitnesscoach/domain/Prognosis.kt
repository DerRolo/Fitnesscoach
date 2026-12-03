package de.fitnesscoach.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/** Prognose für Übungsziele (SPEC 7.4): lineare Regression über die letzten Trainings. */
object Prognosis {
    /** Mindestanzahl Trainings und Zeitspanne für eine Prognose. */
    const val MIN_POINTS = 3
    const val MIN_SPAN_DAYS = 14
    const val WINDOW_DAYS = 120
    const val MAX_DAYS = 730

    sealed interface Result {
        data object Reached : Result
        data object TooFewData : Result
        data object NoTrend : Result
        data class At(val timeMs: Long) : Result
    }

    /** Zeitpunkt, an dem [target] beim aktuellen Trend erreicht wird. points = (Zeit, Wert). */
    fun reach(points: List<Pair<Long, Double>>, target: Double, nowMs: Long): Result {
        if (points.isEmpty()) return Result.TooFewData
        if (points.maxOf { it.second } >= target - 1e-6) return Result.Reached
        val from = nowMs - TimeUnit.DAYS.toMillis(WINDOW_DAYS.toLong())
        val p = points.filter { it.first >= from }
        if (p.size < MIN_POINTS) return Result.TooFewData
        val day = TimeUnit.DAYS.toMillis(1).toDouble()
        val t0 = p.first().first
        val xs = p.map { (it.first - t0) / day }
        val ys = p.map { it.second }
        if (xs.last() - xs.first() < MIN_SPAN_DAYS) return Result.TooFewData
        val mx = xs.average(); val my = ys.average()
        val sxx = xs.sumOf { (it - mx) * (it - mx) }
        if (sxx <= 0.0) return Result.TooFewData
        val slope = xs.indices.sumOf { (xs[it] - mx) * (ys[it] - my) } / sxx
        if (slope <= 1e-4) return Result.NoTrend
        val intercept = my - slope * mx
        val xTarget = (target - intercept) / slope
        val at = t0 + (xTarget * day).toLong()
        val days = (at - nowMs) / day
        return if (days > MAX_DAYS) Result.NoTrend else Result.At(maxOf(at, nowMs))
    }
}

/** Leichte Woche (SPEC 12.4). */
object Deload {
    /**
     * Anzahl Kalenderwochen in Folge mit mindestens einem Training, rückwärts ab der aktuellen
     * (bzw. letzten) Woche, gezählt nur ab [sinceMs].
     */
    fun weeksInRow(times: List<Long>, sinceMs: Long, today: LocalDate = LocalDate.now()): Int {
        val zone = ZoneId.systemDefault()
        val weeks = times.filter { it >= sinceMs }
            .map { Streak.weekStart(Instant.ofEpochMilli(it).atZone(zone).toLocalDate()) }.toSet()
        var w = Streak.weekStart(today)
        if (w !in weeks) w = w.minusWeeks(1)
        var n = 0
        while (w in weeks) { n++; w = w.minusWeeks(1) }
        return n
    }

    /** Übungen, deren e1RM über die letzten Trainings stagniert. */
    fun stagnating(perExercise: Map<String, List<Double>>): Int = perExercise.values.count { TrainingMath.stagnates(it) }
}
