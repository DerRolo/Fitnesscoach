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

    /** Gewichtsschritt je Ausrüstung (SPEC 9.4); [studioSteps] überschreibt ("barbell=2.5;dumbbell=2"). */
    fun stepFor(equipment: String?, studioSteps: String = ""): Double {
        parseSteps(studioSteps)[equipment ?: "other"]?.let { if (it > 0) return it }
        return defaultStep(equipment)
    }

    fun defaultStep(equipment: String?): Double = when (equipment) {
        "dumbbell" -> 2.0
        "machine" -> 5.0
        "kettlebells" -> 4.0
        else -> 2.5
    }

    fun parseSteps(s: String): Map<String, Double> = s.split(';').mapNotNull { part ->
        val kv = part.split('=')
        if (kv.size == 2) kv[1].replace(',', '.').toDoubleOrNull()?.let { kv[0].trim() to it } else null
    }.toMap()

    fun formatSteps(m: Map<String, Double>): String = m.entries.joinToString(";") { "${it.key}=${it.value}" }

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
    fun nextSession(
        last: List<SetPerf>, sets: Int, repMin: Int, repMax: Int, step: Double, progression: Boolean,
        previous: List<SetPerf> = emptyList(),
    ): List<Target> {
        if (last.isEmpty()) return List(sets) { Target((repMin + repMax) / 2, 0.0) }
        val allTop = last.all { it.reps >= repMax && (it.rir ?: TrainingConfig.ASSUMED_RIR) >= 1 }
        fun missed(l: List<SetPerf>) = l.isNotEmpty() && l.any { it.reps < repMin }
        // zweimal hintereinander Bereich verfehlt (gleiches Gewicht) → −1 Schritt
        val missedTwice = missed(last) && missed(previous) && previous.maxOf { it.kg } <= last.maxOf { it.kg } + 0.01
        return List(sets) { i ->
            val ref = last.getOrElse(i) { last.last() }
            when {
                !progression -> Target(ref.reps, ref.kg)
                missedTwice && ref.kg > 0 -> Target(repMin, max(0.0, ref.kg - step))
                allTop && ref.kg > 0 -> Target(repMin, ref.kg + step)
                else -> Target((ref.reps + 1).coerceIn(repMin, repMax), ref.kg)
            }
        }
    }

    /** Wiedereinstieg (SPEC 9.6): Gewichtsfaktoren je Training, abhängig von der Pausenlänge. */
    fun comebackFactors(daysOff: Int): List<Double> = when {
        daysOff >= 56 -> listOf(0.60, 0.75, 0.90)
        daysOff >= 28 -> listOf(0.70, 0.85)
        daysOff >= 14 -> listOf(0.80, 0.90)
        else -> emptyList()
    }

    /** Erste Wiedereinstiegs-Stufe bei ≥ 4 Wochen: ein Satz weniger. */
    fun comebackSets(sets: Int, daysOff: Int, stage: Int): Int = if (daysOff >= 28 && stage == 1) (sets - 1).coerceAtLeast(2).coerceAtMost(sets) else sets

    /** Leichte Woche (Deload): etwa 60 % der Sätze, mindestens einer. */
    fun deloadSets(sets: Int): Int = kotlin.math.ceil(sets * 0.6).toInt().coerceIn(1, sets.coerceAtLeast(1))

    /** Gewichtsfaktor der leichten Woche. */
    const val DELOAD_FACTOR = 0.9

    /** e1RM-Verlauf stagniert: in den letzten [n] Trainings kein neuer Bestwert. */
    fun stagnates(e1rmPerSession: List<Double>, n: Int = 4): Boolean {
        if (e1rmPerSession.size < n + 1) return false
        val before = e1rmPerSession.dropLast(n).maxOrNull() ?: return false
        return e1rmPerSession.takeLast(n).all { it <= before + 0.01 }
    }

    fun volume(sets: List<SetPerf>): Double = sets.sumOf { it.reps * it.kg }

    fun estimateMinutes(exercises: List<Pair<Int, Int>>): Int {
        // Paare (Sätze, Pause)
        val sec = exercises.sumOf { (sets, rest) -> sets * (TrainingConfig.SET_WORK_SEC + rest) + TrainingConfig.CHANGE_SEC }
        return floor(sec / 60.0).toInt().coerceAtLeast(if (exercises.isEmpty()) 0 else 1)
    }

    /**
     * Geschätzte Minuten mit gelernten Werten (SPEC 9.7):
     * [learnedSecPerSet] je Übung = gemessene Zeit von Haken zu Haken (inkl. Pause).
     */
    fun estimateMinutesLearned(exercises: List<Triple<String, Int, Int>>, learnedSecPerSet: Map<String, Double>): Int {
        if (exercises.isEmpty()) return 0
        val sec = exercises.sumOf { (exId, sets, rest) ->
            val perSet = learnedSecPerSet[exId] ?: (TrainingConfig.SET_WORK_SEC + rest).toDouble()
            sets * perSet + TrainingConfig.CHANGE_SEC
        }
        return (sec / 60.0).roundToInt().coerceAtLeast(1)
    }

    /** Median der Abstände zwischen abgehakten Sätzen je Übung (Ausreißer > 10 min ignoriert). */
    fun learnSecPerSet(times: List<Triple<String, String, Long>>): Map<String, Double> {
        val gaps = mutableMapOf<String, MutableList<Double>>()
        times.groupBy { it.first to it.second }.forEach { (key, list) ->
            list.map { it.third }.sorted().zipWithNext { a, b -> (b - a) / 1000.0 }
                .filter { it in 15.0..600.0 }
                .forEach { gaps.getOrPut(key.first) { mutableListOf() }.add(it) }
        }
        return gaps.filterValues { it.size >= 2 }.mapValues { (_, v) -> v.sorted()[v.size / 2] }
    }
}
