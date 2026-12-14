package de.fitnesscoach

import android.content.Context
import androidx.room.InvalidationTracker
import de.fitnesscoach.core.settings.SettingsRepository
import de.fitnesscoach.data.TrainingRepository
import de.fitnesscoach.data.backup.BackupManager
import de.fitnesscoach.data.db.AppDatabase
import de.fitnesscoach.data.exercisedb.ExerciseCatalog
import de.fitnesscoach.data.github.GitHubClient
import de.fitnesscoach.data.github.TokenStore
import de.fitnesscoach.data.health.HealthConnectManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import de.fitnesscoach.data.sync.SyncManager
import de.fitnesscoach.feature.update.UpdateManager
import de.fitnesscoach.feature.workout.RestTimer
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** Manuelle Abhängigkeiten (AI_RULES §2). */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
    val settings = SettingsRepository(context)
    val db = AppDatabase.create(context)
    val catalog = ExerciseCatalog(context, db.dao().customExercises())
    val repo = TrainingRepository(db, catalog, settings)
    val restTimer = RestTimer()
    val tokens = TokenStore(context)
    val github = GitHubClient(http)
    val updates = UpdateManager(context, http)
    val backups = BackupManager(context, db)
    val sync = SyncManager(context, db, settings, tokens, github)
    val health = HealthConnectManager(context, db, settings)
    val share = de.fitnesscoach.data.share.PlanShare(context, db, catalog)
    val sessionExport = de.fitnesscoach.data.share.SessionExport(context, db)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    init {
        // jede Datenänderung → Sync vormerken (sobald Internet da ist)
        db.invalidationTracker.addObserver(object : InvalidationTracker.Observer(AppDatabase.TABLES) {
            override fun onInvalidated(tables: Set<String>) { sync.onLocalChange() }
        })
        // Trainings/Körpergewicht geändert → Health-Connect-Abgleich vormerken (nur wenn eingeschaltet)
        db.invalidationTracker.addObserver(object : InvalidationTracker.Observer("session", "bodyweight") {
            override fun onInvalidated(tables: Set<String>) { scope.launch { runCatching { health.onLocalChange() } } }
        })
    }
}
