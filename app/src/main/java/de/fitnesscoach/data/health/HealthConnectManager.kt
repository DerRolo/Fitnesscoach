package de.fitnesscoach.data.health

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Mass
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import de.fitnesscoach.FitnessApp
import de.fitnesscoach.R
import de.fitnesscoach.core.settings.Feature
import de.fitnesscoach.core.settings.SettingsRepository
import de.fitnesscoach.core.util.now
import de.fitnesscoach.data.db.AppDatabase
import de.fitnesscoach.data.db.BodyweightEntity
import de.fitnesscoach.data.db.SessionStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/** Zustand für den Optionen-Screen „Health Connect“. */
data class HealthUi(
    val status: HealthStatus = HealthStatus.UNKNOWN,
    val granted: Set<String> = emptySet(),
    val lastRun: Long = 0L,
    val message: String = "",
)

enum class HealthStatus { UNKNOWN, AVAILABLE, NEEDS_UPDATE, NOT_INSTALLED }

/**
 * Anbindung an Health Connect (nur mit vorhandenen Daten der App):
 * - Körpergewicht aus Health Connect übernehmen (z. B. von einer Waage-App)
 * - Körpergewicht und abgeschlossene Trainings in Health Connect speichern
 * Ein Abgleich = Export neuer/geänderter Einträge, Löschen entfernter Einträge, Import fremder Gewichte.
 */
