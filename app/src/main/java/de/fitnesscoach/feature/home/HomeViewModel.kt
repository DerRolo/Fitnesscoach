package de.fitnesscoach.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.fitnesscoach.AppContainer
import de.fitnesscoach.core.settings.Feature
import de.fitnesscoach.core.settings.Level
import de.fitnesscoach.core.util.now
import de.fitnesscoach.data.ALL_STUDIOS
import de.fitnesscoach.data.Comeback
import de.fitnesscoach.data.db.DELOAD_STAGE
import de.fitnesscoach.domain.Deload
import de.fitnesscoach.data.db.CycleEntity
import de.fitnesscoach.data.db.PlanEntity
import de.fitnesscoach.data.db.PlanExerciseEntity
import de.fitnesscoach.data.db.SessionEntity
import de.fitnesscoach.data.db.SessionStatus
import de.fitnesscoach.data.db.StudioEntity
import de.fitnesscoach.domain.Goal
import de.fitnesscoach.domain.Streak
import de.fitnesscoach.domain.StreakState
import de.fitnesscoach.domain.TrainingMath
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.concurrent.TimeUnit

enum class PlanStatus { NEXT, FUTURE, DONE, RUNNING, PAUSED }

data class PlanUi(
    val plan: PlanEntity,
    val exercises: List<PlanExerciseEntity>,
    val doneSession: SessionEntity?,
    val status: PlanStatus,
)

data class HomeState(
    val loaded: Boolean = false,
    val studios: List<StudioEntity> = emptyList(),
    val studio: StudioEntity? = null,
    val plans: List<PlanUi> = emptyList(),
    val cycle: CycleEntity? = null,
    val doneCount: Int = 0,
    val target: Int = 0,
    val active: SessionEntity? = null,
    val lastWeights: Map<String, Double> = emptyMap(),
    val streak: StreakState = StreakState(0, false),
    val nextIndex: Int = 0,
    /** gemeinsame Trainingswoche über alle Studios: Pläne aller Studios in einem Pager */
    val shared: Boolean = false,
) {
    val cycleComplete get() = target > 0 && doneCount >= target
}

enum class CardKind { COMEBACK, STREAK, MUSCLE, DELOAD, DELOAD_ACTIVE }

/** Vorschlagskarte (SPEC 12). planIndex = Seite im Pager, zu der die Karte springt. */
data class SuggestionCard(val key: String, val kind: CardKind, val number: Int, val muscle: String? = null, val planIndex: Int? = null)

sealed interface StartDecision {
    data class Go(val comeback: Comeback?) : StartDecision
    data class Ask(val daysOff: Int, val factors: List<Double>) : StartDecision
}

