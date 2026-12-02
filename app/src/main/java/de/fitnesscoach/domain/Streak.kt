package de.fitnesscoach.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

data class StreakState(val weeks: Int, val currentWeekDone: Boolean)

/** Streak = Kalenderwochen (Mo–So) in Folge mit mindestens einem abgeschlossenen Training (SPEC 9.9). */
object Streak {
    fun compute(trainingTimes: List<Long>, today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): StreakState {
        val weeks = trainingTimes.map { weekStart(Instant.ofEpochMilli(it).atZone(zone).toLocalDate()) }.toSet()
        val thisWeek = weekStart(today)
        val currentDone = thisWeek in weeks
        var cursor = if (currentDone) thisWeek else thisWeek.minusWeeks(1)
        var count = 0
        while (cursor in weeks) {
            count++
            cursor = cursor.minusWeeks(1)
        }
        return StreakState(count, currentDone)
    }

    fun weekStart(d: LocalDate): LocalDate = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
}
