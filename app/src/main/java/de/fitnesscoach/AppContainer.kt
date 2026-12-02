package de.fitnesscoach

import android.content.Context
import de.fitnesscoach.core.settings.SettingsRepository
import de.fitnesscoach.data.TrainingRepository
import de.fitnesscoach.data.db.AppDatabase
import de.fitnesscoach.data.exercisedb.ExerciseCatalog
import de.fitnesscoach.data.github.GitHubClient
import de.fitnesscoach.data.github.TokenStore
import de.fitnesscoach.feature.update.UpdateManager
import de.fitnesscoach.feature.workout.RestTimer
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** Manuelle Abhängigkeiten (AI_RULES §2). */
class AppContainer(context: Context) {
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
}
