package de.fitnesscoach.domain

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Reine Trainings-Algorithmen (AI_RULES §2: ohne Android-Abhängigkeit, unit-getestet).
 * Alle Konstanten zentral hier.
 */
object TrainingConfig {
    const val DEFAULT_SETS = 3
    const val DEFAULT_REP_MIN = 8
    const val DEFAULT_REP_MAX = 12
    const val TARGET_RIR = 2
    const val ASSUMED_RIR = 2
    const val MAX_EPLEY_REPS = 30
    const val SET_WORK_SEC = 40
    const val CHANGE_SEC = 90
}

enum class Goal { STRENGTH, HYPERTROPHY, ENDURANCE }

data class SetPerf(val reps: Int, val kg: Double, val rir: Int?)

data class Target(val reps: Int, val kg: Double)

object TrainingMath {

    /** Geschätztes Maximalgewicht (Epley, Reserve eingerechnet). null bei unbrauchbaren Daten. */
    fun e1rm(kg: Double, reps: Int, rir: Int?): Double? {
        if (kg <= 0.0 || reps <= 0) return null
        val r = reps + (rir ?: TrainingConfig.ASSUMED_RIR)
        if (r > TrainingConfig.MAX_EPLEY_REPS) return null
        return kg * (1.0 + r / 30.0)
    }

    /** Gewicht für Ziel-Wdh. mit Ziel-Reserve. */
    fun weightFor(e1rm: Double, reps: Int, rir: Int): Double = e1rm / (1.0 + (reps + rir) / 30.0)

    fun roundTo(kg: Double, step: Double): Double =
        if (step <= 0) kg else max(0.0, (kg / step).roundToInt() * step)

    /** Gewichtsschritt je Ausrüstung (SPEC 9.4). */
    fun stepFor(equipment: String?): Double = when (equipment) {
        "dumbbell" -> 2.0
        "machine" -> 5.0
        "kettlebells" -> 4.0
        else -> 2.5
    }

    /** Standard-Pausenzeit in Sekunden (SPEC 9.1). */
    fun defaultRest(goal: Goal, mechanic: String?, equipment: String?, category: String?, primary: List<String>): Int {
        val core = equipment == "body only" && (primary.contains("abdominals") || mechanic == null)
        val stretch = category == "stretching"
        val heavy = mechanic == "compound" && (equipment == "barbell" || equipment == "e-z curl bar")
        val compound = mechanic == "compound"
        return when (goal) {
            Goal.STRENGTH -> when { stretch -> 30; core -> 60; heavy -> 180; compound -> 150; else -> 90 }
            Goal.HYPERTROPHY -> when { stretch -> 30; core -> 60; heavy -> 120; compound -> 90; else -> 75 }
            Goal.ENDURANCE -> when { stretch -> 30; core -> 30; heavy -> 60; compound -> 60; else -> 45 }
        }
    }

    fun repRange(goal: Goal): Pair<Int, Int> = when (goal) {
        Goal.STRENGTH -> 3 to 6
        Goal.HYPERTROPHY -> 8 to 12
        Goal.ENDURANCE -> 15 to 20
    }

    /**
     * Vorschlag für den nächsten Satz im selben Training (SPEC 9.3).
     */
    fun suggestNextSet(done: SetPerf, repMin: Int, repMax: Int, step: Double): Target {
        val rir = done.rir ?: TrainingConfig.ASSUMED_RIR
        val reps = done.reps.coerceIn(repMin, repMax)
        val farAbove = rir >= TrainingConfig.TARGET_RIR + 4 || done.reps > repMax + 3
        val above = rir >= TrainingConfig.TARGET_RIR + 2 || done.reps > repMax
        val kg = when {
            done.kg <= 0.0 -> done.kg
            farAbove -> {
                val est = e1rm(done.kg, done.reps, done.rir) ?: (done.kg * 2)
                val mid = (repMin + repMax) / 2
                roundTo(weightFor(est, mid, TrainingConfig.TARGET_RIR), step).coerceAtLeast(done.kg + step)
            }
            above -> done.kg + step
            rir == 0 && done.reps < repMin -> max(0.0, done.kg - step)
            else -> done.kg
        }
        val outReps = if (farAbove && done.kg > 0) (repMin + repMax) / 2 else reps
        return Target(outReps, kg)
    }

    /**
     * Vorbelegung für das nächste Training (Doppel-Progression, SPEC 9.3).
     * @param last Arbeitssätze des letzten Trainings (abgeschlossen, ohne Aufwärmen)
     */
    fun nextSession(last: List<SetPerf>, sets: Int, repMin: Int, repMax: Int, step: Double, progression: Boolean): List<Target> {
        if (last.isEmpty()) return List(sets) { Target((repMin + repMax) / 2, 0.0) }
        val allTop = last.all { it.reps >= repMax && (it.rir ?: TrainingConfig.ASSUMED_RIR) >= 1 }
        return List(sets) { i ->
            val ref = last.getOrElse(i) { last.last() }
            if (!progression) Target(ref.reps, ref.kg)
            else if (allTop && ref.kg > 0) Target(repMin, ref.kg + step)
            else Target((ref.reps + 1).coerceIn(repMin, repMax), ref.kg)
        }
    }

    fun volume(sets: List<SetPerf>): Double = sets.sumOf { it.reps * it.kg }

    fun estimateMinutes(exercises: List<Pair<Int, Int>>): Int {
        // Paare (Sätze, Pause)
        val sec = exercises.sumOf { (sets, rest) -> sets * (TrainingConfig.SET_WORK_SEC + rest) + TrainingConfig.CHANGE_SEC }
        return floor(sec / 60.0).toInt().coerceAtLeast(if (exercises.isEmpty()) 0 else 1)
    }
}
