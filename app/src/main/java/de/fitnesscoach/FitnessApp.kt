package de.fitnesscoach

import android.app.Application
import de.fitnesscoach.feature.workout.WorkoutService

class FitnessApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        WorkoutService.createChannels(this)
    }
}
