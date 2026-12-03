package de.fitnesscoach.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        StudioEntity::class, PlanEntity::class, PlanExerciseEntity::class, CycleEntity::class,
        SessionEntity::class, SessionExerciseEntity::class, SetEntity::class,
        CustomExerciseEntity::class, ExerciseNoteEntity::class,
        BodyweightEntity::class, DeviceScaleEntity::class, FavoriteEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): FitnessDao

    companion object {
        /** Alle Tabellen (für Änderungs-Erkennung beim Sync). */
        val TABLES = arrayOf(
            "studio", "plan", "plan_exercise", "cycle", "session", "session_exercise", "set_entry",
            "custom_exercise", "exercise_note", "bodyweight", "device_scale", "favorite",
        )

        /** 1.0 → 1.6: neue Felder und Tabellen. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `studio` ADD COLUMN `equipment` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `studio` ADD COLUMN `steps` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `plan_exercise` ADD COLUMN `weightHint` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `session_exercise` ADD COLUMN `weightHint` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `session` ADD COLUMN `comeback` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `session` ADD COLUMN `comebackFactor` REAL NOT NULL DEFAULT 1.0")
                db.execSQL("ALTER TABLE `custom_exercise` ADD COLUMN `imagePath` TEXT")
                db.execSQL("ALTER TABLE `custom_exercise` ADD COLUMN `compareId` TEXT")
                db.execSQL("ALTER TABLE `custom_exercise` ADD COLUMN `showImage` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("CREATE TABLE IF NOT EXISTS `bodyweight` (`id` TEXT NOT NULL, `dateMs` INTEGER NOT NULL, `kg` REAL NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `device_scale` (`studioId` TEXT NOT NULL, `exerciseId` TEXT NOT NULL, `startKg` REAL NOT NULL, `stepKg` REAL NOT NULL, `levels` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`studioId`, `exerciseId`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `favorite` (`exerciseId` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`exerciseId`))")
            }
        }

        /** 1.6 → 1.7: Gerätebereich und Schrittweite je Übung. Bestehende Stufen-Einträge bleiben Stufen-Geräte. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `device_scale` ADD COLUMN `minKg` REAL")
                db.execSQL("ALTER TABLE `device_scale` ADD COLUMN `maxKg` REAL")
                db.execSQL("ALTER TABLE `device_scale` ADD COLUMN `weightStepKg` REAL")
                db.execSQL("ALTER TABLE `device_scale` ADD COLUMN `usesLevels` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `device_scale` SET `usesLevels` = 1")
            }
        }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "fitnesscoach.db")
                // Migrationen sind Pflicht (AI_RULES §2) – niemals destructive fallback.
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}