class HealthConnectManager(
    private val context: Context,
    private val db: AppDatabase,
    private val settings: SettingsRepository,
) {
    private val dao = db.dao()
    private val prefs = context.getSharedPreferences("health", Context.MODE_PRIVATE)
    private val mutex = Mutex()
    private val _ui = MutableStateFlow(HealthUi(lastRun = prefs.getLong(K_LAST_RUN, 0L)))
    val ui: StateFlow<HealthUi> = _ui.asStateFlow()

    val readWeight = HealthPermission.getReadPermission(WeightRecord::class)
    val writeWeight = HealthPermission.getWritePermission(WeightRecord::class)
    val writeExercise = HealthPermission.getWritePermission(ExerciseSessionRecord::class)
    val readHeartRate = HealthPermission.getReadPermission(HeartRateRecord::class)
    val readSteps = HealthPermission.getReadPermission(StepsRecord::class)
    val allPermissions = setOf(readWeight, writeWeight, writeExercise, readHeartRate, readSteps)

    /** Welche Berechtigungen ein Schalter braucht. */
    fun permissionsFor(f: Feature): Set<String> = when (f) {
        Feature.HC_READ_WEIGHT -> setOf(readWeight)
        Feature.HC_WRITE_WEIGHT -> setOf(writeWeight)
        Feature.HC_WRITE_WORKOUTS -> setOf(writeExercise)
        Feature.HC_READ_HEART_RATE -> setOf(readHeartRate)
        Feature.HC_READ_STEPS -> setOf(readSteps)
        else -> emptySet()
    }

    fun status(): HealthStatus = when (runCatching { HealthConnectClient.getSdkStatus(context) }.getOrDefault(HealthConnectClient.SDK_UNAVAILABLE)) {
        HealthConnectClient.SDK_AVAILABLE -> HealthStatus.AVAILABLE
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthStatus.NEEDS_UPDATE
        else -> HealthStatus.NOT_INSTALLED
    }

    private fun client(): HealthConnectClient? =
        if (status() == HealthStatus.AVAILABLE) runCatching { HealthConnectClient.getOrCreate(context) }.getOrNull() else null

    suspend fun refresh() {
        val st = status()
        val granted = client()?.let { runCatching { it.permissionController.getGrantedPermissions() }.getOrDefault(emptySet()) } ?: emptySet()
        _ui.value = _ui.value.copy(status = st, granted = granted)
    }

    /** Health Connect im Play Store öffnen (Installation/Update). */
    fun storeIntent(): Intent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$PROVIDER&url=healthconnect%3A%2F%2Fonboarding"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Health-Connect-Einstellungen (Zugriff verwalten). */
    fun manageIntent(): Intent = Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private suspend fun anyEnabled(): Boolean {
        val s = settings.current()
        return s.on(Feature.HC_READ_WEIGHT) || s.on(Feature.HC_WRITE_WEIGHT) || s.on(Feature.HC_WRITE_WORKOUTS) ||
            s.on(Feature.HC_READ_HEART_RATE)
    }

    /** Nach lokalen Änderungen (Training beendet, Gewicht eingetragen …) einen Abgleich einplanen. */
    suspend fun onLocalChange() {
        if (!anyEnabled() || status() != HealthStatus.AVAILABLE) return
        schedule(delaySec = 20)
    }

    fun schedule(delaySec: Long = 0) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_ONCE, ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<HealthSyncWorker>().setInitialDelay(delaySec, TimeUnit.SECONDS).build(),
        )
    }

    /** Hintergrund-Abgleich (alle 6 h) ein- oder ausschalten. */
    suspend fun applySettings() {
        val wm = WorkManager.getInstance(context)
        if (settings.current().on(Feature.HC_BACKGROUND) && anyEnabled()) {
            wm.enqueueUniquePeriodicWork(
                WORK_PERIODIC, ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<HealthSyncWorker>(6, TimeUnit.HOURS)
                    .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build()).build(),
            )
        } else wm.cancelUniqueWork(WORK_PERIODIC)
    }

    /** Ein vollständiger Abgleich. Gibt eine kurze Meldung zurück. */
    suspend fun syncNow(): String = mutex.withLock {
        val c = client() ?: return@withLock context.getString(R.string.hc_not_available).also { setMsg(it) }
        val s = settings.current()
        val granted = runCatching { c.permissionController.getGrantedPermissions() }.getOrDefault(emptySet())
        var exported = 0
        var imported = 0
        val result = runCatching {
            if (s.on(Feature.HC_WRITE_WORKOUTS) && writeExercise in granted) exported += exportWorkouts(c)
            if (s.on(Feature.HC_WRITE_WEIGHT) && writeWeight in granted) exported += exportWeights(c)
            if (s.on(Feature.HC_READ_WEIGHT) && readWeight in granted) imported += importWeights(c)
            if (s.on(Feature.HC_READ_HEART_RATE) && readHeartRate in granted) imported += attachRecentHeartRates(c)
        }
        val msg = result.fold(
            onSuccess = { context.getString(R.string.hc_sync_done, exported, imported) },
            onFailure = { context.getString(R.string.hc_sync_failed, it.message ?: it.javaClass.simpleName) },
        )
        prefs.edit().putLong(K_LAST_RUN, now()).apply()
        _ui.value = _ui.value.copy(lastRun = now(), granted = granted, message = msg)
        msg
    }

    private fun setMsg(m: String) { _ui.value = _ui.value.copy(message = m) }

    // ---------------- Trainings → Health Connect ----------------

    /** Abgeschlossene Trainings als „Krafttraining“ speichern (clientRecordId = Trainings-ID, Version = updatedAt). */
    private suspend fun exportWorkouts(c: HealthConnectClient): Int {
        val done = prefs.getStringSet(K_SESSIONS, emptySet()).orEmpty().associate { it.substringBefore('@') to it.substringAfter('@').toLongOrNull() }
        val sessions = dao.allSessions().filter { it.status == SessionStatus.FINISHED && it.endedAt != null }
        val todo = sessions.filter { done[it.id] != it.updatedAt }
        if (todo.isEmpty()) return 0
        val zone = ZoneId.systemDefault()
        val records = todo.map { s ->
            val start = Instant.ofEpochMilli(s.startedAt)
            val end = Instant.ofEpochMilli(maxOf(s.endedAt ?: s.startedAt, s.startedAt + 60_000))
            ExerciseSessionRecord(
                startTime = start, startZoneOffset = zone.rules.getOffset(start),
                endTime = end, endZoneOffset = zone.rules.getOffset(end),
                metadata = Metadata.manualEntry(clientRecordId = "fc_session_${s.id}", clientRecordVersion = s.updatedAt),
                exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
                title = s.planName,
            )
        }
        records.chunked(100).forEach { c.insertRecords(it) }
        val now = done.toMutableMap().apply { todo.forEach { put(it.id, it.updatedAt) } }
        // gelöschte Trainings auch in Health Connect entfernen
        val gone = now.keys - sessions.map { it.id }.toSet()
        if (gone.isNotEmpty()) {
            runCatching { c.deleteRecords(ExerciseSessionRecord::class, emptyList(), gone.map { "fc_session_$it" }) }
            gone.forEach { now.remove(it) }
        }
        prefs.edit().putStringSet(K_SESSIONS, now.map { "${it.key}@${it.value}" }.toSet()).apply()
        return todo.size
    }

    // ---------------- Körpergewicht ----------------

    private suspend fun exportWeights(c: HealthConnectClient): Int {
        val done = prefs.getStringSet(K_WEIGHTS, emptySet()).orEmpty().associate { it.substringBefore('@') to it.substringAfter('@').toLongOrNull() }
        // aus Health Connect übernommene Einträge nicht zurückschreiben
        val all = dao.allBodyweight().filter { !it.id.startsWith(IMPORT_PREFIX) }
        val todo = all.filter { done[it.id] != it.updatedAt }
        val zone = ZoneId.systemDefault()
        if (todo.isNotEmpty()) {
            todo.map { b ->
                val t = Instant.ofEpochMilli(b.dateMs)
                WeightRecord(
                    time = t, zoneOffset = zone.rules.getOffset(t), weight = Mass.kilograms(b.kg),
                    metadata = Metadata.manualEntry(clientRecordId = "fc_weight_${b.id}", clientRecordVersion = b.updatedAt),
                )
            }.chunked(100).forEach { c.insertRecords(it) }
        }
        val now = done.toMutableMap().apply { todo.forEach { put(it.id, it.updatedAt) } }
        val gone = now.keys - all.map { it.id }.toSet()
        if (gone.isNotEmpty()) {
            runCatching { c.deleteRecords(WeightRecord::class, emptyList(), gone.map { "fc_weight_$it" }) }
            gone.forEach { now.remove(it) }
        }
        prefs.edit().putStringSet(K_WEIGHTS, now.map { "${it.key}@${it.value}" }.toSet()).apply()
        return todo.size
    }

    /** Gewichte anderer Apps (z. B. Waage) übernehmen – eigene Einträge werden übersprungen. */
    private suspend fun importWeights(c: HealthConnectClient): Int {
        val since = prefs.getLong(K_IMPORT_SINCE, now() - TimeUnit.DAYS.toMillis(365))
        val existing = dao.allBodyweight().map { it.id }.toSet()
        var added = 0
        var pageToken: String? = null
        do {
            val resp = c.readRecords(
                ReadRecordsRequest(
                    WeightRecord::class, TimeRangeFilter.after(Instant.ofEpochMilli(since)),
                    pageSize = 500, pageToken = pageToken,
                )
            )
            resp.records.forEach { r ->
                if (r.metadata.dataOrigin.packageName == context.packageName) return@forEach
                val id = IMPORT_PREFIX + r.metadata.id
                if (id in existing) return@forEach
                dao.upsertBodyweight(BodyweightEntity(id, r.time.toEpochMilli(), Math.round(r.weight.inKilograms * 10) / 10.0, now()))
                added++
            }
            pageToken = resp.pageToken
        } while (pageToken != null)
        prefs.edit().putLong(K_IMPORT_SINCE, now() - TimeUnit.DAYS.toMillis(2)).apply()
        return added
    }

    // ---------------- Herzfrequenz im Training (lesen) ----------------

    /** Ø- und Maximalpuls während des Trainings aus Health Connect (z. B. von der Uhr) am Training speichern. */
    suspend fun attachHeartRate(sessionId: String): Boolean {
        if (!settings.current().on(Feature.HC_READ_HEART_RATE)) return false
        val c = client() ?: return false
        val s = dao.sessionOnce(sessionId) ?: return false
        if (s.status != SessionStatus.FINISHED || s.avgHr != null) return false
        return runCatching { attach(c, s) }.getOrDefault(false)
    }

    private suspend fun attach(c: HealthConnectClient, s: de.fitnesscoach.data.db.SessionEntity): Boolean {
        val end = s.endedAt ?: return false
        val r = c.aggregate(
            AggregateRequest(
                metrics = setOf(HeartRateRecord.BPM_AVG, HeartRateRecord.BPM_MAX),
                timeRangeFilter = TimeRangeFilter.between(Instant.ofEpochMilli(s.startedAt), Instant.ofEpochMilli(end)),
            )
        )
        val avg = r[HeartRateRecord.BPM_AVG] ?: return false
        val max = r[HeartRateRecord.BPM_MAX] ?: avg
        dao.upsertSession(s.copy(avgHr = avg.toInt(), maxHr = max.toInt(), updatedAt = now()))
        return true
    }

    /** Trainings der letzten 3 Tage ohne Puls nachträglich ergänzen (Uhren synchronisieren oft verzögert). */
    private suspend fun attachRecentHeartRates(c: HealthConnectClient): Int {
        val since = now() - TimeUnit.DAYS.toMillis(3)
        return dao.allSessions()
            .filter { it.status == SessionStatus.FINISHED && it.avgHr == null && (it.endedAt ?: 0) >= since }
            .count { runCatching { attach(c, it) }.getOrDefault(false) }
    }

    // ---------------- Schritte (lesen) ----------------

    /** Schritte je Tag der letzten [days] Tage; null = kein Zugriff / nicht verfügbar. */
    suspend fun stepsPerDay(days: Int): Map<LocalDate, Long>? {
        if (!settings.current().on(Feature.HC_READ_STEPS)) return null
        val c = client() ?: return null
        val granted = runCatching { c.permissionController.getGrantedPermissions() }.getOrDefault(emptySet())
        if (readSteps !in granted) return null
        val today = LocalDate.now()
        val start = today.minusDays((days - 1).toLong()).atStartOfDay()
        val end = today.plusDays(1).atStartOfDay()
        return runCatching {
            c.aggregateGroupByPeriod(
                AggregateGroupByPeriodRequest(
                    metrics = setOf(StepsRecord.COUNT_TOTAL),
                    timeRangeFilter = TimeRangeFilter.between(start, end),
                    timeRangeSlicer = Period.ofDays(1),
                )
            ).associate { it.startTime.toLocalDate() to (it.result[StepsRecord.COUNT_TOTAL] ?: 0L) }
        }.getOrNull()
    }

    companion object {
        const val PROVIDER = "com.google.android.apps.healthdata"
        const val IMPORT_PREFIX = "hc_"
        private const val WORK_ONCE = "health_sync_once"
        private const val WORK_PERIODIC = "health_sync_periodic"
        private const val K_LAST_RUN = "last_run"
        private const val K_SESSIONS = "exported_sessions"
        private const val K_WEIGHTS = "exported_weights"
        private const val K_IMPORT_SINCE = "import_since"
    }
}

/** Führt den Health-Connect-Abgleich aus (einmalig nach Änderungen oder periodisch). */
class HealthSyncWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val health = (applicationContext as FitnessApp).container.health
        return runCatching { health.syncNow(); Result.success() }.getOrElse { Result.retry() }
    }
}
