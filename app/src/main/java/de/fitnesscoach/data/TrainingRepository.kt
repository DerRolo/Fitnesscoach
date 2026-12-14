package de.fitnesscoach.data

import androidx.room.withTransaction
import de.fitnesscoach.core.settings.Feature
import de.fitnesscoach.core.settings.SettingsRepository
import de.fitnesscoach.core.util.Units
import de.fitnesscoach.core.util.newId
import de.fitnesscoach.core.util.now
import de.fitnesscoach.data.db.AppDatabase
import de.fitnesscoach.data.db.BodyweightEntity
import de.fitnesscoach.data.db.CustomExerciseEntity
import de.fitnesscoach.data.db.DELOAD_STAGE
import de.fitnesscoach.data.db.GoalEntity
import de.fitnesscoach.data.db.MeasurementEntity
import de.fitnesscoach.data.db.CycleEntity
import de.fitnesscoach.data.db.DeviceScaleEntity
import de.fitnesscoach.data.db.ExerciseNoteEntity
import de.fitnesscoach.data.db.FavoriteEntity
import de.fitnesscoach.data.db.PlanEntity
import de.fitnesscoach.data.db.PlanExerciseEntity
import de.fitnesscoach.data.db.SessionEntity
import de.fitnesscoach.data.db.SessionExerciseEntity
import de.fitnesscoach.data.db.SessionStatus
import de.fitnesscoach.data.db.SetEntity
import de.fitnesscoach.data.db.StudioEntity
import de.fitnesscoach.data.exercisedb.ExerciseCatalog
import de.fitnesscoach.domain.DeviceScale
import de.fitnesscoach.domain.WeightGrid
import de.fitnesscoach.domain.ExerciseResult
import de.fitnesscoach.domain.GenItem
import de.fitnesscoach.domain.Goal
import de.fitnesscoach.domain.SessionStats
import de.fitnesscoach.domain.SetPerf
import de.fitnesscoach.domain.Stats
import de.fitnesscoach.domain.TrainingConfig
import de.fitnesscoach.domain.TrainingMath
import java.util.concurrent.TimeUnit
import kotlin.math.min

