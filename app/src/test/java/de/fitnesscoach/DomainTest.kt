package de.fitnesscoach

import de.fitnesscoach.core.util.NumberParser
import de.fitnesscoach.domain.SetPerf
import de.fitnesscoach.domain.Streak
import de.fitnesscoach.domain.TrainingMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class DomainTest {
    @Test fun parserAcceptsCommaAndDot() {
        assertEquals(12.5, NumberParser.parseDouble("12,5")!!, 1e-9)
        assertEquals(12.5, NumberParser.parseDouble("12.5")!!, 1e-9)
        assertEquals(12.0, NumberParser.parseDouble("12,")!!, 1e-9)
        assertNull(NumberParser.parseDouble(""))
    }

    @Test fun e1rmExample() {
        // 20 × 40 kg, RIR 0 → ≈ 66,7 kg
        assertEquals(66.67, TrainingMath.e1rm(40.0, 20, 0)!!, 0.01)
        // 10 Wdh. mit RIR 2 → ≈ 47,6 kg
        assertEquals(47.6, TrainingMath.weightFor(66.67, 10, 2), 0.1)
    }

    @Test fun suggestionFarAboveRangeJumps() {
        val t = TrainingMath.suggestNextSet(SetPerf(20, 40.0, 0), 8, 12, 2.5)
        assertEquals(10, t.reps)
        assertEquals(47.5, t.kg, 1e-9)
    }

    @Test fun suggestionInRangeKeeps() {
        val t = TrainingMath.suggestNextSet(SetPerf(10, 50.0, 2), 8, 12, 2.5)
        assertEquals(50.0, t.kg, 1e-9)
    }

    @Test fun doubleProgression() {
        val last = listOf(SetPerf(12, 50.0, 2), SetPerf(12, 50.0, 1), SetPerf(12, 50.0, 1))
        val next = TrainingMath.nextSession(last, 3, 8, 12, 2.5, true)
        assertTrue(next.all { it.kg == 52.5 && it.reps == 8 })
    }

    @Test fun streakCountsWeeks() {
        val zone = ZoneId.of("Europe/Berlin")
        val today = LocalDate.of(2026, 12, 2) // Mittwoch
        fun t(d: LocalDate) = d.atStartOfDay(zone).toInstant().toEpochMilli() + 3_600_000
        val times = listOf(t(today.minusWeeks(1)), t(today.minusWeeks(2)))
        val s = Streak.compute(times, today, zone)
        assertEquals(2, s.weeks)
        assertEquals(false, s.currentWeekDone)
    }
}
