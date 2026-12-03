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

class Domain2Test {
    @Test fun deviceScaleTableAndLinear() {
        val t = de.fitnesscoach.domain.DeviceScale.parse("1:10;5:30")
        assertEquals(10.0, de.fitnesscoach.domain.DeviceScale.kgFor(1.0, 0.0, 5.0, t), 1e-9)
        assertEquals(20.0, de.fitnesscoach.domain.DeviceScale.kgFor(3.0, 0.0, 5.0, t), 1e-9)
        assertEquals(35.0, de.fitnesscoach.domain.DeviceScale.kgFor(7.0, 0.0, 5.0, emptyMap()), 1e-9)
    }

    @Test fun comebackFactors() {
        assertEquals(listOf(0.8, 0.9), TrainingMath.comebackFactors(14))
        assertEquals(3, TrainingMath.comebackFactors(60).size)
        assertTrue(TrainingMath.comebackFactors(10).isEmpty())
    }

    @Test fun stepsParse() {
        assertEquals(1.25, TrainingMath.stepFor("barbell", "barbell=1.25;dumbbell=2"), 1e-9)
        assertEquals(5.0, TrainingMath.stepFor("machine", "barbell=1.25"), 1e-9)
    }

    @Test fun generatorFillsTime() {
        val facts = (1..30).map { i ->
            de.fitnesscoach.domain.ExerciseFacts("e$i", "E$i", if (i % 2 == 0) "compound" else "isolation", "machine",
                listOf(listOf("chest", "shoulders", "triceps")[i % 3]), "strength", "beginner", true)
        }
        val r = de.fitnesscoach.domain.Generator.generate(
            de.fitnesscoach.domain.GenInput(de.fitnesscoach.domain.PlanType.PUSH, 45, de.fitnesscoach.domain.Goal.HYPERTROPHY, emptySet(), emptyMap(), emptyMap()), facts,
        )
        assertTrue(r.size >= 3)
        assertEquals(r.size, r.map { it.exerciseId }.toSet().size)
    }

    @Test fun weightGridSnapsToDevice() {
        val g = de.fitnesscoach.domain.WeightGrid(5.0, min = 5.0, max = 100.0)
        assertEquals(25.0, g.snap(23.0), 1e-9)   // 2,5 kg mehr gibt das Gerät nicht her
        assertEquals(5.0, g.snap(2.0), 1e-9)
        assertEquals(100.0, g.snap(130.0), 1e-9)
        val odd = de.fitnesscoach.domain.WeightGrid(5.0, min = 2.5)
        assertEquals(22.5, odd.snap(21.0), 1e-9)
        val levels = de.fitnesscoach.domain.WeightGrid(5.0, levelKgs = listOf(10.0, 17.0, 24.0))
        assertEquals(17.0, levels.snap(19.0), 1e-9)
    }

    @Test fun generatorFocusAndOrder() {
        fun f(id: String, mech: String, eq: String, p: String, sec: List<String> = emptyList()) =
            de.fitnesscoach.domain.ExerciseFacts(id, id, mech, eq, listOf(p), "strength", "beginner", true, sec)
        val facts = listOf(
            f("bench", "compound", "barbell", "chest", listOf("triceps")),
            f("fly", "isolation", "cable", "chest"),
            f("push", "isolation", "cable", "triceps"),
            f("curl", "isolation", "cable", "biceps"),
            f("dip", "compound", "body only", "triceps", listOf("chest")),
            f("squat", "compound", "barbell", "quadriceps"),
        )
        val r = de.fitnesscoach.domain.Generator.generate(
            de.fitnesscoach.domain.GenInput(
                de.fitnesscoach.domain.PlanType.LEGS, 30, de.fitnesscoach.domain.Goal.HYPERTROPHY, emptySet(), emptyMap(), emptyMap(),
                focus = mapOf("chest" to 3, "triceps" to 1),
            ), facts,
        ).map { it.exerciseId }
        assertTrue("squat" !in r && "curl" !in r)
        // Grundübungen zuerst, Kabelzug-Übungen hintereinander
        val firstIso = r.indexOfFirst { it == "fly" || it == "push" }
        assertTrue(r.take(maxOf(firstIso, 0)).all { it == "bench" || it == "dip" })
        if ("fly" in r && "push" in r) assertEquals(1, kotlin.math.abs(r.indexOf("fly") - r.indexOf("push")))
    }
}
