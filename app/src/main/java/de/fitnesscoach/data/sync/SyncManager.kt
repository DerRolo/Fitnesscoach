package de.fitnesscoach.data.sync

import android.content.Context
import androidx.room.withTransaction
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import de.fitnesscoach.BuildConfig
import de.fitnesscoach.core.designsystem.SyncState
import de.fitnesscoach.core.settings.Feature
import de.fitnesscoach.core.settings.SettingsRepository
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
import de.fitnesscoach.data.db.SessionStatus
import de.fitnesscoach.data.db.SetEntity
import de.fitnesscoach.data.db.StudioEntity
import de.fitnesscoach.data.github.GitHubClient
import de.fitnesscoach.data.github.TokenStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

@Serializable data class PlanFile(val plan: PlanEntity, val exercises: List<PlanExerciseEntity>)
@Serializable data class SessionFile(val session: SessionEntity, val exercises: List<SessionExerciseEntity>, val sets: List<SetEntity>)

data class SyncUi(val state: SyncState, val message: String = "", val lastOk: Long = 0)

/**
 * Sync mit dem privaten Daten-Repo (AI_RULES §7): eine Datei pro Entität, Commits gebündelt,
 * remote nur löschen, was ausdrücklich gelöscht wurde (Studio löschen); Konflikte: unverändert gewinnt die andere Seite, sonst neueres updatedAt / Vereinigung.
 */
