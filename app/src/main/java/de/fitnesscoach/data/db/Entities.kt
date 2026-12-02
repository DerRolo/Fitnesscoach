package de.fitnesscoach.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Alle Zeiten: epoch millis (UTC). Gewichte: kg. IDs: UUID. */

@Entity(tableName = "studio")
data class StudioEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorIndex: Int = 0,
    val sortOrder: Int = 0,
    /** Trainings pro Trainingswoche; 0 = Anzahl der Pläne. */
    val trainingsPerWeek: Int = 0,
    val archived: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(tableName = "plan", indices = [Index("studioId")])
data class PlanEntity(
    @PrimaryKey val id: String,
    val studioId: String,
    val name: String,
    val sortOrder: Int,
    val goal: String = "HYPERTROPHY",
    val archived: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(tableName = "plan_exercise", indices = [Index("planId")])
data class PlanExerciseEntity(
    @PrimaryKey val id: String,
    val planId: String,
    val exerciseId: String,
    val sortOrder: Int,
    val sets: Int = 3,
    val repMin: Int = 8,
    val repMax: Int = 12,
    val restSec: Int = 90,
    /** KG oder LBS */
    val inputUnit: String = "KG",
    val warmupSets: Int = 0,
    val note: String = "",
    val updatedAt: Long,
)

/** Trainingswoche (Zyklus) – unabhängig vom Kalender, endet mit „Trainingswoche beenden“. */
@Entity(tableName = "cycle", indices = [Index("studioId")])
data class CycleEntity(
    @PrimaryKey val id: String,
    val studioId: String,
    val number: Int,
    val startedAt: Long,
    val endedAt: Long? = null,
)

object SessionStatus {
    const val RUNNING = "RUNNING"
    const val PAUSED = "PAUSED"
    const val FINISHED = "FINISHED"
}

@Entity(tableName = "session", indices = [Index("planId"), Index("cycleId"), Index("status")])
data class SessionEntity(
    @PrimaryKey val id: String,
    val studioId: String,
    val planId: String,
    val planName: String,
    val cycleId: String,
    val status: String,
    val startedAt: Long,
    val endedAt: Long? = null,
    /** Aufsummierte aktive Trainingszeit (ohne Pausen-Unterbrechungen). */
    val activeMillis: Long = 0,
    /** Zeitpunkt des letzten Starts/Fortsetzens; null wenn pausiert/beendet. */
    val resumedAt: Long? = null,
    val note: String = "",
    val updatedAt: Long,
) {
    fun elapsed(nowMs: Long): Long = activeMillis + (resumedAt?.let { nowMs - it } ?: 0L)
}

@Entity(tableName = "session_exercise", indices = [Index("sessionId"), Index("exerciseId")])
data class SessionExerciseEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val exerciseId: String,
    val planExerciseId: String?,
    val sortOrder: Int,
    val restSec: Int,
    val repMin: Int,
    val repMax: Int,
    val inputUnit: String,
    /** Testsätze: Übung hat noch keine Historie → keine Vorschläge. */
    val isTest: Boolean,
)

@Entity(tableName = "set_entry", indices = [Index("sessionExerciseId")])
data class SetEntity(
    @PrimaryKey val id: String,
    val sessionExerciseId: String,
    val idx: Int,
    val isWarmup: Boolean = false,
    val reps: Int,
    val weightKg: Double,
    /** eingegebener Wert in rawUnit (kg oder lbs) */
    val rawValue: Double,
    val rawUnit: String,
    val rir: Int? = null,
    val done: Boolean = false,
    val doneAt: Long? = null,
    /** Vom Nutzer geändert → Vorschläge überschreiben diesen Satz nie. */
    val userEdited: Boolean = false,
)

@Entity(tableName = "custom_exercise")
data class CustomExerciseEntity(
    @PrimaryKey val id: String,
    val nameDe: String,
    val nameEn: String,
    val equipment: String?,
    /** Komma-getrennt, Schlüssel wie in der Übungsdatenbank (z. B. "chest") */
    val primaryMuscles: String,
    val secondaryMuscles: String,
    val mechanic: String?,
    val category: String = "strength",
    val instructions: String = "",
    val updatedAt: Long,
)

@Entity(tableName = "exercise_note", primaryKeys = ["studioId", "exerciseId"])
data class ExerciseNoteEntity(
    val studioId: String,
    val exerciseId: String,
    val note: String,
    val updatedAt: Long,
)

/** Hilfsklassen für Abfragen */
data class ExerciseCount(val exerciseId: String, val cnt: Int)

data class HistorySet(
    val sessionId: String,
    val startedAt: Long,
    val reps: Int,
    val weightKg: Double,
    val rir: Int?,
)
