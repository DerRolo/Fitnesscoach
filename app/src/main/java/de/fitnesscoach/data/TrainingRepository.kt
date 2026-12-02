package de.fitnesscoach.data

import androidx.room.withTransaction
import de.fitnesscoach.core.settings.Feature
import de.fitnesscoach.core.settings.SettingsRepository
import de.fitnesscoach.core.util.Units
import de.fitnesscoach.core.util.newId
import de.fitnesscoach.core.util.now
import de.fitnesscoach.data.db.AppDatabase
import de.fitnesscoach.data.db.CustomExerciseEntity
import de.fitnesscoach.data.db.CycleEntity
import de.fitnesscoach.data.db.ExerciseNoteEntity
import de.fitnesscoach.data.db.PlanEntity
import de.fitnesscoach.data.db.PlanExerciseEntity
import de.fitnesscoach.data.db.SessionEntity
import de.fitnesscoach.data.db.SessionExerciseEntity
import de.fitnesscoach.data.db.SessionStatus
import de.fitnesscoach.data.db.SetEntity
import de.fitnesscoach.data.db.StudioEntity
import de.fitnesscoach.data.exercisedb.ExerciseCatalog
import de.fitnesscoach.domain.ExerciseResult
import de.fitnesscoach.domain.Goal
import de.fitnesscoach.domain.SessionStats
import de.fitnesscoach.domain.SetPerf
import de.fitnesscoach.domain.Stats
import de.fitnesscoach.domain.TrainingConfig
import de.fitnesscoach.domain.TrainingMath

/**
 * Alle schreibenden Trainings-Operationen. Änderungen im Training werden sofort in den Plan übernommen (SPEC 4.2).
 */