private data class Scoped(
    val studio: StudioEntity?,
    val plans: List<PlanEntity>,
    val planExercises: List<PlanExerciseEntity>,
    val cycle: CycleEntity?,
    val sessions: List<SessionEntity>,
    val shared: Boolean = false,
    val sharedTarget: Int = 0,
)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(private val c: AppContainer) : ViewModel() {
    private val dao = c.repo.dao

    private val studioFlow: Flow<StudioEntity?> = combine(
        dao.studios(), c.settings.flow.map { it.activeStudioId }.distinctUntilChanged(),
    ) { list, id -> list.firstOrNull { it.id == id } ?: list.firstOrNull() }

    private fun cycleWithSessions(studioId: String): Flow<Pair<CycleEntity?, List<SessionEntity>>> =
        dao.currentCycle(studioId).flatMapLatest { cy ->
            if (cy == null) flowOf(null to emptyList()) else dao.sessionsForCycle(cy.id).map { cy to it }
        }

    private val sharedFlow: Flow<Pair<Boolean, Int>> =
        c.settings.flow.map { it.on(Feature.SHARED_WEEK) to it.level(Level.SHARED_WEEK_TARGET) }.distinctUntilChanged()

    private val scoped: Flow<Scoped> = sharedFlow.flatMapLatest { (shared, target) ->
        if (shared) {
            // eine Trainingswoche, alle Pläne aller Studios – das gewählte Studio folgt dem Pager
            combine(studioFlow, dao.plansAll(), dao.planExercisesAll(), cycleWithSessions(ALL_STUDIOS)) { st, p, pe, cs ->
                Scoped(st, p, pe, cs.first, cs.second, shared = true, sharedTarget = target)
            }
        } else studioFlow.flatMapLatest { st ->
            if (st == null) flowOf(Scoped(null, emptyList(), emptyList(), null, emptyList()))
            else combine(dao.plans(st.id), dao.planExercisesForStudio(st.id), cycleWithSessions(st.id)) { p, pe, cs ->
                Scoped(st, p, pe, cs.first, cs.second)
            }
        }
    }

    val state: StateFlow<HomeState> = combine(
        dao.studios(), scoped, dao.activeSession(), dao.lastWeights(), dao.finishedSessionTimes(),
    ) { studios, sc, active, weights, times ->
        val finished = sc.sessions.filter { it.status == SessionStatus.FINISHED }
        val doneByPlan = finished.groupBy { it.planId }
        val firstOpen = sc.plans.indexOfFirst { p -> doneByPlan[p.id].isNullOrEmpty() && active?.planId != p.id }
        val plans = sc.plans.mapIndexed { i, p ->
            val status = when {
                active?.planId == p.id && active.status == SessionStatus.RUNNING -> PlanStatus.RUNNING
                active?.planId == p.id -> PlanStatus.PAUSED
                !doneByPlan[p.id].isNullOrEmpty() -> PlanStatus.DONE
                i == firstOpen -> PlanStatus.NEXT
                else -> PlanStatus.FUTURE
            }
            PlanUi(p, sc.planExercises.filter { it.planId == p.id }.sortedBy { it.sortOrder }, doneByPlan[p.id]?.lastOrNull(), status)
        }
        val activeIdx = plans.indexOfFirst { it.status == PlanStatus.RUNNING || it.status == PlanStatus.PAUSED }
        HomeState(
            loaded = true, studios = studios, studio = sc.studio, plans = plans, cycle = sc.cycle,
            doneCount = finished.size,
            target = if (sc.shared) sc.sharedTarget else sc.studio?.trainingsPerWeek?.takeIf { it > 0 } ?: sc.plans.size,
            shared = sc.shared,
            active = active,
            lastWeights = weights.associate { it.exerciseId to it.weightKg },
            streak = Streak.compute(times),
            nextIndex = when {
                activeIdx >= 0 -> activeIdx
                firstOpen >= 0 -> firstOpen
                else -> 0
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeState())

    /** Gelernte Dauer je Plan (Minuten) und Sekunden pro Satz je Übung. */
    val learnedPlanMinutes = MutableStateFlow<Map<String, Int>>(emptyMap())
    val learnedSecPerSet = MutableStateFlow<Map<String, Double>>(emptyMap())

    /** Vorschlagskarten (SPEC 12). */
    val cards: StateFlow<List<SuggestionCard>> = combine(state, dao.statSets(), c.settings.flow) { st, sets, s ->
        val out = mutableListOf<SuggestionCard>()
        if (!s.on(Feature.SUG_CARDS) || !st.loaded || st.active != null) return@combine out
        val week = Streak.weekStart(LocalDate.now()).toString()
        val lastAt = sets.maxOfOrNull { it.startedAt }
        val days = lastAt?.let { TimeUnit.MILLISECONDS.toDays(now() - it).toInt() }
        if (s.on(Feature.COMEBACK_OFFER) && days != null && days >= s.level(Level.COMEBACK_DAYS)) {
            out += SuggestionCard("comeback_$week", CardKind.COMEBACK, days, planIndex = st.nextIndex)
        }
        // leichte Woche (SPEC 12.4)
        if (s.deloadUntil > now()) {
            val left = TimeUnit.MILLISECONDS.toDays(s.deloadUntil - now()).toInt() + 1
            out += SuggestionCard("deload_active_${s.deloadUntil}", CardKind.DELOAD_ACTIVE, left)
        } else if (s.on(Feature.DELOAD_OFFER) && s.comebackQueue.isEmpty() && sets.isNotEmpty()) {
            val normal = sets.filter { it.comeback == 0 }
            val lastBreak = sets.filter { it.comeback > 0 }.maxOfOrNull { it.startedAt } ?: 0L
            val weeks = Deload.weeksInRow(normal.map { it.startedAt }.distinct(), maxOf(s.lastDeloadAt, lastBreak))
            val stagnating = Deload.stagnating(
                normal.groupBy { it.exerciseId }.mapValues { (_, l) ->
                    l.groupBy { it.sessionId }.values.sortedBy { it.first().startedAt }
                        .map { g -> g.mapNotNull { TrainingMath.e1rm(it.weightKg, it.reps, it.rir) }.maxOrNull() ?: 0.0 }
                }
            )
            if (weeks >= s.level(Level.DELOAD_WEEKS) || (weeks >= 4 && stagnating >= 3)) {
                out += SuggestionCard("deload_$week", CardKind.DELOAD, weeks)
            }
        }
        val dow = LocalDate.now().dayOfWeek
        if (s.on(Feature.SUG_STREAK) && st.streak.weeks > 0 && !st.streak.currentWeekDone &&
            dow >= DayOfWeek.FRIDAY && st.plans.isNotEmpty()
        ) {
            val shortest = st.plans.indices.minByOrNull { i -> st.plans[i].exercises.sumOf { it.sets } } ?: 0
            out += SuggestionCard("streak_$week", CardKind.STREAK, st.streak.weeks, planIndex = shortest)
        }
        if (s.on(Feature.SUG_MUSCLE) && sets.isNotEmpty()) {
            val lastByMuscle = mutableMapOf<String, Long>()
            sets.forEach { ss -> c.catalog.get(ss.exerciseId)?.primary?.forEach { m -> lastByMuscle[m] = maxOf(lastByMuscle[m] ?: 0L, ss.startedAt) } }
            val planMuscles = st.plans.mapIndexed { i, p -> i to p.exercises.flatMap { c.catalog.get(it.exerciseId)?.primary.orEmpty() }.toSet() }
            val stale = MAJOR.mapNotNull { m ->
                val t = lastByMuscle[m] ?: return@mapNotNull null
                val d = TimeUnit.MILLISECONDS.toDays(now() - t).toInt()
                if (d >= 10) m to d else null
            }.maxByOrNull { it.second }
            if (stale != null) {
                val idx = planMuscles.firstOrNull { stale.first in it.second }?.first
                out += SuggestionCard("muscle_${stale.first}_$week", CardKind.MUSCLE, stale.second, stale.first, idx)
            }
        }
        out.filter { it.key !in s.dismissedCards }.take(2)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            combine(studioFlow.filterNotNull().map { it.id }, sharedFlow) { id, sh -> if (sh.first) ALL_STUDIOS else id }
                .distinctUntilChanged().collect { c.repo.ensureCycle(it) }
        }
        viewModelScope.launch {
            dao.finishedSessionTimes().map { it.size }.distinctUntilChanged().collect {
                learnedSecPerSet.value = c.repo.learnedSecPerSet()
                learnedPlanMinutes.value = state.value.plans.associate { p -> p.plan.id to (c.repo.learnedPlanMinutes(p.plan.id) ?: -1) }
                    .filterValues { it > 0 }
            }
        }
        viewModelScope.launch {
            state.map { st -> st.plans.map { it.plan.id } }.distinctUntilChanged().collect { ids ->
                learnedPlanMinutes.value = ids.associateWith { id -> c.repo.learnedPlanMinutes(id) ?: -1 }.filterValues { it > 0 }
            }
        }
    }

    fun estimateMinutes(ui: PlanUi): Int =
        learnedPlanMinutes.value[ui.plan.id]
            ?: TrainingMath.estimateMinutesLearned(ui.exercises.map { Triple(it.exerciseId, it.sets, it.restSec) }, learnedSecPerSet.value)

    fun dismissCard(key: String) = viewModelScope.launch { c.settings.dismissCard(key) }

    fun selectStudio(id: String) = viewModelScope.launch { c.settings.setActiveStudio(id) }
    fun createStudio(name: String, then: (String) -> Unit = {}) = viewModelScope.launch { then(c.repo.createStudio(name)) }
    fun setStudioEquipmentOnly(id: String, eq: Set<String>) = viewModelScope.launch {
        c.repo.updateStudio(id) { it.copy(equipment = eq.sorted().joinToString(",")) }
    }
    fun renameStudio(id: String, name: String) = viewModelScope.launch { c.repo.renameStudio(id, name) }
    fun copyStudio(id: String, name: String) = viewModelScope.launch { c.settings.setActiveStudio(c.repo.copyStudio(id, name)) }
    fun archiveStudio(id: String) = viewModelScope.launch { c.repo.archiveStudio(id) }
    suspend fun finishedCount(studioId: String): Int = c.repo.dao.finishedCountOfStudio(studioId)

    /** Studio endgültig löschen – lokal und im Daten-Repo. Mit exportTo vorher den Verlauf als CSV sichern; scheitert das, wird nicht gelöscht. */
    fun deleteStudio(id: String, exportTo: android.net.Uri? = null, lang: String = "de", onExportFailed: () -> Unit = {}) = viewModelScope.launch {
        if (exportTo != null && runCatching { c.share.writeCsv(exportTo, lang, id) }.isFailure) { onExportFailed(); return@launch }
        val paths = c.sync.studioPaths(id)
        c.repo.deleteStudio(id)
        c.sync.deleteRemote(paths)
    }
    fun setTrainingsPerWeek(id: String, n: Int) = viewModelScope.launch { c.repo.setTrainingsPerWeek(id, n) }
    fun setStudioEquipment(id: String, eq: Set<String>, steps: Map<String, Double>) = viewModelScope.launch {
        c.repo.updateStudio(id) { it.copy(equipment = eq.joinToString(","), steps = TrainingMath.formatSteps(steps)) }
    }

    fun createPlan(studioId: String, name: String) = viewModelScope.launch { c.repo.createPlan(studioId, name) }
    fun renamePlan(id: String, name: String) = viewModelScope.launch { c.repo.renamePlan(id, name) }
    fun setPlanGoal(id: String, goal: Goal) = viewModelScope.launch { c.repo.setPlanGoal(id, goal) }
    fun copyPlan(id: String, studioId: String, name: String) = viewModelScope.launch { c.repo.copyPlan(id, studioId, name) }
    fun archivePlan(id: String) = viewModelScope.launch { c.repo.archivePlan(id) }

    fun reorderPlanExercises(ids: List<String>) = viewModelScope.launch { c.repo.reorderPlanExercises(ids) }
    fun updatePlanExercise(id: String, sets: Int, repMin: Int, repMax: Int, rest: Int) = viewModelScope.launch {
        c.repo.updatePlanExercise(id) { it.copy(sets = sets, repMin = minOf(repMin, repMax), repMax = maxOf(repMin, repMax), restSec = rest) }
    }
    suspend fun removePlanExercise(id: String): PlanExerciseEntity? = c.repo.removePlanExercise(id)
    fun restorePlanExercise(pe: PlanExerciseEntity) = viewModelScope.launch { c.repo.restorePlanExercise(pe) }

    /** Wiedereinstieg prüfen (SPEC 9.6): laufende Stufen fortsetzen oder bei langer Pause fragen. */
    suspend fun decideStart(): StartDecision {
        val s = c.settings.current()
        if (s.deloadUntil > now()) return StartDecision.Go(Comeback(DELOAD_STAGE, TrainingMath.DELOAD_FACTOR, 0))
        if (s.comebackQueue.isNotEmpty()) {
            val total = TrainingMath.comebackFactors(s.comebackDaysOff).size.coerceAtLeast(s.comebackQueue.size + 1)
            val stage = total - s.comebackQueue.size + 1
            return StartDecision.Go(Comeback(stage, s.comebackQueue.first(), s.comebackDaysOff))
        }
        val days = c.repo.daysSinceLastTraining() ?: return StartDecision.Go(null)
        if (!s.on(Feature.COMEBACK_OFFER) || days < s.level(Level.COMEBACK_DAYS)) return StartDecision.Go(null)
        val factors = TrainingMath.comebackFactors(days).ifEmpty { listOf(0.85) }
        return StartDecision.Ask(days, factors)
    }

    suspend fun startSession(planId: String, comeback: Comeback?): String {
        val s = c.settings.current()
        if (comeback != null && comeback.stage != DELOAD_STAGE) {
            // verbrauchte Stufe aus der Warteschlange entfernen bzw. neue Warteschlange anlegen
            val queue = if (s.comebackQueue.isNotEmpty()) s.comebackQueue.drop(1)
            else TrainingMath.comebackFactors(comeback.daysOff).ifEmpty { listOf(0.85) }.drop(1)
            c.settings.setComebackQueue(queue, comeback.daysOff)
        }
        return c.repo.startSession(planId, comeback)
    }

    /** Leichte Woche starten: 7 Tage lang weniger Sätze und etwas weniger Gewicht. */
    fun startDeload() = viewModelScope.launch {
        c.settings.setDeload(now() + TimeUnit.DAYS.toMillis(7), now())
    }

    fun endDeload() = viewModelScope.launch {
        c.settings.setDeload(0L, c.settings.current().lastDeloadAt)
    }

    fun declineComeback() = viewModelScope.launch { c.settings.setComebackQueue(emptyList(), 0) }

    suspend fun endCycle(studioId: String): CycleEntity? = c.repo.endCycle(studioId)

    fun setShared(on: Boolean) = viewModelScope.launch { c.settings.setFeature(Feature.SHARED_WEEK, on) }
    fun setSharedTarget(n: Int) = viewModelScope.launch { c.settings.setLevel(Level.SHARED_WEEK_TARGET, n) }

    companion object {
        val MAJOR = listOf("chest", "lats", "middle back", "shoulders", "quadriceps", "hamstrings", "glutes", "biceps", "triceps")
    }
}