/** Wiedereinstieg für ein neues Training. */
data class Comeback(val stage: Int, val factor: Double, val daysOff: Int)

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

    suspend fun updateStudio(id: String, transform: (StudioEntity) -> StudioEntity) {
        val s = dao.studio(id) ?: return
        dao.upsertStudio(transform(s).copy(updatedAt = now()))
    }

    suspend fun renameStudio(id: String, name: String) = updateStudio(id) { it.copy(name = name) }
    suspend fun setTrainingsPerWeek(id: String, n: Int) = updateStudio(id) { it.copy(trainingsPerWeek = n.coerceIn(0, 14)) }

    /** Studio inkl. Pläne, Plan-Übungen, Notizen und Gerätestufen kopieren. */
    suspend fun copyStudio(id: String, newName: String): String = db.withTransaction {
        val src = dao.studio(id) ?: return@withTransaction id
        val t = now()
        val newStudio = newId()
        dao.upsertStudio(src.copy(id = newStudio, name = newName, sortOrder = dao.studiosOnce().size, createdAt = t, updatedAt = t))
        for (p in dao.plansOnce(id)) copyPlanInternal(p, newStudio, p.name)
        dao.allDeviceScales().filter { it.studioId == id }.forEach { dao.upsertDeviceScale(it.copy(studioId = newStudio, updatedAt = t)) }
        ensureCycle(newStudio)
        newStudio
    }

    suspend fun archiveStudio(id: String) {
        updateStudio(id) { it.copy(archived = true) }
        settings.setActiveStudio(dao.studiosOnce().firstOrNull()?.id)
    }

    /** Studio endgültig löschen: Pläne, Zyklen, Trainings (mit Sätzen), Notizen, Geräte-Stufen. Übungen, Gewicht, Ziele bleiben. */
    suspend fun deleteStudio(id: String) {
        db.withTransaction {
            dao.deleteSetsOfStudio(id)
            dao.deleteSessionExercisesOfStudio(id)
            dao.deleteSessionsOfStudio(id)
            dao.deletePlanExercisesOfStudio(id)
            dao.deletePlansOfStudio(id)
            dao.deleteCyclesOfStudio(id)
            dao.deleteNotesOfStudio(id)
            dao.deleteDeviceScalesOfStudio(id)
            dao.deleteStudio(id)
        }
        if (settings.current().activeStudioId == id) settings.setActiveStudio(dao.studiosOnce().firstOrNull()?.id)
    }

    suspend fun restoreStudio(id: String) {
        val order = dao.studiosOnce().size
        updateStudio(id) { it.copy(archived = false, sortOrder = order) }
        ensureCycle(id)
        settings.setActiveStudio(id)
    }

    // ======================= Plan =======================

    suspend fun createPlan(studioId: String, name: String, goal: Goal = Goal.HYPERTROPHY): String {
        val t = now()
        val id = newId()
        dao.upsertPlan(PlanEntity(id = id, studioId = studioId, name = name, sortOrder = dao.plansOnce(studioId).size, goal = goal.name, createdAt = t, updatedAt = t))
        return id
    }

    /** Plan aus dem Generator anlegen. */
    suspend fun createPlanFrom(studioId: String, name: String, goal: Goal, items: List<GenItem>, equipment: Set<String>? = null): String = db.withTransaction {
        val planId = createPlan(studioId, name, goal)
        if (equipment != null) setPlanEquipment(planId, equipment)
        items.forEachIndexed { i, g ->
            dao.upsertPlanExercise(
                PlanExerciseEntity(
                    id = newId(), planId = planId, exerciseId = g.exerciseId, sortOrder = i, sets = g.sets,
                    repMin = g.repMin, repMax = g.repMax, restSec = g.restSec, updatedAt = now(),
                )
            )
        }
        planId
    }

    suspend fun renamePlan(id: String, name: String) {
        val p = dao.plan(id) ?: return
        dao.upsertPlan(p.copy(name = name, updatedAt = now()))
    }

    suspend fun setPlanGoal(id: String, goal: Goal) {
        val p = dao.plan(id) ?: return
        dao.upsertPlan(p.copy(goal = goal.name, updatedAt = now()))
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
            // Gerätestufen gelten nur im eigenen Studio → in anderem Studio auf kg zurück
            val unit = if (targetStudioId != p.studioId && pe.inputUnit == "LEVEL") "KG" else pe.inputUnit
            dao.upsertPlanExercise(pe.copy(id = newId(), planId = newPlan, inputUnit = unit, updatedAt = t))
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

    /**
     * Plan endgültig löschen: Plan-Übungen weg, der Plan bleibt nur als Lösch-Markierung (für den Sync).
     * Abgeschlossene Trainings bleiben in der Historie (mit Planname).
     */
    suspend fun deletePlan(id: String) = db.withTransaction {
        val p = dao.plan(id) ?: return@withTransaction
        dao.deletePlanExercisesOfPlan(id)
        dao.upsertPlan(p.copy(archived = true, deleted = true, updatedAt = now()))
    }

    /** Plan aus dem Archiv zurückholen – ans Ende des Studios; ist das Studio archiviert, kommt es mit zurück. */
    suspend fun restorePlan(id: String) {
        val p = dao.plan(id) ?: return
        dao.studio(p.studioId)?.takeIf { it.archived }?.let { restoreStudio(it.id) }
        dao.upsertPlan(p.copy(archived = false, sortOrder = dao.plansOnce(p.studioId).size, updatedAt = now()))
        settings.setActiveStudio(p.studioId)
    }

    // ======================= Ausrüstung (SPEC 4.1) =======================

    /** Ausrüstung eines Plans: eigene Auswahl, sonst die des Studios. Leer = alles. */
    suspend fun planEquipment(planId: String): Set<String> {
        val p = dao.plan(planId) ?: return emptySet()
        return parseEquipment(p.equipment).ifEmpty { studioEquipment(p.studioId) }
    }

    suspend fun studioEquipment(studioId: String): Set<String> = parseEquipment(dao.studio(studioId)?.equipment.orEmpty())

    /** Eigene Ausrüstung für einen Plan; gleich wie Studio oder leer → wieder „wie Studio“. */
    suspend fun setPlanEquipment(planId: String, eq: Set<String>) {
        val p = dao.plan(planId) ?: return
        val studio = studioEquipment(p.studioId)
        val value = if (eq.isEmpty() || eq == studio || eq.size == de.fitnesscoach.data.exercisedb.ExerciseCatalog.EQUIPMENT.size && studio.isEmpty()) "" else eq.sorted().joinToString(",")
        dao.upsertPlan(p.copy(equipment = value, updatedAt = now()))
    }

    /** Gerät zur Studio-Ausrüstung (und ggf. zur eigenen Plan-Ausrüstung) hinzufügen. */
    suspend fun addEquipment(studioId: String, planId: String?, equipment: String) {
        val st = studioEquipment(studioId)
        if (st.isNotEmpty() && equipment !in st) updateStudio(studioId) { it.copy(equipment = (st + equipment).sorted().joinToString(",")) }
        planId?.let { dao.plan(it) }?.let { p ->
            val own = parseEquipment(p.equipment)
            if (own.isNotEmpty() && equipment !in own) dao.upsertPlan(p.copy(equipment = (own + equipment).sorted().joinToString(","), updatedAt = now()))
        }
    }

    suspend fun reorderPlans(ids: List<String>) = db.withTransaction {
        ids.forEachIndexed { i, id -> dao.plan(id)?.let { dao.upsertPlan(it.copy(sortOrder = i, updatedAt = now())) } }
    }

    // ======================= Plan-Übungen =======================

    private suspend fun goalOf(planId: String): Goal =
        dao.plan(planId)?.goal?.let { runCatching { Goal.valueOf(it) }.getOrNull() } ?: Goal.HYPERTROPHY

    private fun defaultsFor(exerciseId: String, goal: Goal): Triple<Int, Int, Int> {
        val ex = catalog.get(exerciseId)
        val (rMin, rMax) = TrainingMath.repRange(goal)
        val rest = TrainingMath.defaultRest(goal, ex?.mechanic, ex?.equipment, ex?.category, ex?.primary.orEmpty())
        return Triple(rMin, rMax, rest)
    }

    suspend fun addExerciseToPlan(planId: String, exerciseId: String): PlanExerciseEntity {
        val (rMin, rMax, rest) = defaultsFor(exerciseId, goalOf(planId))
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
        val pe = dao.planExercise(id) ?: return
        val (rMin, rMax, rest) = defaultsFor(newExerciseId, goalOf(pe.planId))
        updatePlanExercise(id) { it.copy(exerciseId = newExerciseId, repMin = rMin, repMax = rMax, restSec = rest, inputUnit = "KG", weightHint = "") }
    }

    // ======================= Trainingswoche =======================

    /** Zyklus-Schlüssel: bei gemeinsamer Trainingswoche ein Zyklus für alle Studios ([ALL_STUDIOS]). */
    suspend fun cycleKey(studioId: String): String =
        if (settings.current().on(Feature.SHARED_WEEK)) ALL_STUDIOS else studioId

    suspend fun ensureCycle(studioId: String): CycleEntity {
        dao.currentCycleOnce(studioId)?.let { return it }
        val last = dao.lastCycle(studioId)
        val c = CycleEntity(id = newId(), studioId = studioId, number = (last?.number ?: 0) + 1, startedAt = now())
        dao.upsertCycle(c)
        return c
    }

    suspend fun endCycle(studioId: String): CycleEntity? = db.withTransaction {
        val c = dao.currentCycleOnce(studioId) ?: return@withTransaction null
        val ended = c.copy(endedAt = now())
        dao.upsertCycle(ended)
        dao.upsertCycle(CycleEntity(id = newId(), studioId = studioId, number = c.number + 1, startedAt = now()))
        ended
    }

    // ======================= Wiedereinstieg =======================

    /** Tage seit dem letzten abgeschlossenen Training (null = noch nie trainiert). */
    suspend fun daysSinceLastTraining(): Int? {
        val last = dao.lastFinishedAt() ?: return null
        return TimeUnit.MILLISECONDS.toDays(now() - last).toInt()
    }

    // ======================= Training =======================

    suspend fun startSession(planId: String, comeback: Comeback? = null): String = db.withTransaction {
        dao.activeSessionOnce()?.let { return@withTransaction it.id }
        val plan = dao.plan(planId) ?: error("Plan fehlt")
        val cycle = ensureCycle(cycleKey(plan.studioId))
        val t = now()
        val sessionId = newId()
        val session = SessionEntity(
            id = sessionId, studioId = plan.studioId, planId = plan.id, planName = plan.name, cycleId = cycle.id,
            status = SessionStatus.RUNNING, startedAt = t, resumedAt = t, updatedAt = t,
            comeback = comeback?.stage ?: 0, comebackFactor = comeback?.factor ?: 1.0,
        )
        dao.upsertSession(session)
        dao.planExercisesOnce(planId).forEachIndexed { i, pe -> addSessionExerciseInternal(session, pe, i, comeback) }
        sessionId
    }

    private suspend fun addSessionExerciseInternal(session: SessionEntity, pe: PlanExerciseEntity, order: Int, comeback: Comeback? = null): String {
        val isTest = dao.doneSetCount(pe.exerciseId) == 0
        val se = SessionExerciseEntity(
            id = newId(), sessionId = session.id, exerciseId = pe.exerciseId, planExerciseId = pe.id,
            sortOrder = order, restSec = pe.restSec, repMin = pe.repMin, repMax = pe.repMax,
            inputUnit = pe.inputUnit, isTest = isTest, weightHint = pe.weightHint,
        )
        dao.upsertSessionExercise(se)
        val sets = when {
            comeback == null -> pe.sets
            comeback.stage == DELOAD_STAGE -> TrainingMath.deloadSets(pe.sets) // leichte Woche: weniger Sätze
            else -> TrainingMath.comebackSets(pe.sets, comeback.daysOff, comeback.stage)
        }
        dao.upsertSets(prefillSets(session.studioId, se, sets, pe.warmupSets, isTest, comeback?.factor ?: 1.0))
        return se.id
    }

    private suspend fun stepFor(studioId: String, exerciseId: String): Double = gridFor(studioId, exerciseId).step

    /** Studio-Standard-Schritt für die Ausrüstung dieser Übung. */
    suspend fun studioStepFor(studioId: String, exerciseId: String): Double =
        TrainingMath.stepFor(catalog.get(exerciseId)?.equipment, dao.studio(studioId)?.steps.orEmpty())

    /** Einstellbare Gewichte des Geräts (Bereich, Schrittweite, ggf. Stufen) – Vorschläge werden darauf gerundet. */
    suspend fun gridFor(studioId: String, exerciseId: String): WeightGrid {
        val d = dao.deviceScale(studioId, exerciseId)
        val step = d?.weightStepKg?.takeIf { it > 0 } ?: studioStepFor(studioId, exerciseId)
        val levelKgs = if (d?.usesLevels == true) {
            val table = DeviceScale.parse(d.levels)
            val maxLevel = maxOf(table.keys.maxOrNull() ?: 0, 30)
            (0..maxLevel).map { DeviceScale.kgFor(it.toDouble(), d.startKg, d.stepKg, table) }.filter { it >= 0 }.distinct().sorted()
        } else emptyList()
        return WeightGrid(step, d?.minKg, d?.maxKg, levelKgs)
    }

    /** Vorbelegung (SPEC 5.2): nie leere Felder. Testsätze: keine Vorschläge. */
    private suspend fun prefillSets(studioId: String, se: SessionExerciseEntity, sets: Int, warmups: Int, isTest: Boolean, factor: Double): List<SetEntity> {
        val progression = settings.current().on(Feature.SUGGESTIONS)
        fun List<SetEntity>.perf() = filter { it.done && !it.isWarmup }.map { SetPerf(it.reps, it.weightKg, it.rir) }
        suspend fun nth(normalOnly: Boolean, offset: Int): List<SetPerf> {
            val n = if (normalOnly) 1 else 0
            return (se.planExerciseId?.let { dao.setsForPlanExerciseNth(it, n, offset) }.orEmpty())
                .ifEmpty { dao.setsForExerciseNth(se.exerciseId, n, offset) }.perf()
        }
        val grid = gridFor(studioId, se.exerciseId)
        val step = grid.step
        val lastAny = nth(false, 0)
        val lastStage = dao.lastSessionWithExercise(se.exerciseId)?.comeback ?: 0
        val lastWasComeback = lastStage > 0 && lastStage != DELOAD_STAGE
        var targets = if (isTest) TrainingMath.nextSession(emptyList(), sets, se.repMin, se.repMax, step, false)
        else if (lastStage == DELOAD_STAGE) {
            // nach der leichten Woche: dort weitermachen, wo das normale Training aufgehört hat (ohne Steigerung)
            TrainingMath.nextSession(nth(true, 0).ifEmpty { lastAny }, sets, se.repMin, se.repMax, step, false)
        }
        else if (lastWasComeback) {
            // nach dem Wiedereinstieg: aus normalem Training, höchstens Geschafftes + 1 Schritt (SPEC 9.6)
            val normal = nth(true, 0)
            val base = TrainingMath.nextSession(normal.ifEmpty { lastAny }, sets, se.repMin, se.repMax, step, progression)
            val cap = (lastAny.maxOfOrNull { it.kg } ?: 0.0) + step
            base.map { it.copy(kg = min(it.kg, cap)) }
        } else TrainingMath.nextSession(lastAny, sets, se.repMin, se.repMax, step, progression, nth(false, 1))
        if (factor < 0.999) targets = targets.map { it.copy(kg = TrainingMath.roundTo(it.kg * factor, step)) }
        targets = targets.map { if (it.kg > 0) it.copy(kg = grid.snap(it.kg)) else it }
        val scale = scaleFor(studioId, se.exerciseId)
        val out = mutableListOf<SetEntity>()
        val firstKg = targets.firstOrNull()?.kg ?: 0.0
        repeat(warmups) { i ->
            val kg = grid.snap(TrainingMath.roundTo(firstKg * (0.5 + 0.2 * i), step))
            out += newSet(se, out.size, reps = 10, kg = kg, warmup = true, scale = scale)
        }
        targets.forEach { tg -> out += newSet(se, out.size, tg.reps, tg.kg, warmup = false, scale = scale) }
        return out
    }

    // ---------- Einheiten (kg / lbs / Gerätestufe) ----------

    data class Scale(val startKg: Double, val stepKg: Double, val table: Map<Int, Double>)

    suspend fun scaleFor(studioId: String, exerciseId: String): Scale =
        dao.deviceScale(studioId, exerciseId)?.let { Scale(it.startKg, it.stepKg, DeviceScale.parse(it.levels)) } ?: Scale(0.0, 5.0, emptyMap())

    private fun rawFor(kg: Double, unit: String, scale: Scale): Double = when (unit) {
        "LBS" -> Units.kgToLb(kg)
        "LEVEL" -> DeviceScale.levelFor(kg, scale.startKg, scale.stepKg, scale.table).toDouble()
        else -> kg
    }

    private fun kgFor(raw: Double, unit: String, scale: Scale): Double = when (unit) {
        "LBS" -> Units.lbToKg(raw)
        "LEVEL" -> DeviceScale.kgFor(raw, scale.startKg, scale.stepKg, scale.table)
        else -> raw
    }

    private fun newSet(se: SessionExerciseEntity, idx: Int, reps: Int, kg: Double, warmup: Boolean, scale: Scale): SetEntity {
        val raw = rawFor(kg, se.inputUnit, scale)
        val realKg = if (se.inputUnit == "LEVEL") kgFor(raw, "LEVEL", scale) else kg
        return SetEntity(
            id = newId(), sessionExerciseId = se.id, idx = idx, isWarmup = warmup,
            reps = reps, weightKg = realKg, rawValue = raw, rawUnit = se.inputUnit,
        )
    }

    suspend fun saveDeviceScale(studioId: String, exerciseId: String, startKg: Double, stepKg: Double, table: Map<Int, Double>) {
        val old = dao.deviceScale(studioId, exerciseId)
        dao.upsertDeviceScale(
            (old ?: DeviceScaleEntity(studioId, exerciseId, startKg, stepKg, "", now()))
                .copy(startKg = startKg, stepKg = stepKg, levels = DeviceScale.format(table), usesLevels = true, updatedAt = now())
        )
    }

    /** Gerät-Einstellungen für den Dialog „Gerät“ (mit Studio-Standard als Vorgabe). */
    data class DeviceSetup(
        val minKg: Double?, val maxKg: Double?, val stepKg: Double, val usesLevels: Boolean,
        val levelStartKg: Double, val levelStepKg: Double, val table: Map<Int, Double>, val studioStep: Double, val equipment: String?,
    )

    suspend fun deviceSetup(studioId: String, exerciseId: String): DeviceSetup {
        val d = dao.deviceScale(studioId, exerciseId)
        val studioStep = studioStepFor(studioId, exerciseId)
        return DeviceSetup(
            minKg = d?.minKg, maxKg = d?.maxKg, stepKg = d?.weightStepKg?.takeIf { it > 0 } ?: studioStep,
            usesLevels = d?.usesLevels == true, levelStartKg = d?.startKg ?: 0.0, levelStepKg = d?.stepKg ?: 5.0,
            table = d?.let { DeviceScale.parse(it.levels) }.orEmpty(), studioStep = studioStep, equipment = catalog.get(exerciseId)?.equipment,
        )
    }

    /**
     * Gerät speichern. [asStudioDefault] = Schrittweite gilt für die ganze Ausrüstungsart im Studio.
     * Offene, nicht selbst geänderte Sätze der laufenden Übung werden auf das Raster gerundet.
     */
    suspend fun saveDeviceSetup(studioId: String, exerciseId: String, sessionExerciseId: String?, setup: DeviceSetup, asStudioDefault: Boolean) {
        val ownStep = if (asStudioDefault) null else setup.stepKg.takeIf { it > 0 && it != setup.studioStep }
        dao.upsertDeviceScale(
            DeviceScaleEntity(
                studioId, exerciseId, setup.levelStartKg, setup.levelStepKg, DeviceScale.format(setup.table), now(),
                minKg = setup.minKg, maxKg = setup.maxKg, weightStepKg = ownStep, usesLevels = setup.usesLevels,
            )
        )
        if (asStudioDefault && setup.stepKg > 0) {
            val eq = setup.equipment ?: "other"
            updateStudio(studioId) { st -> st.copy(steps = TrainingMath.formatSteps(TrainingMath.parseSteps(st.steps) + (eq to setup.stepKg))) }
        }
        val seId = sessionExerciseId ?: return
        val se = dao.sessionExercise(seId) ?: return
        val unit = when {
            setup.usesLevels -> "LEVEL"
            se.inputUnit == "LEVEL" -> "KG"
            else -> se.inputUnit
        }
        if (unit != se.inputUnit) setExerciseUnit(seId, unit)
        val grid = gridFor(studioId, exerciseId)
        val scale = scaleFor(studioId, exerciseId)
        dao.upsertSets(dao.setsOf(seId).filter { !it.done && !it.userEdited && it.weightKg > 0 }.map { st ->
            val kg = grid.snap(st.weightKg)
            val raw = rawFor(kg, st.rawUnit, scale)
            st.copy(weightKg = if (st.rawUnit == "LEVEL") kgFor(raw, "LEVEL", scale) else kg, rawValue = raw)
        })
        recalcLevels(seId)
    }

    // ---------- Übungen im Training ----------

    suspend fun addExerciseToSession(sessionId: String, exerciseId: String) {
        db.withTransaction {
            val s = dao.sessionOnce(sessionId) ?: return@withTransaction
            val pe = addExerciseToPlan(s.planId, exerciseId)
            addSessionExerciseInternal(s, pe, dao.sessionExercisesOnce(sessionId).size)
        }
    }

    suspend fun replaceSessionExercise(sessionExerciseId: String, newExerciseId: String) {
        db.withTransaction {
            val se = dao.sessionExercise(sessionExerciseId) ?: return@withTransaction
            val s = dao.sessionOnce(se.sessionId) ?: return@withTransaction
            val (rMin, rMax, rest) = defaultsFor(newExerciseId, goalOf(s.planId))
            se.planExerciseId?.let { replacePlanExercise(it, newExerciseId) }
            val updated = se.copy(
                exerciseId = newExerciseId, repMin = rMin, repMax = rMax, restSec = rest, inputUnit = "KG", weightHint = "",
                isTest = dao.doneSetCount(newExerciseId) == 0,
            )
            dao.upsertSessionExercise(updated)
            val count = dao.setsOf(se.id).count { !it.isWarmup }.coerceAtLeast(1)
            dao.deleteSetsOf(se.id)
            dao.upsertSets(prefillSets(s.studioId, updated, count, 0, updated.isTest, s.comebackFactor))
        }
    }

    data class RemovedSessionExercise(val se: SessionExerciseEntity, val sets: List<SetEntity>, val pe: PlanExerciseEntity?)

    /** Entfernt die Übung aus Training und Plan; Rückgabe für „Rückgängig“. */
    suspend fun removeSessionExercise(sessionExerciseId: String): RemovedSessionExercise? = db.withTransaction {
        val se = dao.sessionExercise(sessionExerciseId) ?: return@withTransaction null
        val sets = dao.setsOf(se.id)
        val session = dao.sessionOnce(se.sessionId)
        // im abgeschlossenen Training (Historie bearbeiten) den Plan nicht verändern
        val touchPlan = session?.status != SessionStatus.FINISHED
        val pe = if (touchPlan) se.planExerciseId?.let { dao.planExercise(it) } else null
        dao.deleteSetsOf(se.id)
        dao.deleteSessionExercise(se.id)
        if (pe != null) dao.deletePlanExercise(pe.id)
        RemovedSessionExercise(se, sets, pe)
    }

    suspend fun restoreSessionExercise(r: RemovedSessionExercise) = db.withTransaction {
        r.pe?.let { dao.upsertPlanExercise(it) }
        dao.upsertSessionExercise(r.se)
        dao.upsertSets(r.sets)
    }

    private suspend fun planTouchable(se: SessionExerciseEntity): Boolean =
        dao.sessionOnce(se.sessionId)?.status != SessionStatus.FINISHED

    suspend fun reorderSessionExercises(ids: List<String>) = db.withTransaction {
        val planIds = mutableListOf<String>()
        var touch = true
        ids.forEachIndexed { i, id ->
            dao.sessionExercise(id)?.let { se ->
                dao.upsertSessionExercise(se.copy(sortOrder = i))
                touch = planTouchable(se)
                se.planExerciseId?.let { planIds += it }
            }
        }
        if (touch) reorderPlanExercises(planIds)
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
        val s = dao.sessionOnce(se.sessionId) ?: return@withTransaction
        val sets = dao.setsOf(se.id)
        val firstWork = sets.firstOrNull { !it.isWarmup }
        val grid = gridFor(s.studioId, se.exerciseId)
        val kg = grid.snap(TrainingMath.roundTo((firstWork?.weightKg ?: 0.0) * 0.5, grid.step))
        dao.upsertSets(sets.map { it.copy(idx = it.idx + 1) })
        dao.upsertSet(newSet(se, 0, 10, kg, warmup = true, scale = scaleFor(s.studioId, se.exerciseId)))
        syncPlanSetCount(se)
    }

    suspend fun removeLastSet(sessionExerciseId: String) = db.withTransaction {
        val se = dao.sessionExercise(sessionExerciseId) ?: return@withTransaction
        val sets = dao.setsOf(se.id)
        if (sets.size <= 1) return@withTransaction
        val last = sets.lastOrNull { !it.done } ?: sets.last()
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
        if (!planTouchable(se)) return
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
        val se = dao.sessionExercise(s.sessionExerciseId) ?: return
        val session = dao.sessionOnce(se.sessionId) ?: return
        val kg = kgFor(raw, unit, scaleFor(session.studioId, se.exerciseId))
        dao.upsertSet(s.copy(rawValue = raw, rawUnit = unit, weightKg = kg.coerceAtLeast(0.0), userEdited = true))
    }

    suspend fun updateSetRir(setId: String, rir: Int?) {
        val s = dao.set(setId) ?: return
        dao.upsertSet(s.copy(rir = rir))
        if (s.done) applySuggestion(s.copy(rir = rir))
    }

    /** Satz abhaken. Gibt die Pausenzeit zurück (oder null beim Zurücknehmen / im abgeschlossenen Training). */
    suspend fun setDone(setId: String, done: Boolean): Int? = db.withTransaction {
        val s = dao.set(setId) ?: return@withTransaction null
        val updated = s.copy(done = done, doneAt = if (done) (s.doneAt ?: now()) else null)
        dao.upsertSet(updated)
        val se = dao.sessionExercise(s.sessionExerciseId) ?: return@withTransaction null
        val running = dao.sessionOnce(se.sessionId)?.status == SessionStatus.RUNNING
        if (done && running) {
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
        val session = dao.sessionOnce(se.sessionId) ?: return
        val next = dao.setsOf(se.id).firstOrNull { it.idx > done.idx && !it.done && !it.isWarmup } ?: return
        if (next.userEdited) return
        val grid = gridFor(session.studioId, se.exerciseId)
        val t0 = TrainingMath.suggestNextSet(SetPerf(done.reps, done.weightKg, done.rir), se.repMin, se.repMax, grid.step)
        val t = if (t0.kg > 0) t0.copy(kg = grid.snap(t0.kg)) else t0
        val scale = scaleFor(session.studioId, se.exerciseId)
        val raw = rawFor(t.kg, next.rawUnit, scale)
        dao.upsertSet(next.copy(reps = t.reps, weightKg = if (next.rawUnit == "LEVEL") kgFor(raw, "LEVEL", scale) else t.kg, rawValue = raw))
    }

    suspend fun setExerciseUnit(sessionExerciseId: String, unit: String) = db.withTransaction {
        val se = dao.sessionExercise(sessionExerciseId) ?: return@withTransaction
        val s = dao.sessionOnce(se.sessionId) ?: return@withTransaction
        val scale = scaleFor(s.studioId, se.exerciseId)
        dao.upsertSessionExercise(se.copy(inputUnit = unit))
        dao.upsertSets(dao.setsOf(se.id).map { st ->
            val raw = rawFor(st.weightKg, unit, scale)
            st.copy(rawUnit = unit, rawValue = raw, weightKg = if (unit == "LEVEL") kgFor(raw, unit, scale) else st.weightKg)
        })
        if (planTouchable(se)) se.planExerciseId?.let { pid -> updatePlanExercise(pid) { it.copy(inputUnit = unit) } }
    }

    /** Nach Änderung der Stufentabelle alle Stufen-Sätze des laufenden Trainings neu umrechnen. */
    suspend fun recalcLevels(sessionExerciseId: String) = db.withTransaction {
        val se = dao.sessionExercise(sessionExerciseId) ?: return@withTransaction
        val s = dao.sessionOnce(se.sessionId) ?: return@withTransaction
        val scale = scaleFor(s.studioId, se.exerciseId)
        dao.upsertSets(dao.setsOf(se.id).filter { it.rawUnit == "LEVEL" }.map { it.copy(weightKg = kgFor(it.rawValue, "LEVEL", scale)) })
    }

    suspend fun setWeightHint(sessionExerciseId: String, hint: String) {
        val se = dao.sessionExercise(sessionExerciseId) ?: return
        dao.upsertSessionExercise(se.copy(weightHint = hint))
        if (planTouchable(se)) se.planExerciseId?.let { pid -> updatePlanExercise(pid) { it.copy(weightHint = hint) } }
    }

    suspend fun setExerciseRest(sessionExerciseId: String, sec: Int) {
        val se = dao.sessionExercise(sessionExerciseId) ?: return
        dao.upsertSessionExercise(se.copy(restSec = sec))
        if (planTouchable(se)) se.planExerciseId?.let { pid -> updatePlanExercise(pid) { it.copy(restSec = sec) } }
    }

    suspend fun setExerciseRepRange(sessionExerciseId: String, min: Int, max: Int) {
        val se = dao.sessionExercise(sessionExerciseId) ?: return
        val lo = minOf(min, max).coerceAtLeast(1)
        val hi = maxOf(min, max)
        dao.upsertSessionExercise(se.copy(repMin = lo, repMax = hi))
        if (planTouchable(se)) se.planExerciseId?.let { pid -> updatePlanExercise(pid) { it.copy(repMin = lo, repMax = hi) } }
    }

    suspend fun pause(sessionId: String) {
        val s = dao.sessionOnce(sessionId) ?: return
        if (s.status != SessionStatus.RUNNING) return
        val t = now()
        dao.upsertSession(s.copy(status = SessionStatus.PAUSED, activeMillis = s.elapsed(t), resumedAt = null, updatedAt = t))
    }

    /** Training verlassen ohne Pause (Zurück, App zu) → nach 2 h ohne Satz rückwirkend ab letzter Aktivität pausieren. */
    suspend fun pauseIfIdle(maxIdleMs: Long = 2 * 60 * 60 * 1000L) {
        val s = dao.activeSessionOnce() ?: return
        val from = s.resumedAt ?: return
        if (s.status != SessionStatus.RUNNING) return
        val last = maxOf(from, dao.lastDoneAt(s.id) ?: 0L)
        val t = now()
        if (t - last < maxIdleMs) return
        dao.upsertSession(s.copy(status = SessionStatus.PAUSED, activeMillis = s.activeMillis + (last - from), resumedAt = null, updatedAt = t))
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
        runCatching { checkGoals() }
    }

    /** Ziele prüfen: bester Wert aus normalem Training (ohne Wiedereinstieg / leichte Woche). */
    suspend fun checkGoals() = markGoalsAchieved { exId, metric ->
        val sets = dao.historySets(exId, "").filter { it.comeback == 0 }
        if (metric == GoalMetric.E1RM) sets.mapNotNull { TrainingMath.e1rm(it.weightKg, it.reps, it.rir) }.maxOrNull()
        else sets.maxOfOrNull { it.weightKg }
    }

    /** Laufendes Training verwerfen oder abgeschlossenes Training aus der Historie löschen. */
    suspend fun deleteSession(sessionId: String) = db.withTransaction {
        dao.deleteSetsOfSession(sessionId)
        dao.deleteSessionExercisesOf(sessionId)
        dao.deleteSession(sessionId)
    }

    suspend fun discard(sessionId: String) = deleteSession(sessionId)

    suspend fun touchSession(sessionId: String) {
        val s = dao.sessionOnce(sessionId) ?: return
        dao.upsertSession(s.copy(updatedAt = now()))
    }

    // ======================= Auswertung =======================

    suspend fun sessionStats(sessionId: String): SessionStats {
        val s = dao.sessionOnce(sessionId) ?: return SessionStats(0, 0, 0.0, 0, emptyList())
        val exercises = dao.sessionExercisesOnce(sessionId)
        val sets = dao.setsForSessionOnce(sessionId)
        val results = exercises.map { se ->
            val own = sets.filter { it.sessionExerciseId == se.id && !it.isWarmup }
            ExerciseResult(
                exerciseId = se.exerciseId, isTest = se.isTest || s.comeback > 0, // Wiedereinstieg zählt nie als Rekord
                doneSets = own.filter { it.done }.map { SetPerf(it.reps, it.weightKg, it.rir) },
                plannedSets = own.size,
            )
        }
        val history = exercises.associate { se ->
            se.exerciseId to dao.historySets(se.exerciseId, sessionId)
                .filter { it.startedAt < s.startedAt && it.comeback == 0 }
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

    /** Gelernte Sekunden pro Satz (inkl. Pause) je Übung. */
    suspend fun learnedSecPerSet(): Map<String, Double> =
        TrainingMath.learnSecPerSet(dao.doneSetTimes().map { Triple(it.exerciseId, it.sessionId, it.doneAt) })

    /** Durchschnittliche echte Dauer der letzten 5 Trainings eines Plans (Minuten) oder null. */
    suspend fun learnedPlanMinutes(planId: String): Int? {
        val list = dao.lastSessionsOfPlan(planId, 5).filter { it.activeMillis > 5 * 60_000 }
        if (list.isEmpty()) return null
        return (list.sumOf { it.activeMillis } / list.size / 60_000).toInt()
    }

    // ======================= Notizen / eigene Übungen / Favoriten / Körpergewicht =======================

    suspend fun note(studioId: String, exerciseId: String): String = dao.note(studioId, exerciseId)?.note.orEmpty()

    suspend fun saveNote(studioId: String, exerciseId: String, text: String) =
        dao.upsertNote(ExerciseNoteEntity(studioId, exerciseId, text, now()))

    suspend fun saveCustomExercise(
        id: String?, nameDe: String, nameEn: String, equipment: String?, primary: List<String>, secondary: List<String>,
        instructions: String, imagePath: String?, compareId: String?, showImage: Boolean,
    ): String {
        val realId = id ?: ("custom_" + newId())
        val compare = compareId?.let { catalog.get(it) }
        dao.upsertCustomExercise(
            CustomExerciseEntity(
                id = realId, nameDe = nameDe, nameEn = nameEn.ifBlank { nameDe }, equipment = equipment ?: compare?.equipment,
                primaryMuscles = primary.ifEmpty { compare?.primary.orEmpty() }.joinToString(","),
                secondaryMuscles = secondary.ifEmpty { if (primary.isEmpty()) compare?.secondary.orEmpty() else emptyList() }.joinToString(","),
                mechanic = compare?.mechanic, instructions = instructions, updatedAt = now(),
                imagePath = imagePath, compareId = compareId, showImage = showImage,
            )
        )
        return realId
    }

    suspend fun toggleFavorite(exerciseId: String, on: Boolean) {
        if (on) dao.upsertFavorite(FavoriteEntity(exerciseId, now())) else dao.deleteFavorite(exerciseId)
    }

    suspend fun addBodyweight(dateMs: Long, kg: Double) = dao.upsertBodyweight(BodyweightEntity(newId(), dateMs, kg, now()))
    suspend fun deleteBodyweight(id: String) = dao.deleteBodyweight(id)

    // ======================= Ziele (SPEC 7.4) =======================

    suspend fun saveGoal(exerciseId: String, metric: String, targetKg: Double, startKg: Double, existingId: String? = null) {
        val old = existingId?.let { dao.goal(it) }
        dao.upsertGoal(
            old?.copy(metric = metric, targetKg = targetKg, startKg = startKg, achievedAt = null, updatedAt = now())
                ?: GoalEntity(newId(), exerciseId, metric, targetKg, startKg, now(), updatedAt = now())
        )
    }

    suspend fun deleteGoal(id: String) { dao.goal(id)?.let { dao.upsertGoal(it.copy(deleted = true, updatedAt = now())) } }

    /** Erreichte Ziele markieren (nach jedem Training). */
    suspend fun markGoalsAchieved(best: suspend (exerciseId: String, metric: String) -> Double?) {
        dao.allGoals().filter { !it.deleted && it.achievedAt == null }.forEach { g ->
            val v = best(g.exerciseId, g.metric) ?: return@forEach
            if (v >= g.targetKg - 1e-6) dao.upsertGoal(g.copy(achievedAt = now(), updatedAt = now()))
        }
    }

    // ======================= Körpermaße (SPEC 7.5) =======================

    suspend fun addMeasurement(kind: String, value: Double, dateMs: Long = now()) =
        dao.upsertMeasurement(MeasurementEntity(newId(), dateMs, kind, value, updatedAt = now()))

    suspend fun deleteMeasurement(id: String) { dao.measurement(id)?.let { dao.upsertMeasurement(it.copy(deleted = true, updatedAt = now())) } }

    suspend fun restoreMeasurement(id: String) { dao.measurement(id)?.let { dao.upsertMeasurement(it.copy(deleted = false, updatedAt = now())) } }
}

/** Ausrüstungs-Liste aus der Datenbank ("barbell,cable"). */
fun parseEquipment(s: String): Set<String> = s.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()

/** Passt eine Übung zur Ausrüstung? Leere Ausrüstung = alles; Körpergewicht passt immer. */
fun fitsEquipment(exerciseEquipment: String?, available: Set<String>): Boolean =
    available.isEmpty() || exerciseEquipment == "body only" || (exerciseEquipment ?: "other") in available

/** Messgröße eines Übungsziels. */
object GoalMetric {
    const val WEIGHT = "WEIGHT"
    const val E1RM = "E1RM"
}

/** Studio-Kennung der gemeinsamen Trainingswoche (Zyklus über alle Studios). */
const val ALL_STUDIOS = "*"