class SyncManager(
    private val context: Context,
    private val db: AppDatabase,
    private val settings: SettingsRepository,
    private val tokens: TokenStore,
    private val github: GitHubClient,
) {
    private val dao = db.dao()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }
    private val mutex = Mutex()
    private val prefs = context.getSharedPreferences("sync", Context.MODE_PRIVATE)
    private val stateFile get() = File(context.filesDir, "sync_state.json")
    private val changeCounter = AtomicLong(0)
    private var importing = false

    private val _ui = MutableStateFlow(SyncUi(SyncState.LOCAL, lastOk = prefs.getLong("last_ok", 0)))
    val ui: StateFlow<SyncUi> = _ui.asStateFlow()

    val dirty: Boolean get() = prefs.getBoolean("dirty", false)

    /** Von der Datenbank-Beobachtung aufgerufen. */
    fun onLocalChange() {
        if (importing) return
        changeCounter.incrementAndGet()
        if (!dirty) prefs.edit().putBoolean("dirty", true).apply()
        refreshIdle()
        schedule(delaySec = 20)
    }

    fun refreshIdle(configured: Boolean = isConfigured()) {
        if (_ui.value.state == SyncState.SYNCING) return
        _ui.value = _ui.value.copy(state = when {
            !configured -> SyncState.LOCAL
            dirty || prefs.getString("last_error", null) != null -> SyncState.PENDING
            else -> SyncState.OK
        })
    }

    private fun isConfigured(): Boolean = prefs.getString("repo", "").orEmpty().isNotBlank() && tokens.token != null

    /** Repo-Name wird zusätzlich hier gespiegelt (synchron lesbar). */
    fun setRepo(repo: String) {
        prefs.edit().putString("repo", repo).remove("last_error").apply()
        stateFile.delete() // neues Repo → kompletter Abgleich
        refreshIdle()
        if (repo.isNotBlank()) schedule(0)
    }

    /** Alle Repo-Dateien eines Studios – vor dem lokalen Löschen aufrufen (Trainingspfade hängen am Datum). */
    suspend fun studioPaths(studioId: String): List<String> = buildList {
        add("studios/$studioId.json")
        add("notes/$studioId.json")
        add("device_levels/$studioId.json")
        dao.allPlansOfStudio(studioId).forEach { add("plans/${it.id}.json") }
        dao.cyclesOfStudio(studioId).forEach { add("cycles/${it.id}.json") }
        dao.sessionsOfStudio(studioId).forEach { add(sessionPath(it)) }
    }

    /** Diese Dateien beim nächsten Sync im Repo löschen (statt sie als „nur remote“ zurückzuholen). */
    fun deleteRemote(paths: Collection<String>) {
        prefs.edit().putStringSet(PENDING_DELETE, pendingDeletes() + paths).putBoolean("dirty", true).apply()
        refreshIdle()
        schedule(0)
    }

    private fun pendingDeletes(): Set<String> = prefs.getStringSet(PENDING_DELETE, emptySet()).orEmpty().toSet()

    // ---------------- Planung (WorkManager) ----------------

    fun schedule(delaySec: Long = 0) {
        if (!isConfigured()) return
        val wifiOnly = prefs.getBoolean("wifi_only", false)
        val req = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED).build())
            .setInitialDelay(delaySec, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK, ExistingWorkPolicy.REPLACE, req)
    }

    fun schedulePeriodic() {
        val req = PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_PERIODIC, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    suspend fun applySettings() {
        val s = settings.current()
        prefs.edit().putBoolean("wifi_only", s.on(Feature.SYNC_WIFI_ONLY)).putString("repo", s.dataRepo).apply()
        refreshIdle()
    }

    // ---------------- Dateien ----------------

    private fun sessionPath(s: SessionEntity): String {
        val f = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getDefault() }
        val d = f.format(Date(s.startedAt))
        return "sessions/${d.take(4)}/${d}_${s.id}.json"
    }

    private suspend fun localFiles(): Map<String, String> {
        val out = linkedMapOf<String, String>()
        dao.allStudios().forEach { out["studios/${it.id}.json"] = json.encodeToString(StudioEntity.serializer(), it) }
        val pes = dao.allPlanExercises().groupBy { it.planId }
        dao.allPlans().forEach { p ->
            out["plans/${p.id}.json"] = json.encodeToString(PlanFile.serializer(), PlanFile(p, pes[p.id].orEmpty().sortedBy { it.sortOrder }))
        }
        dao.allCycles().forEach { out["cycles/${it.id}.json"] = json.encodeToString(CycleEntity.serializer(), it) }
        val ses = dao.allSessionExercises().groupBy { it.sessionId }
        val sets = dao.allSets().groupBy { it.sessionExerciseId }
        dao.allSessions().filter { it.status != SessionStatus.RUNNING }.forEach { s ->
            val ex = ses[s.id].orEmpty().sortedBy { it.sortOrder }
            out[sessionPath(s)] = json.encodeToString(SessionFile.serializer(), SessionFile(s, ex, ex.flatMap { sets[it.id].orEmpty().sortedBy { st -> st.idx } }))
        }
        dao.allCustom().forEach { out["custom_exercises/${it.id}.json"] = json.encodeToString(CustomExerciseEntity.serializer(), it) }
        dao.allNotes().groupBy { it.studioId }.forEach { (sid, l) ->
            out["notes/$sid.json"] = json.encodeToString(ListSerializer(ExerciseNoteEntity.serializer()), l.sortedBy { it.exerciseId })
        }
        dao.allDeviceScales().groupBy { it.studioId }.forEach { (sid, l) ->
            out["device_levels/$sid.json"] = json.encodeToString(ListSerializer(DeviceScaleEntity.serializer()), l.sortedBy { it.exerciseId })
        }
        dao.allBodyweight().forEach { out["bodyweight/${it.id}.json"] = json.encodeToString(BodyweightEntity.serializer(), it) }
        dao.allGoals().forEach { out["goals/${it.id}.json"] = json.encodeToString(GoalEntity.serializer(), it) }
        dao.allMeasurements().forEach { out["measurements/${it.id}.json"] = json.encodeToString(MeasurementEntity.serializer(), it) }
        val fav = dao.allFavorites()
        if (fav.isNotEmpty()) out["favorites.json"] = json.encodeToString(ListSerializer(FavoriteEntity.serializer()), fav.sortedBy { it.exerciseId })
        return out
    }

    /** Remote-Inhalt einspielen. */
    private suspend fun import(path: String, content: String) {
        when {
            path.startsWith("studios/") -> dao.upsertStudio(json.decodeFromString(StudioEntity.serializer(), content))
            path.startsWith("plans/") -> {
                val f = json.decodeFromString(PlanFile.serializer(), content)
                dao.upsertPlan(f.plan)
                dao.deletePlanExercisesOfPlan(f.plan.id)
                dao.upsertPlanExercises(f.exercises)
            }
            path.startsWith("cycles/") -> dao.upsertCycle(json.decodeFromString(CycleEntity.serializer(), content))
            path.startsWith("sessions/") -> {
                val f = json.decodeFromString(SessionFile.serializer(), content)
                val local = dao.sessionOnce(f.session.id)
                if (local?.status == SessionStatus.RUNNING) return
                dao.deleteSetsOfSession(f.session.id)
                dao.deleteSessionExercisesOf(f.session.id)
                dao.upsertSession(f.session)
                dao.upsertSessionExercises(f.exercises)
                dao.upsertSets(f.sets)
            }
            path.startsWith("custom_exercises/") -> dao.upsertCustomExercise(json.decodeFromString(CustomExerciseEntity.serializer(), content))
            path.startsWith("notes/") -> dao.upsertNotes(json.decodeFromString(ListSerializer(ExerciseNoteEntity.serializer()), content))
            path.startsWith("device_levels/") -> dao.upsertDeviceScales(json.decodeFromString(ListSerializer(DeviceScaleEntity.serializer()), content))
            path.startsWith("bodyweight/") -> dao.upsertBodyweight(json.decodeFromString(BodyweightEntity.serializer(), content))
            path.startsWith("goals/") -> dao.upsertGoal(json.decodeFromString(GoalEntity.serializer(), content))
            path.startsWith("measurements/") -> dao.upsertMeasurement(json.decodeFromString(MeasurementEntity.serializer(), content))
            path == "favorites.json" -> dao.upsertFavorites(json.decodeFromString(ListSerializer(FavoriteEntity.serializer()), content))
        }
    }

    /** Beide Seiten geändert: neueres updatedAt gewinnt bzw. Listen werden vereinigt. */
    private fun merge(path: String, local: String, remote: String): String = runCatching {
        fun <T> newer(ser: kotlinx.serialization.KSerializer<T>, upd: (T) -> Long): String {
            val l = json.decodeFromString(ser, local); val r = json.decodeFromString(ser, remote)
            return if (upd(r) > upd(l)) remote else local
        }
        when {
            path.startsWith("studios/") -> newer(StudioEntity.serializer()) { it.updatedAt }
            path.startsWith("plans/") -> newer(PlanFile.serializer()) { f -> maxOf(f.plan.updatedAt, f.exercises.maxOfOrNull { it.updatedAt } ?: 0) }
            path.startsWith("cycles/") -> newer(CycleEntity.serializer()) { it.endedAt ?: it.startedAt }
            path.startsWith("sessions/") -> newer(SessionFile.serializer()) { it.session.updatedAt }
            path.startsWith("custom_exercises/") -> newer(CustomExerciseEntity.serializer()) { it.updatedAt }
            path.startsWith("bodyweight/") -> newer(BodyweightEntity.serializer()) { it.updatedAt }
            path.startsWith("goals/") -> newer(GoalEntity.serializer()) { it.updatedAt }
            path.startsWith("measurements/") -> newer(MeasurementEntity.serializer()) { it.updatedAt }
            path.startsWith("notes/") -> {
                val ser = ListSerializer(ExerciseNoteEntity.serializer())
                val m = (json.decodeFromString(ser, remote) + json.decodeFromString(ser, local)).groupBy { it.exerciseId }.map { (_, v) -> v.maxBy { it.updatedAt } }
                json.encodeToString(ser, m.sortedBy { it.exerciseId })
            }
            path.startsWith("device_levels/") -> {
                val ser = ListSerializer(DeviceScaleEntity.serializer())
                val m = (json.decodeFromString(ser, remote) + json.decodeFromString(ser, local)).groupBy { it.exerciseId }.map { (_, v) -> v.maxBy { it.updatedAt } }
                json.encodeToString(ser, m.sortedBy { it.exerciseId })
            }
            path == "favorites.json" -> {
                val ser = ListSerializer(FavoriteEntity.serializer())
                val m = (json.decodeFromString(ser, remote) + json.decodeFromString(ser, local)).distinctBy { it.exerciseId }
                json.encodeToString(ser, m.sortedBy { it.exerciseId })
            }
            else -> local
        }
    }.getOrDefault(local)

    private fun gitSha(content: String): String {
        val bytes = content.toByteArray(Charsets.UTF_8)
        val md = MessageDigest.getInstance("SHA-1")
        md.update("blob ${bytes.size}\u0000".toByteArray(Charsets.UTF_8))
        md.update(bytes)
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun loadState(): Map<String, String> = runCatching {
        json.decodeFromString(MapSerializer(String.serializer(), String.serializer()), stateFile.readText())
    }.getOrDefault(emptyMap())

    private fun saveState(m: Map<String, String>) {
        stateFile.writeText(json.encodeToString(MapSerializer(String.serializer(), String.serializer()), m))
    }

    // ---------------- Sync ----------------

    sealed interface Result { data object Ok : Result; data object NotConfigured : Result; data class Error(val msg: String, val retry: Boolean) : Result }

    suspend fun sync(): Result = mutex.withLock {
        val repo = settings.current().dataRepo.trim()
        val token = tokens.token
        if (repo.isBlank() || token == null) { refreshIdle(false); return Result.NotConfigured }
        _ui.value = _ui.value.copy(state = SyncState.SYNCING)
        val counterAtStart = changeCounter.get()
        try {
            withContext(Dispatchers.IO) {
                val branch = github.defaultBranch(repo, token)
                var head = github.headSha(repo, token, branch)
                if (head == null) {
                    github.initRepo(repo, token, "meta.json", meta())
                    head = github.headSha(repo, token, branch) ?: throw IllegalStateException("Repo konnte nicht angelegt werden")
                }
                val pending = pendingDeletes()
                val fullRemote = github.tree(repo, token, head).filterKeys { it.endsWith(".json") && it != "meta.json" }
                val deletions = fullRemote.keys.filter { it in pending }
                val remote = fullRemote - pending
                val local = localFiles() - pending
                val state = loadState().toMutableMap()
                val upload = linkedMapOf<String, String>()
                val toImport = linkedMapOf<String, String>()

                for (path in (local.keys + remote.keys)) {
                    val l = local[path]
                    val rSha = remote[path]
                    val sSha = state[path]
                    when {
                        l != null && rSha == null -> upload[path] = l
                        l == null && rSha != null -> toImport[path] = github.blob(repo, token, rSha)
                        l != null && rSha != null -> {
                            val lSha = gitSha(l)
                            when {
                                lSha == rSha -> state[path] = rSha
                                sSha == rSha -> upload[path] = l                             // nur lokal geändert
                                sSha == lSha -> toImport[path] = github.blob(repo, token, rSha) // nur remote geändert
                                else -> {                                                      // beide geändert
                                    val merged = merge(path, l, github.blob(repo, token, rSha))
                                    toImport[path] = merged
                                    if (gitSha(merged) != rSha) upload[path] = merged
                                }
                            }
                        }
                    }
                }

                if (toImport.isNotEmpty()) {
                    importing = true
                    try {
                        db.withTransaction {
                            // Reihenfolge: Stammdaten zuerst
                            toImport.entries.sortedBy { orderOf(it.key) }.forEach { (p, c) -> runCatching { import(p, c) } }
                        }
                    } finally { importing = false }
                    toImport.forEach { (p, c) -> if (p !in upload) state[p] = gitSha(c) }
                }
                if (upload.isNotEmpty() || deletions.isNotEmpty()) {
                    val changed = upload.size
                    upload["meta.json"] = meta()
                    val msg = "Fitnesscoach ${BuildConfig.VERSION_NAME}: $changed Datei(en)" + if (deletions.isNotEmpty()) ", ${deletions.size} gelöscht" else ""
                    github.commitFiles(repo, token, branch, head, upload, msg, deletions)
                    upload.forEach { (p, c) -> state[p] = gitSha(c) }
                }
                pending.forEach { state.remove(it) }
                saveState(state)
                if (pending.isNotEmpty()) prefs.edit().putStringSet(PENDING_DELETE, pendingDeletes() - pending).apply()
            }
            val t = now()
            prefs.edit().putLong("last_ok", t).remove("last_error").apply()
            if (changeCounter.get() == counterAtStart) prefs.edit().putBoolean("dirty", false).apply()
            _ui.value = SyncUi(if (dirty) SyncState.PENDING else SyncState.OK, lastOk = t)
            Result.Ok
        } catch (e: Exception) {
            val msg = e.message ?: e.javaClass.simpleName
            prefs.edit().putString("last_error", msg).apply()
            _ui.value = _ui.value.copy(state = SyncState.PENDING, message = msg)
            val retry = e !is de.fitnesscoach.data.github.GitHubException || e.code >= 500
            Result.Error(msg, retry)
        }
    }

    private fun orderOf(path: String): Int = when {
        path.startsWith("studios/") -> 0
        path.startsWith("plans/") -> 1
        path.startsWith("cycles/") -> 2
        path.startsWith("sessions/") -> 3
        else -> 4
    }

    private fun meta(): String = """{"app":"Fitnesscoach","schema":2,"appVersion":"${BuildConfig.VERSION_NAME}"}"""

    companion object {
        const val WORK = "sync"
        const val WORK_PERIODIC = "sync_periodic"
        private const val PENDING_DELETE = "pending_delete"
    }
}
