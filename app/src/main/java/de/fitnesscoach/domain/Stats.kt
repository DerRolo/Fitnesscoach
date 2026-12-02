package de.fitnesscoach.domain

data class ExerciseResult(
    val exerciseId: String,
    val isTest: Boolean,
    val doneSets: List<SetPerf>,
    val plannedSets: Int,
)

enum class RecordType { WEIGHT, E1RM, REPS, VOLUME }

data class RecordHit(val exerciseId: String, val type: RecordType, val value: Double)

data class SessionStats(
    val setsDone: Int,
    val setsPlanned: Int,
    val volumeKg: Double,
    val durationMs: Long,
    val records: List<RecordHit>,
)

object Stats {
    /**
     * @param history je Übung die bisherigen Arbeitssätze (ohne dieses Training), gruppiert nach Training.
     */
    fun session(results: List<ExerciseResult>, durationMs: Long, history: Map<String, List<List<SetPerf>>>): SessionStats {
        val records = mutableListOf<RecordHit>()
        for (r in results) {
            if (r.isTest || r.doneSets.isEmpty()) continue
            val past = history[r.exerciseId].orEmpty()
            if (past.isEmpty()) continue
            val pastFlat = past.flatten()
            val maxW = r.doneSets.maxOf { it.kg }
            if (maxW > 0 && maxW > (pastFlat.maxOfOrNull { it.kg } ?: 0.0)) records += RecordHit(r.exerciseId, RecordType.WEIGHT, maxW)
            // meiste Wdh. bei gleichem oder höherem Gewicht als bisher
            val bestRepSet = r.doneSets.maxByOrNull { it.reps }
            if (bestRepSet != null && records.none { it.exerciseId == r.exerciseId }) {
                val pastBestReps = pastFlat.filter { it.kg >= bestRepSet.kg - 0.01 }.maxOfOrNull { it.reps } ?: 0
                if (pastFlat.any { it.kg >= bestRepSet.kg - 0.01 } && bestRepSet.reps > pastBestReps) {
                    records += RecordHit(r.exerciseId, RecordType.REPS, bestRepSet.reps.toDouble())
                }
            }
            val e1 = r.doneSets.mapNotNull { TrainingMath.e1rm(it.kg, it.reps, it.rir) }.maxOrNull()
            val pastE1 = pastFlat.mapNotNull { TrainingMath.e1rm(it.kg, it.reps, it.rir) }.maxOrNull() ?: 0.0
            if (e1 != null && e1 > pastE1 + 0.01 && records.none { it.exerciseId == r.exerciseId }) records += RecordHit(r.exerciseId, RecordType.E1RM, e1)
            val vol = TrainingMath.volume(r.doneSets)
            val pastVol = past.maxOfOrNull { TrainingMath.volume(it) } ?: 0.0
            if (vol > 0 && vol > pastVol && records.none { it.exerciseId == r.exerciseId }) records += RecordHit(r.exerciseId, RecordType.VOLUME, vol)
        }
        return SessionStats(
            setsDone = results.sumOf { it.doneSets.size },
            setsPlanned = results.sumOf { it.plannedSets },
            volumeKg = results.sumOf { TrainingMath.volume(it.doneSets) },
            durationMs = durationMs,
            records = records,
        )
    }
}
