package de.fitnesscoach

import android.app.Application
import de.fitnesscoach.feature.reminder.ReminderWorker
import de.fitnesscoach.feature.workout.WorkoutService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class FitnessApp : Application() {
    lateinit var container: AppContainer
        private set
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        WorkoutService.createChannels(this)
        ReminderWorker.createChannel(this)
        appScope.launch {
            container.sync.applySettings()
            container.sync.schedulePeriodic()
            container.sync.schedule(5)
            ReminderWorker.schedule(this@FitnessApp, container.settings.current())
            runCatching { container.backups.autoDaily() }
            runCatching { container.health.applySettings() }
        }
    }
}
