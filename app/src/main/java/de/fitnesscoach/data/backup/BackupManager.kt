package de.fitnesscoach.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import de.fitnesscoach.BuildConfig
import de.fitnesscoach.core.util.now
import de.fitnesscoach.data.db.AppDatabase
import de.fitnesscoach.data.db.BodyweightEntity
import de.fitnesscoach.data.db.CustomExerciseEntity
import de.fitnesscoach.data.db.CycleEntity
import de.fitnesscoach.data.db.DeviceScaleEntity
import de.fitnesscoach.data.db.ExerciseNoteEntity
import de.fitnesscoach.data.db.FavoriteEntity
import de.fitnesscoach.data.db.GoalEntity
import de.fitnesscoach.data.db.MeasurementEntity
import de.fitnesscoach.data.db.PlanEntity
import de.fitnesscoach.data.db.PlanExerciseEntity
import de.fitnesscoach.data.db.SessionEntity
import de.fitnesscoach.data.db.SessionExerciseEntity
import de.fitnesscoach.data.db.SetEntity
import de.fitnesscoach.data.db.StudioEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Vollständiger Datenstand (ohne Übungsbilder). */
@Serializable
data class DataBundle(
    val schema: Int = 2,
    val exportedAt: Long = 0,
    val appVersion: String = "",
    val studios: List<StudioEntity> = emptyList(),
    val plans: List<PlanEntity> = emptyList(),
    val planExercises: List<PlanExerciseEntity> = emptyList(),
    val cycles: List<CycleEntity> = emptyList(),
    val sessions: List<SessionEntity> = emptyList(),
    val sessionExercises: List<SessionExerciseEntity> = emptyList(),
    val sets: List<SetEntity> = emptyList(),
    val customExercises: List<CustomExerciseEntity> = emptyList(),
    val notes: List<ExerciseNoteEntity> = emptyList(),
    val bodyweight: List<BodyweightEntity> = emptyList(),
    val deviceScales: List<DeviceScaleEntity> = emptyList(),
    val favorites: List<FavoriteEntity> = emptyList(),
    val goals: List<GoalEntity> = emptyList(),
    val measurements: List<MeasurementEntity> = emptyList(),
)

data class BackupInfo(val file: File, val time: Long, val sizeKb: Long)

/** Lokale Sicherungen: max. 5, rotierend (SPEC 13.2). */
class BackupManager(private val context: Context, private val db: AppDatabase) {
    private val dao = db.dao()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val dir get() = File(context.filesDir, "backups").apply { mkdirs() }

    suspend fun export(): DataBundle = DataBundle(
        exportedAt = now(), appVersion = BuildConfig.VERSION_NAME,
        studios = dao.allStudios(), plans = dao.allPlans(), planExercises = dao.allPlanExercises(), cycles = dao.allCycles(),
        sessions = dao.allSessions(), sessionExercises = dao.allSessionExercises(), sets = dao.allSets(),
        customExercises = dao.allCustom(), notes = dao.allNotes(), bodyweight = dao.allBodyweight(),
        deviceScales = dao.allDeviceScales(), favorites = dao.allFavorites(),
        goals = dao.allGoals(), measurements = dao.allMeasurements(),
    )

    fun list(): List<BackupInfo> = (dir.listFiles { f -> f.name.endsWith(".json") }?.toList() ?: emptyList())
        .map { BackupInfo(it, it.lastModified(), (it.length() + 1023) / 1024) }
        .sortedByDescending { it.time }

    suspend fun create(): File = withContext(Dispatchers.IO) {
        val name = "backup_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".json"
        val f = File(dir, name)
        f.writeText(json.encodeToString(DataBundle.serializer(), export()))
        list().drop(MAX).forEach { it.file.delete() }
        f
    }

    /** Einmal pro Tag automatisch. */
    suspend fun autoDaily() {
        val today = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        if (list().none { it.file.name.startsWith("backup_$today") } && dao.allStudios().isNotEmpty()) create()
    }

    /** Wiederherstellen: vorher wird der aktuelle Stand gesichert. */
    suspend fun restore(file: File) {
        val bundle = withContext(Dispatchers.IO) { json.decodeFromString(DataBundle.serializer(), file.readText()) }
        create()
        replaceAll(bundle)
    }

    suspend fun exportTo(uri: Uri) = withContext(Dispatchers.IO) {
        context.contentResolver.openOutputStream(uri)?.use { it.write(json.encodeToString(DataBundle.serializer(), export()).toByteArray()) }
    }

    suspend fun importFrom(uri: Uri) {
        val text = withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } } ?: return
        val bundle = json.decodeFromString(DataBundle.serializer(), text)
        create()
        replaceAll(bundle)
    }

    suspend fun replaceAll(b: DataBundle) = db.withTransaction {
        dao.clearSets(); dao.clearSessionExercises(); dao.clearSessions(); dao.clearCycles()
        dao.clearPlanExercises(); dao.clearPlans(); dao.clearStudios(); dao.clearCustom(); dao.clearNotes()
        dao.clearBodyweight(); dao.clearDeviceScales(); dao.clearFavorites(); dao.clearGoals(); dao.clearMeasurements()
        dao.upsertStudios(b.studios); dao.upsertPlans(b.plans); dao.upsertPlanExercises(b.planExercises)
        dao.upsertCycles(b.cycles); dao.upsertSessions(b.sessions); dao.upsertSessionExercises(b.sessionExercises)
        dao.upsertSets(b.sets); dao.upsertCustoms(b.customExercises); dao.upsertNotes(b.notes)
        dao.upsertBodyweights(b.bodyweight); dao.upsertDeviceScales(b.deviceScales); dao.upsertFavorites(b.favorites)
        dao.upsertGoals(b.goals); dao.upsertMeasurements(b.measurements)
    }

    companion object { const val MAX = 5 }
}
