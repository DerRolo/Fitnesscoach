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

    /** Arbeitssätze der Übung aus abgeschlossenen Trainings (ohne Testsätze), neueste zuerst. */
    @Query(
        """SELECT ss.id AS sessionId, ss.startedAt AS startedAt, s.reps AS reps, s.weightKg AS weightKg, s.rir AS rir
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
}

data class ExerciseWeight(val exerciseId: String, val weightKg: Double)
