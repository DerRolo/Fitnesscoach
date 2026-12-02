package de.fitnesscoach.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        StudioEntity::class, PlanEntity::class, PlanExerciseEntity::class, CycleEntity::class,
        SessionEntity::class, SessionExerciseEntity::class, SetEntity::class,
        CustomExerciseEntity::class, ExerciseNoteEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): FitnessDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "fitnesscoach.db")
                // Migrationen sind Pflicht (AI_RULES §2) – niemals destructive fallback.
                .build()
    }
}