class TrainingRepository(
    private val db: AppDatabase,
    private val catalog: ExerciseCatalog,
    private val settings: SettingsRepository,
) {
    val dao = db.dao()

    // ======================= Studio =======================

    suspend fun createStudio(name: String): String {
        val t = now()
        val order = dao.studiosOnce().size
        val id = newId()
        dao.upsertStudio(StudioEntity(id = id, name = name, sortOrder = order, colorIndex = order % 6, createdAt = t, updatedAt = t))
        ensureCycle(id)
        settings.setActiveStudio(id)
        return id
    }

    suspend fun renameStudio(id: String, name: String) {
        val s = dao.studio(id) ?: return
        dao.upsertStudio(s.copy(name = name, updatedAt = now()))
    }

    suspend fun setTrainingsPerWeek(id: String, n: Int) {
        val s = dao.studio(id) ?: return
        dao.upsertStudio(s.copy(trainingsPerWeek = n.coerceIn(0, 14), updatedAt = now()))
    }

    /** Studio inkl. Pläne, Plan-Übungen und Notizen kopieren. */
    suspend fun copyStudio(id: String, newName: String): String = db.withTransaction {
        val src = dao.studio(id) ?: return@withTransaction id
        val t = now()
        val newStudio = newId()
        dao.upsertStudio(src.copy(id = newStudio, name = newName, sortOrder = dao.studiosOnce().size, createdAt = t, updatedAt = t))
        for (p in dao.plansOnce(id)) copyPlanInternal(p, newStudio, p.name)
        ensureCycle(newStudio)
        newStudio
    }

    suspend fun archiveStudio(id: String) {
        val s = dao.studio(id) ?: return
        dao.upsertStudio(s.copy(archived = true, updatedAt = now()))
        val next = dao.studiosOnce().firstOrNull()
        settings.setActiveStudio(next?.id)
    }

    // ======================= Plan =======================

    suspend fun createPlan(studioId: String, name: String): String {
        val t = now()
        val id = newId()
        dao.upsertPlan(PlanEntity(id = id, studioId = studioId, name = name, sortOrder = dao.plansOnce(studioId).size, createdAt = t, updatedAt = t))
        return id
    }

    suspend fun renamePlan(id: String, name: String) {
        val p = dao.plan(id) ?: return
        dao.upsertPlan(p.copy(name = name, updatedAt = now()))
    }

    suspend fun copyPlan(planId: String, targetStudioId: String, newName: String): String = db.withTransaction {
        val p = dao.plan(planId) ?: return@withTransaction planId
        copyPlanInternal(p, targetStudioId, newName)
    }

    private suspend fun copyPlanInternal(p: PlanEntity, targetStudioId: String, newName: String): String {
        val t = now()
        val newPlan = newId()
        dao.upsertPlan(p.copy(id = newPlan, studioId = targetStudioId, name = newName, sortOrder = dao.plansOnce(targetStudioId).size, createdAt = t, updatedAt = t))
        for (pe in dao.planExercisesOnce(p.id)) {
            dao.upsertPlanExercise(pe.copy(id = newId(), planId = newPlan, updatedAt = t))
            dao.note(p.studioId, pe.exerciseId)?.let { n ->
                if (targetStudioId != p.studioId && dao.note(targetStudioId, pe.exerciseId) == null)
                    dao.upsertNote(n.copy(studioId = targetStudioId, updatedAt = t))
            }
        }
        return newPlan
    }

    suspend fun archivePlan(id: String) {
        val p = dao.plan(id) ?: return
        dao.upsertPlan(p.copy(archived = true, updatedAt = now()))
    }

    suspend fun reorderPlans(ids: List<String>) = db.withTransaction {
        ids.forEachIndexed { i, id -> dao.plan(id)?.let { dao.upsertPlan(it.copy(sortOrder = i, updatedAt = now())) } }
    }

    // ======================= Plan-Übungen =======================

    private fun defaultsFor(exerciseId: String): Triple<Int, Int, Int> {
        val ex = catalog.get(exerciseId)
        val (rMin, rMax) = TrainingMath.repRange(Goal.HYPERTROPHY)
        val rest = TrainingMath.defaultRest(Goal.HYPERTROPHY, ex?.mechanic, ex?.equipment, ex?.category, ex?.primary.orEmpty())
        return Triple(rMin, rMax, rest)
    }

    suspend fun addExerciseToPlan(planId: String, exerciseId: String): PlanExerciseEntity {
        val (rMin, rMax, rest) = defaultsFor(exerciseId)
        val pe = PlanExerciseEntity(
            id = newId(), planId = planId, exerciseId = exerciseId,
            sortOrder = dao.planExercisesOnce(planId).size,
            sets = TrainingConfig.DEFAULT_SETS, repMin = rMin, repMax = rMax, restSec = rest, updatedAt = now(),
        )
        dao.upsertPlanExercise(pe)
        return pe
    }

    suspend fun removePlanExercise(id: String): PlanExerciseEntity? {
        val pe = dao.planExercise(id) ?: return null
        dao.deletePlanExercise(id)
        return pe
    }

    suspend fun restorePlanExercise(pe: PlanExerciseEntity) = dao.upsertPlanExercise(pe)

    suspend fun reorderPlanExercises(ids: List<String>) = db.withTransaction {
        ids.forEachIndexed { i, id -> dao.planExercise(id)?.let { dao.upsertPlanExercise(it.copy(sortOrder = i, updatedAt = now())) } }
    }

    suspend fun updatePlanExercise(id: String, transform: (PlanExerciseEntity) -> PlanExerciseEntity) {
        val pe = dao.planExercise(id) ?: return
        dao.upsertPlanExercise(transform(pe).copy(updatedAt = now()))
    }

    suspend fun replacePlanExercise(id: String, newExerciseId: String) {
        val (rMin, rMax, rest) = defaultsFor(newExerciseId)
        updatePlanExercise(id) { it.copy(exerciseId = newExerciseId, repMin = rMin, repMax = rMax, restSec = rest) }
    }

    // ======================= Trainingswoche =======================

    suspend fun ensureCycle(studioId: String): CycleEntity {
        dao.currentCycleOnce(studioId)?.let { return it }
        val last = dao.lastCycle(studioId)
        val c = CycleEntity(id = newId(), studioId = studioId, number = (last?.number ?: 0) + 1, startedAt = now())
        dao.upsertCycle(c)
        return c
    }

    /** Beendet die laufende Trainingswoche und startet die nächste. Gibt die beendete Woche zurück. */
    suspend fun endCycle(studioId: String): CycleEntity? = db.withTransaction {
        val c = dao.currentCycleOnce(studioId) ?: return@withTransaction null
        val ended = c.copy(endedAt = now())
        dao.upsertCycle(ended)
        dao.upsertCycle(CycleEntity(id = newId(), studioId = studioId, number = c.number + 1, startedAt = now()))
        ended
    }

    // ======================= Training =======================

    suspend fun startSession(planId: String): String = db.withTransaction {
        dao.activeSessionOnce()?.let { return@withTransaction it.id }
        val plan = dao.plan(planId) ?: error("Plan fehlt")
        val cycle = ensureCycle(plan.studioId)
        val t = now()
        val sessionId = newId()
        dao.upsertSession(
            SessionEntity(
                id = sessionId, studioId = plan.studioId, planId = plan.id, planName = plan.name, cycleId = cycle.id,
                status = SessionStatus.RUNNING, startedAt = t, resumedAt = t, updatedAt = t,
            )
        )
        dao.planExercisesOnce(planId).forEachIndexed { i, pe -> addSessionExerciseInternal(sessionId, pe, i) }
        sessionId
    }

    private suspend fun addSessionExerciseInternal(sessionId: String, pe: PlanExerciseEntity, order: Int): String {
        val isTest = dao.doneSetCount(pe.exerciseId) == 0
        val se = SessionExerciseEntity(
            id = newId(), sessionId = sessionId, exerciseId = pe.exerciseId, planExerciseId = pe.id,
            sortOrder = order, restSec = pe.restSec, repMin = pe.repMin, repMax = pe.repMax,
            inputUnit = pe.inputUnit, isTest = isTest,
        )
        dao.upsertSessionExercise(se)
        dao.upsertSets(prefillSets(se, pe.sets, pe.warmupSets, isTest))
        return se.id
    }

    /** Vorbelegung (SPEC 5.2): nie leere Felder. Testsätze: keine Vorschläge. */
    private suspend fun prefillSets(se: SessionExerciseEntity, sets: Int, warmups: Int, isTest: Boolean): List<SetEntity> {
        val progression = settings.current().on(Feature.SUGGESTIONS)
        val last = (se.planExerciseId?.let { dao.lastSetsForPlanExercise(it) }.orEmpty())
            .ifEmpty { dao.lastSetsForExercise(se.exerciseId) }
            .filter { it.done && !it.isWarmup }
            .map { SetPerf(it.reps, it.weightKg, it.rir) }
        val step = TrainingMath.stepFor(catalog.get(se.exerciseId)?.equipment)
        val targets = if (isTest) TrainingMath.nextSession(emptyList(), sets, se.repMin, se.repMax, step, false)
        else TrainingMath.nextSession(last, sets, se.repMin, se.repMax, step, progression)
        val out = mutableListOf<SetEntity>()
        val firstKg = targets.firstOrNull()?.kg ?: 0.0
        repeat(warmups) { i ->
            val kg = TrainingMath.roundTo(firstKg * (0.5 + 0.2 * i), step)
            out += newSet(se, out.size, reps = 10, kg = kg, warmup = true)
        }
        targets.forEach { tg -> out += newSet(se, out.size, tg.reps, tg.kg, warmup = false) }
        return out
    }

    private fun newSet(se: SessionExerciseEntity, idx: Int, reps: Int, kg: Double, warmup: Boolean): SetEntity {
        val raw = if (se.inputUnit == "LBS") Units.kgToLb(kg) else kg
        return SetEntity(
            id = newId(), sessionExerciseId = se.id, idx = idx, isWarmup = warmup,
            reps = reps, weightKg = kg, rawValue = raw, rawUnit = se.inputUnit,
        )
    }

    suspend fun addExerciseToSession(sessionId: String, exerciseId: String) = db.withTransaction {
        val s = dao.sessionOnce(sessionId) ?: return@withTransaction
        val pe = addExerciseToPlan(s.planId, exerciseId)
        addSessionExerciseInternal(sessionId, pe, dao.sessionExercisesOnce(sessionId).size)
    }

    suspend fun replaceSessionExercise(sessionExerciseId: String, newExerciseId: String) = db.withTransaction {
        val se = dao.sessionExercise(sessionExerciseId) ?: return@withTransaction
        val (rMin, rMax, rest) = defaultsFor(newExerciseId)
        se.planExerciseId?.let { replacePlanExercise(it, newExerciseId) }
        val updated = se.copy(exerciseId = newExerciseId, repMin = rMin, repMax = rMax, restSec = rest, isTest = dao.doneSetCount(newExerciseId) == 0)
        dao.upsertSessionExercise(updated)
        val count = dao.setsOf(se.id).count { !it.isWarmup }.coerceAtLeast(1)
        dao.deleteSetsOf(se.id)
        dao.upsertSets(prefillSets(updated, count, 0, updated.isTest))
    }

    data class RemovedSessionExercise(val se: SessionExerciseEntity, val sets: List<SetEntity>, val pe: PlanExerciseEntity?)

    /** Entfernt die Übung aus Training und Plan; Rückgabe für „Rückgängig“. */
    suspend fun removeSessionExercise(sessionExerciseId: String): RemovedSessionExercise? = db.withTransaction {
        val se = dao.sessionExercise(sessionExerciseId) ?: return@withTransaction null
        val sets = dao.setsOf(se.id)
        val pe = se.planExerciseId?.let { dao.planExercise(it) }
        dao.deleteSetsOf(se.id)
        dao.deleteSessionExercise(se.id)
        se.planExerciseId?.let { dao.deletePlanExercise(it) }
        RemovedSessionExercise(se, sets, pe)
    }

    suspend fun restoreSessionExercise(r: RemovedSessionExercise) = db.withTransaction {
        r.pe?.let { dao.upsertPlanExercise(it) }
        dao.upsertSessionExercise(r.se)
        dao.upsertSets(r.sets)
    }

    suspend fun reorderSessionExercises(ids: List<String>) = db.withTransaction {
        val planIds = mutableListOf<String>()
        ids.forEachIndexed { i, id ->
            dao.sessionExercise(id)?.let { se ->
                dao.upsertSessionExercise(se.copy(sortOrder = i))
                se.planExerciseId?.let { planIds += it }
            }
        }
        reorderPlanExercises(planIds)
    }

    suspend fun addSet(sessionExerciseId: String) = db.withTransaction {
        val se = dao.sessionExercise(sessionExerciseId) ?: return@withTransaction
        val sets = dao.setsOf(se.id)
        val ref = sets.lastOrNull { !it.isWarmup }
        dao.upsertSet(
            SetEntity(
                id = newId(), sessionExerciseId = se.id, idx = (sets.maxOfOrNull { it.idx } ?: -1) + 1,
                reps = ref?.reps ?: (se.repMin + se.repMax) / 2, weightKg = ref?.weightKg ?: 0.0,
                rawValue = ref?.rawValue ?: 0.0, rawUnit = se.inputUnit,
            )
        )
        syncPlanSetCount(se)
    }

    suspend fun addWarmupSet(sessionExerciseId: String) = db.withTransaction {
        val se = dao.sessionExercise(sessionExerciseId) ?: return@withTransaction
        val sets = dao.setsOf(se.id)
        val firstWork = sets.firstOrNull { !it.isWarmup }
        val step = TrainingMath.stepFor(catalog.get(se.exerciseId)?.equipment)
        val kg = TrainingMath.roundTo((firstWork?.weightKg ?: 0.0) * 0.5, step)
        // Aufwärmsatz vor die Arbeitssätze schieben
        val shifted = sets.map { it.copy(idx = it.idx + 1) }
        dao.upsertSets(shifted)
        dao.upsertSet(newSet(se, 0, 10, kg, warmup = true))
        se.planExerciseId?.let { pid -> updatePlanExercise(pid) { it.copy(warmupSets = (sets.count { s -> s.isWarmup } + 1)) } }
    }

    suspend fun removeLastSet(sessionExerciseId: String) = db.withTransaction {
        val se = dao.sessionExercise(sessionExerciseId) ?: return@withTransaction
        val sets = dao.setsOf(se.id)
        val last = sets.lastOrNull { !it.done } ?: sets.lastOrNull() ?: return@withTransaction
        if (sets.size <= 1) return@withTransaction
        dao.deleteSet(last.id)
        syncPlanSetCount(se)
    }

    suspend fun removeSet(setId: String) = db.withTransaction {
        val s = dao.set(setId) ?: return@withTransaction
        val se = dao.sessionExercise(s.sessionExerciseId) ?: return@withTransaction
        if (dao.setsOf(se.id).size <= 1) return@withTransaction
        dao.deleteSet(setId)
        syncPlanSetCount(se)
    }

    private suspend fun syncPlanSetCount(se: SessionExerciseEntity) {
        val sets = dao.setsOf(se.id)
        se.planExerciseId?.let { pid ->
            updatePlanExercise(pid) { it.copy(sets = sets.count { s -> !s.isWarmup }.coerceAtLeast(1), warmupSets = sets.count { s -> s.isWarmup }) }
        }
    }

    suspend fun updateSetReps(setId: String, reps: Int) {
        val s = dao.set(setId) ?: return
        dao.upsertSet(s.copy(reps = reps.coerceIn(0, 999), userEdited = true))
    }

    suspend fun updateSetWeight(setId: String, raw: Double, unit: String) {
        val s = dao.set(setId) ?: return
        val kg = if (unit == "LBS") Units.lbToKg(raw) else raw
        dao.upsertSet(s.copy(rawValue = raw, rawUnit = unit, weightKg = kg.coerceAtLeast(0.0), userEdited = true))
    }

    suspend fun updateSetRir(setId: String, rir: Int?) {
        val s = dao.set(setId) ?: return
        dao.upsertSet(s.copy(rir = rir))
        if (s.done) applySuggestion(s.copy(rir = rir))
    }

    /** Satz abhaken. Gibt die Pausenzeit zurück (oder null beim Zurücknehmen). */
    suspend fun setDone(setId: String, done: Boolean): Int? = db.withTransaction {
        val s = dao.set(setId) ?: return@withTransaction null
        val updated = s.copy(done = done, doneAt = if (done) now() else null)
        dao.upsertSet(updated)
        val se = dao.sessionExercise(s.sessionExerciseId) ?: return@withTransaction null
        if (done) {
            applySuggestion(updated)
            se.restSec
        } else null
    }

    /** Vorschlag für den nächsten offenen, nicht selbst geänderten Satz (SPEC 9.3). */
    private suspend fun applySuggestion(done: SetEntity) {
        if (done.isWarmup) return
        if (!settings.current().on(Feature.SUGGESTIONS)) return
        val se = dao.sessionExercise(done.sessionExerciseId) ?: return
        if (se.isTest) return
        val next = dao.setsOf(se.id).firstOrNull { it.idx > done.idx && !it.done && !it.isWarmup } ?: return
        if (next.userEdited) return
        val step = TrainingMath.stepFor(catalog.get(se.exerciseId)?.equipment)
        val t = TrainingMath.suggestNextSet(SetPerf(done.reps, done.weightKg, done.rir), se.repMin, se.repMax, step)
        val raw = if (next.rawUnit == "LBS") Units.kgToLb(t.kg) else t.kg
        dao.upsertSet(next.copy(reps = t.reps, weightKg = t.kg, rawValue = raw))
    }

    suspend fun setExerciseUnit(sessionExerciseId: String, unit: String) = db.withTransaction {
        val se = dao.sessionExercise(sessionExerciseId) ?: return@withTransaction
        dao.upsertSessionExercise(se.copy(inputUnit = unit))
        dao.upsertSets(dao.setsOf(se.id).map { it.copy(rawUnit = unit, rawValue = if (unit == "LBS") Units.kgToLb(it.weightKg) else it.weightKg) })
        se.planExerciseId?.let { pid -> updatePlanExercise(pid) { it.copy(inputUnit = unit) } }
    }

    suspend fun setExerciseRest(sessionExerciseId: String, sec: Int) {
        val se = dao.sessionExercise(sessionExerciseId) ?: return
        dao.upsertSessionExercise(se.copy(restSec = sec))
        se.planExerciseId?.let { pid -> updatePlanExercise(pid) { it.copy(restSec = sec) } }
    }

    suspend fun setExerciseRepRange(sessionExerciseId: String, min: Int, max: Int) {
        val se = dao.sessionExercise(sessionExerciseId) ?: return
        val lo = minOf(min, max).coerceAtLeast(1)
        val hi = maxOf(min, max)
        dao.upsertSessionExercise(se.copy(repMin = lo, repMax = hi))
        se.planExerciseId?.let { pid -> updatePlanExercise(pid) { it.copy(repMin = lo, repMax = hi) } }
    }

    suspend fun pause(sessionId: String) {
        val s = dao.sessionOnce(sessionId) ?: return
        if (s.status != SessionStatus.RUNNING) return
        val t = now()
        dao.upsertSession(s.copy(status = SessionStatus.PAUSED, activeMillis = s.elapsed(t), resumedAt = null, updatedAt = t))
    }

    suspend fun resume(sessionId: String) {
        val s = dao.sessionOnce(sessionId) ?: return
        if (s.status != SessionStatus.PAUSED) return
        val t = now()
        dao.upsertSession(s.copy(status = SessionStatus.RUNNING, resumedAt = t, updatedAt = t))
    }

    suspend fun finish(sessionId: String) {
        val s = dao.sessionOnce(sessionId) ?: return
        val t = now()
        dao.upsertSession(s.copy(status = SessionStatus.FINISHED, activeMillis = s.elapsed(t), resumedAt = null, endedAt = t, updatedAt = t))
    }

    suspend fun discard(sessionId: String) = db.withTransaction {
        dao.deleteSetsOfSession(sessionId)
        dao.deleteSessionExercisesOf(sessionId)
        dao.deleteSession(sessionId)
    }

    // ======================= Auswertung =======================

    suspend fun sessionStats(sessionId: String): SessionStats {
        val s = dao.sessionOnce(sessionId) ?: return SessionStats(0, 0, 0.0, 0, emptyList())
        val exercises = dao.sessionExercisesOnce(sessionId)
        val sets = dao.setsForSessionOnce(sessionId)
        val results = exercises.map { se ->
            val own = sets.filter { it.sessionExerciseId == se.id && !it.isWarmup }
            ExerciseResult(
                exerciseId = se.exerciseId, isTest = se.isTest,
                doneSets = own.filter { it.done }.map { SetPerf(it.reps, it.weightKg, it.rir) },
                plannedSets = own.size,
            )
        }
        val history = exercises.associate { se ->
            se.exerciseId to dao.historySets(se.exerciseId, sessionId)
                .filter { it.startedAt < s.startedAt }
                .groupBy { it.sessionId }.values.map { g -> g.map { SetPerf(it.reps, it.weightKg, it.rir) } }
        }
        return Stats.session(results, s.elapsed(now()), history)
    }

    data class CycleStats(val sessions: List<SessionEntity>, val perSession: List<SessionStats>, val total: SessionStats, val previousVolume: Double?)

    suspend fun cycleStats(cycleId: String): CycleStats {
        val c = dao.cycle(cycleId)
        val sessions = dao.finishedSessionsForCycle(cycleId)
        val per = sessions.map { sessionStats(it.id) }
        val total = SessionStats(
            setsDone = per.sumOf { it.setsDone }, setsPlanned = per.sumOf { it.setsPlanned },
            volumeKg = per.sumOf { it.volumeKg }, durationMs = per.sumOf { it.durationMs },
            records = per.flatMap { it.records },
        )
        val prev = c?.let { dao.cycleByNumber(it.studioId, it.number - 1) }?.let { pc ->
            dao.finishedSessionsForCycle(pc.id).sumOf { sessionStats(it.id).volumeKg }
        }
        return CycleStats(sessions, per, total, prev)
    }

    // ======================= Notizen / eigene Übungen =======================

    suspend fun note(studioId: String, exerciseId: String): String = dao.note(studioId, exerciseId)?.note.orEmpty()

    suspend fun saveNote(studioId: String, exerciseId: String, text: String) =
        dao.upsertNote(ExerciseNoteEntity(studioId, exerciseId, text, now()))

    suspend fun createCustomExercise(nameDe: String, nameEn: String, equipment: String?, primary: List<String>, secondary: List<String>, instructions: String): String {
        val id = "custom_" + newId()
        dao.upsertCustomExercise(
            CustomExerciseEntity(
                id = id, nameDe = nameDe, nameEn = nameEn.ifBlank { nameDe }, equipment = equipment,
                primaryMuscles = primary.joinToString(","), secondaryMuscles = secondary.joinToString(","),
                mechanic = null, instructions = instructions, updatedAt = now(),
            )
        )
        return id
    }
}
