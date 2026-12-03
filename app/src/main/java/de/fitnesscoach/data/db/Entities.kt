package de.fitnesscoach.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/** Alle Zeiten: epoch millis (UTC). Gewichte: kg. IDs: UUID. */

@Entity(tableName = "studio")
@Serializable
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
    /** verfügbare Ausrüstung (Komma-getrennt), leer = alles */
    val equipment: String = "",
    /** Gewichtsschritte je Ausrüstung: "barbell=2.5;dumbbell=2" (leer = Standard) */
    val steps: String = "",
)

@Entity(tableName = "plan", indices = [Index("studioId")])
@Serializable
data class PlanEntity(
    @PrimaryKey val id: String,
    val studioId: String,
    val name: String,
    val sortOrder: Int,
    val goal: String = "HYPERTROPHY",
    val archived: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    /** eigene Ausrüstung des Plans (Komma-getrennt); leer = wie Studio */
    @ColumnInfo(defaultValue = "") val equipment: String = "",
    /** endgültig gelöscht (bleibt als Markierung, damit der Sync ihn nicht zurückholt) */
    @ColumnInfo(defaultValue = "0") val deleted: Boolean = false,
)

@Entity(tableName = "plan_exercise", indices = [Index("planId")])
@Serializable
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
    /** Info-Hinweis zum Gewicht, z. B. "inkl. Stange" – geht nie in Berechnungen ein */
    val weightHint: String = "",
)

/** Trainingswoche (Zyklus) – unabhängig vom Kalender, endet mit „Trainingswoche beenden“. */
@Entity(tableName = "cycle", indices = [Index("studioId")])
@Serializable
data class CycleEntity(
    @PrimaryKey val id: String,
    val studioId: String,
    val number: Int,
    val startedAt: Long,
    val endedAt: Long? = null,
)

/** Leichte Woche (Deload, SPEC 12.4) nutzt das Wiedereinstiegs-Feld mit eigener Stufe. */
const val DELOAD_STAGE = 9

object SessionStatus {
    const val RUNNING = "RUNNING"
    const val PAUSED = "PAUSED"
    const val FINISHED = "FINISHED"
}

@Entity(tableName = "session", indices = [Index("planId"), Index("cycleId"), Index("status")])
@Serializable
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
    /** Wiedereinstieg: 0 = normal, sonst Stufe 1..3 */
    val comeback: Int = 0,
    val comebackFactor: Double = 1.0,
    /** Herzfrequenz während des Trainings aus Health Connect (SPEC 13.3), null = keine Daten */
    val avgHr: Int? = null,
    val maxHr: Int? = null,
) {
    val isDeload: Boolean get() = comeback == DELOAD_STAGE
    fun elapsed(nowMs: Long): Long = activeMillis + (resumedAt?.let { nowMs - it } ?: 0L)
}

@Entity(tableName = "session_exercise", indices = [Index("sessionId"), Index("exerciseId")])
@Serializable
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
    val weightHint: String = "",
)

@Entity(tableName = "set_entry", indices = [Index("sessionExerciseId")])
@Serializable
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
@Serializable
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
    /** eigenes Foto (Pfad im App-Speicher) */
    val imagePath: String? = null,
    /** Vergleichsübung: Bild/Ähnlichkeit */
    val compareId: String? = null,
    val showImage: Boolean = true,
)

@Entity(tableName = "exercise_note", primaryKeys = ["studioId", "exerciseId"])
@Serializable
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
    val comeback: Int = 0,
)

@Serializable
@Entity(tableName = "bodyweight")
data class BodyweightEntity(
    @PrimaryKey val id: String,
    val dateMs: Long,
    val kg: Double,
    val updatedAt: Long,
)

/**
 * Gerät je Studio + Übung (SPEC 9.5):
 * - Gewichtsbereich [minKg … maxKg] und Schrittweite [weightStepKg] – Vorschläge halten sich daran.
 * - Optional Stufen ([usesLevels]): Tabelle "stufe:kg;…" oder lineare Regel kg = startKg + stufe × stepKg.
 */
@Serializable
@Entity(tableName = "device_scale", primaryKeys = ["studioId", "exerciseId"])
data class DeviceScaleEntity(
    val studioId: String,
    val exerciseId: String,
    val startKg: Double,
    val stepKg: Double,
    val levels: String,
    val updatedAt: Long,
    val minKg: Double? = null,
    val maxKg: Double? = null,
    val weightStepKg: Double? = null,
    @ColumnInfo(defaultValue = "0") val usesLevels: Boolean = false,
)

@Serializable
@Entity(tableName = "favorite")
data class FavoriteEntity(
    @PrimaryKey val exerciseId: String,
    val updatedAt: Long,
)

data class DoneSetTime(val exerciseId: String, val sessionId: String, val doneAt: Long)

/** Übungsziel (SPEC 7.4): Zielgewicht oder Ziel-e1RM, mit Fortschritt und Prognose. */
@Serializable
@Entity(tableName = "goal", indices = [Index("exerciseId")])
data class GoalEntity(
    @PrimaryKey val id: String,
    val exerciseId: String,
    /** "WEIGHT" = schwerster Arbeitssatz, "E1RM" = geschätztes 1RM */
    val metric: String,
    val targetKg: Double,
    /** Ausgangswert beim Anlegen (für den Fortschrittsbalken) */
    val startKg: Double,
    val createdAt: Long,
    val achievedAt: Long? = null,
    /** weich gelöscht, damit der Sync es nicht zurückholt */
    val deleted: Boolean = false,
    val updatedAt: Long,
)

/** Körpermaß (SPEC 7.5): Umfang in cm oder Körperfett in %. */
@Serializable
@Entity(tableName = "measurement", indices = [Index("kind")])
data class MeasurementEntity(
    @PrimaryKey val id: String,
    val dateMs: Long,
    val kind: String,
    val value: Double,
    val deleted: Boolean = false,
    val updatedAt: Long,
)
