package de.fitnesscoach.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface FitnessDao {
    // ---------- Studio ----------
    @Query("SELECT * FROM studio WHERE archived = 0 ORDER BY sortOrder, createdAt")
    fun studios(): Flow<List<StudioEntity>>

    @Query("SELECT * FROM studio WHERE archived = 0 ORDER BY sortOrder, createdAt")
    suspend fun studiosOnce(): List<StudioEntity>

    @Query("SELECT * FROM studio WHERE id = :id")
    suspend fun studio(id: String): StudioEntity?

    @Upsert suspend fun upsertStudio(s: StudioEntity)

    @Query("DELETE FROM studio WHERE id = :id")
    suspend fun deleteStudio(id: String)

    // ---------- Plan ----------
    @Query("SELECT * FROM plan WHERE studioId = :studioId AND archived = 0 ORDER BY sortOrder, createdAt")
    fun plans(studioId: String): Flow<List<PlanEntity>>

    /** Pläne aller Studios in Studio-Reihenfolge (gemeinsame Trainingswoche). */
    @Query(
        "SELECT plan.* FROM plan JOIN studio ON plan.studioId = studio.id WHERE plan.archived = 0 AND studio.archived = 0 " +
            "ORDER BY studio.sortOrder, studio.createdAt, plan.sortOrder, plan.createdAt"
    )
    fun plansAll(): Flow<List<PlanEntity>>

    @Query("SELECT * FROM plan_exercise ORDER BY sortOrder")
    fun planExercisesAll(): Flow<List<PlanExerciseEntity>>

    @Query("SELECT * FROM plan WHERE studioId = :studioId AND archived = 0 ORDER BY sortOrder, createdAt")
    suspend fun plansOnce(studioId: String): List<PlanEntity>

    @Query("SELECT * FROM plan WHERE id = :id")
    suspend fun plan(id: String): PlanEntity?

    @Upsert suspend fun upsertPlan(p: PlanEntity)

    @Query("DELETE FROM plan WHERE id = :id")
    suspend fun deletePlan(id: String)

    // ---------- Plan-Übungen ----------
    @Query("SELECT * FROM plan_exercise WHERE planId IN (SELECT id FROM plan WHERE studioId = :studioId) ORDER BY sortOrder")
    fun planExercisesForStudio(studioId: String): Flow<List<PlanExerciseEntity>>

    @Query("SELECT * FROM plan_exercise WHERE planId = :planId ORDER BY sortOrder")
    suspend fun planExercisesOnce(planId: String): List<PlanExerciseEntity>

    @Query("SELECT * FROM plan_exercise WHERE id = :id")
    suspend fun planExercise(id: String): PlanExerciseEntity?

    @Upsert suspend fun upsertPlanExercise(pe: PlanExerciseEntity)

    @Query("DELETE FROM plan_exercise WHERE id = :id")
    suspend fun deletePlanExercise(id: String)

    @Query("DELETE FROM plan_exercise WHERE planId = :planId")
    suspend fun deletePlanExercisesOfPlan(planId: String)

    // ---------- Trainingswoche ----------
    @Query("SELECT * FROM cycle WHERE studioId = :studioId AND endedAt IS NULL ORDER BY number DESC LIMIT 1")
    fun currentCycle(studioId: String): Flow<CycleEntity?>

    @Query("SELECT * FROM cycle WHERE studioId = :studioId AND endedAt IS NULL ORDER BY number DESC LIMIT 1")
    suspend fun currentCycleOnce(studioId: String): CycleEntity?

    @Query("SELECT * FROM cycle WHERE studioId = :studioId ORDER BY number DESC LIMIT 1")
    suspend fun lastCycle(studioId: String): CycleEntity?

    @Query("SELECT * FROM cycle WHERE id = :id")
    suspend fun cycle(id: String): CycleEntity?

    @Query("SELECT * FROM cycle WHERE studioId = :studioId AND number = :number LIMIT 1")
    suspend fun cycleByNumber(studioId: String, number: Int): CycleEntity?

    @Upsert suspend fun upsertCycle(c: CycleEntity)

    // ---------- Training ----------
    @Query("SELECT * FROM session WHERE cycleId = :cycleId ORDER BY startedAt")
    fun sessionsForCycle(cycleId: String): Flow<List<SessionEntity>>

    @Query("SELECT * FROM session WHERE cycleId = :cycleId AND status = 'FINISHED' ORDER BY startedAt")
    suspend fun finishedSessionsForCycle(cycleId: String): List<SessionEntity>

    @Query("SELECT * FROM session WHERE status IN ('RUNNING','PAUSED') ORDER BY startedAt DESC LIMIT 1")
    fun activeSession(): Flow<SessionEntity?>

    @Query("SELECT * FROM session WHERE status IN ('RUNNING','PAUSED') ORDER BY startedAt DESC LIMIT 1")
    suspend fun activeSessionOnce(): SessionEntity?

    @Query("SELECT * FROM session WHERE id = :id")
    fun session(id: String): Flow<SessionEntity?>

    @Query("SELECT * FROM session WHERE id = :id")
    suspend fun sessionOnce(id: String): SessionEntity?

    @Query("SELECT * FROM session WHERE status = 'FINISHED' ORDER BY startedAt DESC")
    fun finishedSessions(): Flow<List<SessionEntity>>

    @Query("SELECT startedAt FROM session WHERE status = 'FINISHED'")
    fun finishedSessionTimes(): Flow<List<Long>>

    @Query("SELECT MAX(COALESCE(endedAt, startedAt)) FROM session WHERE status = 'FINISHED'")
    suspend fun lastFinishedAt(): Long?

    @Upsert suspend fun upsertSession(s: SessionEntity)

    @Query("DELETE FROM session WHERE id = :id")
    suspend fun deleteSession(id: String)

    // ---------- Übungen im Training ----------
    @Query("SELECT * FROM session_exercise WHERE sessionId = :sessionId ORDER BY sortOrder")
    fun sessionExercises(sessionId: String): Flow<List<SessionExerciseEntity>>

    @Query("SELECT * FROM session_exercise WHERE sessionId = :sessionId ORDER BY sortOrder")
    suspend fun sessionExercisesOnce(sessionId: String): List<SessionExerciseEntity>

    @Query("SELECT * FROM session_exercise WHERE sessionId IN (:sessionIds)")
    suspend fun sessionExercisesFor(sessionIds: List<String>): List<SessionExerciseEntity>

    @Query("SELECT * FROM session_exercise WHERE id = :id")
    suspend fun sessionExercise(id: String): SessionExerciseEntity?

    @Upsert suspend fun upsertSessionExercise(se: SessionExerciseEntity)

    @Query("DELETE FROM session_exercise WHERE id = :id")
    suspend fun deleteSessionExercise(id: String)

    @Query("DELETE FROM session_exercise WHERE sessionId = :sessionId")
    suspend fun deleteSessionExercisesOf(sessionId: String)

    // ---------- Sätze ----------
    @Query("SELECT s.* FROM set_entry s JOIN session_exercise e ON s.sessionExerciseId = e.id WHERE e.sessionId = :sessionId ORDER BY s.idx")
    fun setsForSession(sessionId: String): Flow<List<SetEntity>>

    @Query("SELECT s.* FROM set_entry s JOIN session_exercise e ON s.sessionExerciseId = e.id WHERE e.sessionId = :sessionId ORDER BY s.idx")
    suspend fun setsForSessionOnce(sessionId: String): List<SetEntity>

    @Query("SELECT * FROM set_entry WHERE sessionExerciseId = :seId ORDER BY idx")
    suspend fun setsOf(seId: String): List<SetEntity>

    @Query("SELECT * FROM set_entry WHERE id = :id")
    suspend fun set(id: String): SetEntity?

    @Upsert suspend fun upsertSet(s: SetEntity)

    @Upsert suspend fun upsertSets(s: List<SetEntity>)

    @Query("DELETE FROM set_entry WHERE id = :id")
    suspend fun deleteSet(id: String)

    @Query("DELETE FROM set_entry WHERE sessionExerciseId = :seId")
    suspend fun deleteSetsOf(seId: String)

    @Query("DELETE FROM set_entry WHERE sessionExerciseId IN (SELECT id FROM session_exercise WHERE sessionId = :sessionId)")
    suspend fun deleteSetsOfSession(sessionId: String)

    @Query("SELECT MAX(doneAt) FROM set_entry WHERE sessionExerciseId IN (SELECT id FROM session_exercise WHERE sessionId = :sessionId)")
    suspend fun lastDoneAt(sessionId: String): Long?

    /** Arbeitssätze der Übung aus abgeschlossenen Trainings (ohne Testsätze), neueste zuerst. */
    @Query(
        """SELECT ss.id AS sessionId, ss.startedAt AS startedAt, s.reps AS reps, s.weightKg AS weightKg, s.rir AS rir, ss.comeback AS comeback
           FROM set_entry s
           JOIN session_exercise e ON s.sessionExerciseId = e.id
           JOIN session ss ON e.sessionId = ss.id
           WHERE e.exerciseId = :exerciseId AND ss.status = 'FINISHED' AND s.done = 1 AND s.isWarmup = 0
             AND ss.id != :excludeSessionId
           ORDER BY ss.startedAt DESC, s.idx"""
    )
    suspend fun historySets(exerciseId: String, excludeSessionId: String): List<HistorySet>

    /** Sätze des letzten abgeschlossenen Trainings mit dieser Plan-Übung. */
    @Query(
        """SELECT s.* FROM set_entry s WHERE s.sessionExerciseId = (
              SELECT e.id FROM session_exercise e JOIN session ss ON e.sessionId = ss.id
              WHERE e.planExerciseId = :planExerciseId AND ss.status = 'FINISHED'
              ORDER BY ss.startedAt DESC LIMIT 1)
           ORDER BY s.idx"""
    )
    suspend fun lastSetsForPlanExercise(planExerciseId: String): List<SetEntity>

    /** Sätze des letzten abgeschlossenen Trainings mit dieser Übung (beliebiger Plan). */
    @Query(
        """SELECT s.* FROM set_entry s WHERE s.sessionExerciseId = (
              SELECT e.id FROM session_exercise e JOIN session ss ON e.sessionId = ss.id
              WHERE e.exerciseId = :exerciseId AND ss.status = 'FINISHED'
              ORDER BY ss.startedAt DESC LIMIT 1)
           ORDER BY s.idx"""
    )
    suspend fun lastSetsForExercise(exerciseId: String): List<SetEntity>

    @Query(
        """SELECT COUNT(*) FROM set_entry s JOIN session_exercise e ON s.sessionExerciseId = e.id
           JOIN session ss ON e.sessionId = ss.id
           WHERE e.exerciseId = :exerciseId AND ss.status = 'FINISHED' AND s.done = 1"""
    )
    suspend fun doneSetCount(exerciseId: String): Int

    @Query(
        """SELECT e.exerciseId AS exerciseId, COUNT(DISTINCT e.sessionId) AS cnt FROM session_exercise e
           JOIN session ss ON e.sessionId = ss.id WHERE ss.status = 'FINISHED' GROUP BY e.exerciseId"""
    )
    fun exerciseUsage(): Flow<List<ExerciseCount>>

    /** Letztes Arbeitsgewicht je Übung (für Anzeige in der Plan-Karte). */
    @Query(
        """SELECT e.exerciseId AS exerciseId, s.weightKg AS weightKg FROM set_entry s
           JOIN session_exercise e ON s.sessionExerciseId = e.id
           JOIN session ss ON e.sessionId = ss.id
           WHERE ss.status = 'FINISHED' AND s.done = 1 AND s.isWarmup = 0
           ORDER BY ss.startedAt ASC, s.idx ASC"""
    )
    fun lastWeights(): Flow<List<ExerciseWeight>>

    // ---------- Eigene Übungen ----------
    @Query("SELECT * FROM custom_exercise ORDER BY nameDe")
    fun customExercises(): Flow<List<CustomExerciseEntity>>

    @Upsert suspend fun upsertCustomExercise(c: CustomExerciseEntity)

    // ---------- Notizen ----------
    @Query("SELECT * FROM exercise_note WHERE studioId = :studioId AND exerciseId = :exerciseId")
    suspend fun note(studioId: String, exerciseId: String): ExerciseNoteEntity?

    @Query("SELECT * FROM exercise_note WHERE studioId = :studioId")
    fun notesForStudio(studioId: String): Flow<List<ExerciseNoteEntity>>

    @Upsert suspend fun upsertNote(n: ExerciseNoteEntity)

    // ---------- Vorbelegung (Plan-Übung / Übung), optional nur normale Trainings ----------
    @Query(
        """SELECT s.* FROM set_entry s WHERE s.sessionExerciseId = (
              SELECT e.id FROM session_exercise e JOIN session ss ON e.sessionId = ss.id
              WHERE e.planExerciseId = :planExerciseId AND ss.status = 'FINISHED' AND (:normalOnly = 0 OR ss.comeback = 0)
              ORDER BY ss.startedAt DESC LIMIT 1 OFFSET :offset)
           ORDER BY s.idx"""
    )
    suspend fun setsForPlanExerciseNth(planExerciseId: String, normalOnly: Int, offset: Int): List<SetEntity>

    @Query(
        """SELECT s.* FROM set_entry s WHERE s.sessionExerciseId = (
              SELECT e.id FROM session_exercise e JOIN session ss ON e.sessionId = ss.id
              WHERE e.exerciseId = :exerciseId AND ss.status = 'FINISHED' AND (:normalOnly = 0 OR ss.comeback = 0)
              ORDER BY ss.startedAt DESC LIMIT 1 OFFSET :offset)
           ORDER BY s.idx"""
    )
    suspend fun setsForExerciseNth(exerciseId: String, normalOnly: Int, offset: Int): List<SetEntity>

    @Query(
        """SELECT ss.* FROM session ss JOIN session_exercise e ON e.sessionId = ss.id
           WHERE e.exerciseId = :exerciseId AND ss.status = 'FINISHED' ORDER BY ss.startedAt DESC LIMIT 1"""
    )
    suspend fun lastSessionWithExercise(exerciseId: String): SessionEntity?

    @Query("SELECT * FROM session WHERE planId = :planId AND status = 'FINISHED' ORDER BY startedAt DESC LIMIT :n")
    suspend fun lastSessionsOfPlan(planId: String, n: Int): List<SessionEntity>

    @Query("SELECT * FROM session WHERE status = 'FINISHED' ORDER BY startedAt DESC")
    suspend fun finishedSessionsOnce(): List<SessionEntity>

    /** Alle abgeschlossenen Arbeitssätze (für Auswertung). */
    @Query(
        """SELECT ss.id AS sessionId, ss.startedAt AS startedAt, e.exerciseId AS exerciseId, s.reps AS reps,
                  s.weightKg AS weightKg, s.rir AS rir, ss.comeback AS comeback
           FROM set_entry s JOIN session_exercise e ON s.sessionExerciseId = e.id JOIN session ss ON e.sessionId = ss.id
           WHERE ss.status = 'FINISHED' AND s.done = 1 AND s.isWarmup = 0 AND e.isTest = 0
           ORDER BY ss.startedAt"""
    )
    fun statSets(): Flow<List<StatSet>>

    @Query(
        """SELECT e.exerciseId AS exerciseId, e.sessionId AS sessionId, s.doneAt AS doneAt
           FROM set_entry s JOIN session_exercise e ON s.sessionExerciseId = e.id JOIN session ss ON e.sessionId = ss.id
           WHERE ss.status = 'FINISHED' AND s.done = 1 AND s.doneAt IS NOT NULL
           ORDER BY e.sessionId, s.doneAt"""
    )
    suspend fun doneSetTimes(): List<DoneSetTime>

    // ---------- Körpergewicht ----------
    @Query("SELECT * FROM bodyweight ORDER BY dateMs") fun bodyweight(): Flow<List<BodyweightEntity>>
    @Upsert suspend fun upsertBodyweight(b: BodyweightEntity)
    @Query("DELETE FROM bodyweight WHERE id = :id") suspend fun deleteBodyweight(id: String)

    // ---------- Gerätestufen ----------
    @Query("SELECT * FROM device_scale WHERE studioId = :studioId AND exerciseId = :exerciseId")
    suspend fun deviceScale(studioId: String, exerciseId: String): DeviceScaleEntity?
    @Upsert suspend fun upsertDeviceScale(d: DeviceScaleEntity)

    // ---------- Favoriten ----------
    @Query("SELECT exerciseId FROM favorite") fun favorites(): Flow<List<String>>
    @Upsert suspend fun upsertFavorite(f: FavoriteEntity)
    @Query("DELETE FROM favorite WHERE exerciseId = :id") suspend fun deleteFavorite(id: String)

    // ---------- Archiv ----------
    @Query("SELECT * FROM studio WHERE archived = 1 ORDER BY name") fun archivedStudios(): Flow<List<StudioEntity>>
    @Query("SELECT * FROM plan WHERE archived = 1 AND deleted = 0 ORDER BY updatedAt DESC") fun archivedPlans(): Flow<List<PlanEntity>>

    // ---------- Ziele ----------
    @Query("SELECT * FROM goal WHERE deleted = 0 ORDER BY createdAt") fun goals(): Flow<List<GoalEntity>>
    @Query("SELECT * FROM goal WHERE id = :id") suspend fun goal(id: String): GoalEntity?
    @Upsert suspend fun upsertGoal(g: GoalEntity)

    // ---------- Körpermaße ----------
    @Query("SELECT * FROM measurement WHERE deleted = 0 ORDER BY dateMs") fun measurements(): Flow<List<MeasurementEntity>>
    @Query("SELECT * FROM measurement WHERE id = :id") suspend fun measurement(id: String): MeasurementEntity?
    @Upsert suspend fun upsertMeasurement(m: MeasurementEntity)

    // ---------- Export / Sync ----------
    @Query("SELECT * FROM studio") suspend fun allStudios(): List<StudioEntity>
    @Query("SELECT * FROM plan") suspend fun allPlans(): List<PlanEntity>
    @Query("SELECT * FROM plan_exercise") suspend fun allPlanExercises(): List<PlanExerciseEntity>
    @Query("SELECT * FROM cycle") suspend fun allCycles(): List<CycleEntity>
    @Query("SELECT * FROM session") suspend fun allSessions(): List<SessionEntity>
    @Query("SELECT * FROM session_exercise") suspend fun allSessionExercises(): List<SessionExerciseEntity>
    @Query("SELECT * FROM set_entry") suspend fun allSets(): List<SetEntity>
    @Query("SELECT * FROM custom_exercise") suspend fun allCustom(): List<CustomExerciseEntity>
    @Query("SELECT * FROM exercise_note") suspend fun allNotes(): List<ExerciseNoteEntity>
    @Query("SELECT * FROM bodyweight") suspend fun allBodyweight(): List<BodyweightEntity>
    @Query("SELECT * FROM device_scale") suspend fun allDeviceScales(): List<DeviceScaleEntity>
    @Query("SELECT * FROM favorite") suspend fun allFavorites(): List<FavoriteEntity>
    @Query("SELECT * FROM goal") suspend fun allGoals(): List<GoalEntity>
    @Query("SELECT * FROM measurement") suspend fun allMeasurements(): List<MeasurementEntity>

    @Upsert suspend fun upsertStudios(l: List<StudioEntity>)
    @Upsert suspend fun upsertPlans(l: List<PlanEntity>)
    @Upsert suspend fun upsertPlanExercises(l: List<PlanExerciseEntity>)
    @Upsert suspend fun upsertCycles(l: List<CycleEntity>)
    @Upsert suspend fun upsertSessions(l: List<SessionEntity>)
    @Upsert suspend fun upsertSessionExercises(l: List<SessionExerciseEntity>)
    @Upsert suspend fun upsertCustoms(l: List<CustomExerciseEntity>)
    @Upsert suspend fun upsertNotes(l: List<ExerciseNoteEntity>)
    @Upsert suspend fun upsertBodyweights(l: List<BodyweightEntity>)
    @Upsert suspend fun upsertDeviceScales(l: List<DeviceScaleEntity>)
    @Upsert suspend fun upsertFavorites(l: List<FavoriteEntity>)
    @Upsert suspend fun upsertGoals(l: List<GoalEntity>)
    @Upsert suspend fun upsertMeasurements(l: List<MeasurementEntity>)

    // ---------- Studio endgültig löschen (alles, was am Studio hängt) ----------
    @Query("SELECT * FROM plan WHERE studioId = :sid") suspend fun allPlansOfStudio(sid: String): List<PlanEntity>
    @Query("SELECT * FROM cycle WHERE studioId = :sid") suspend fun cyclesOfStudio(sid: String): List<CycleEntity>
    @Query("SELECT * FROM session WHERE studioId = :sid") suspend fun sessionsOfStudio(sid: String): List<SessionEntity>
    @Query("SELECT COUNT(*) FROM session WHERE studioId = :sid AND status = 'FINISHED'") suspend fun finishedCountOfStudio(sid: String): Int
    @Query("DELETE FROM set_entry WHERE sessionExerciseId IN (SELECT se.id FROM session_exercise se JOIN session s ON s.id = se.sessionId WHERE s.studioId = :sid)") suspend fun deleteSetsOfStudio(sid: String)
    @Query("DELETE FROM session_exercise WHERE sessionId IN (SELECT id FROM session WHERE studioId = :sid)") suspend fun deleteSessionExercisesOfStudio(sid: String)
    @Query("DELETE FROM session WHERE studioId = :sid") suspend fun deleteSessionsOfStudio(sid: String)
    @Query("DELETE FROM plan_exercise WHERE planId IN (SELECT id FROM plan WHERE studioId = :sid)") suspend fun deletePlanExercisesOfStudio(sid: String)
    @Query("DELETE FROM plan WHERE studioId = :sid") suspend fun deletePlansOfStudio(sid: String)
    @Query("DELETE FROM cycle WHERE studioId = :sid") suspend fun deleteCyclesOfStudio(sid: String)
    @Query("DELETE FROM exercise_note WHERE studioId = :sid") suspend fun deleteNotesOfStudio(sid: String)
    @Query("DELETE FROM device_scale WHERE studioId = :sid") suspend fun deleteDeviceScalesOfStudio(sid: String)

    @Query("DELETE FROM studio") suspend fun clearStudios()
    @Query("DELETE FROM plan") suspend fun clearPlans()
    @Query("DELETE FROM plan_exercise") suspend fun clearPlanExercises()
    @Query("DELETE FROM cycle") suspend fun clearCycles()
    @Query("DELETE FROM session") suspend fun clearSessions()
    @Query("DELETE FROM session_exercise") suspend fun clearSessionExercises()
    @Query("DELETE FROM set_entry") suspend fun clearSets()
    @Query("DELETE FROM custom_exercise") suspend fun clearCustom()
    @Query("DELETE FROM exercise_note") suspend fun clearNotes()
    @Query("DELETE FROM bodyweight") suspend fun clearBodyweight()
    @Query("DELETE FROM device_scale") suspend fun clearDeviceScales()
    @Query("DELETE FROM favorite") suspend fun clearFavorites()
    @Query("DELETE FROM goal") suspend fun clearGoals()
    @Query("DELETE FROM measurement") suspend fun clearMeasurements()
}

data class StatSet(
    val sessionId: String,
    val startedAt: Long,
    val exerciseId: String,
    val reps: Int,
    val weightKg: Double,
    val rir: Int?,
    val comeback: Int,
)

data class ExerciseWeight(val exerciseId: String, val weightKg: Double)
