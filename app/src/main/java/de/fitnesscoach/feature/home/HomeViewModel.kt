package de.fitnesscoach.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.fitnesscoach.AppContainer
import de.fitnesscoach.data.db.CycleEntity
import de.fitnesscoach.data.db.PlanEntity
import de.fitnesscoach.data.db.PlanExerciseEntity
import de.fitnesscoach.data.db.SessionEntity
import de.fitnesscoach.data.db.SessionStatus
import de.fitnesscoach.data.db.StudioEntity
import de.fitnesscoach.domain.Streak
import de.fitnesscoach.domain.StreakState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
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
) {
    val cycleComplete get() = target > 0 && doneCount >= target
}

private data class Scoped(
    val studio: StudioEntity?,
    val plans: List<PlanEntity>,
    val planExercises: List<PlanExerciseEntity>,
    val cycle: CycleEntity?,
    val sessions: List<SessionEntity>,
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

    private val scoped: Flow<Scoped> = studioFlow.flatMapLatest { st ->
        if (st == null) flowOf(Scoped(null, emptyList(), emptyList(), null, emptyList()))
        else combine(dao.plans(st.id), dao.planExercisesForStudio(st.id), cycleWithSessions(st.id)) { p, pe, cs ->
            Scoped(st, p, pe, cs.first, cs.second)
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
            loaded = true,
            studios = studios,
            studio = sc.studio,
            plans = plans,
            cycle = sc.cycle,
            doneCount = finished.size,
            target = sc.studio?.trainingsPerWeek?.takeIf { it > 0 } ?: sc.plans.size,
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

    init {
        // Jede Studio-Ansicht braucht eine laufende Trainingswoche
        viewModelScope.launch {
            studioFlow.filterNotNull().map { it.id }.distinctUntilChanged().collect { c.repo.ensureCycle(it) }
        }
    }

    fun selectStudio(id: String) = viewModelScope.launch { c.settings.setActiveStudio(id) }
    fun createStudio(name: String) = viewModelScope.launch { c.repo.createStudio(name) }
    fun renameStudio(id: String, name: String) = viewModelScope.launch { c.repo.renameStudio(id, name) }
    fun copyStudio(id: String, name: String) = viewModelScope.launch { c.settings.setActiveStudio(c.repo.copyStudio(id, name)) }
    fun archiveStudio(id: String) = viewModelScope.launch { c.repo.archiveStudio(id) }
    fun setTrainingsPerWeek(id: String, n: Int) = viewModelScope.launch { c.repo.setTrainingsPerWeek(id, n) }

    fun createPlan(studioId: String, name: String) = viewModelScope.launch { c.repo.createPlan(studioId, name) }
    fun renamePlan(id: String, name: String) = viewModelScope.launch { c.repo.renamePlan(id, name) }
    fun copyPlan(id: String, studioId: String, name: String) = viewModelScope.launch { c.repo.copyPlan(id, studioId, name) }
    fun archivePlan(id: String) = viewModelScope.launch { c.repo.archivePlan(id) }

    fun reorderPlanExercises(ids: List<String>) = viewModelScope.launch { c.repo.reorderPlanExercises(ids) }
    fun updatePlanExercise(id: String, sets: Int, repMin: Int, repMax: Int, rest: Int) = viewModelScope.launch {
        c.repo.updatePlanExercise(id) { it.copy(sets = sets, repMin = minOf(repMin, repMax), repMax = maxOf(repMin, repMax), restSec = rest) }
    }
    suspend fun removePlanExercise(id: String): PlanExerciseEntity? = c.repo.removePlanExercise(id)
    fun restorePlanExercise(pe: PlanExerciseEntity) = viewModelScope.launch { c.repo.restorePlanExercise(pe) }

    suspend fun startSession(planId: String): String = c.repo.startSession(planId)
    suspend fun endCycle(studioId: String): CycleEntity? = c.repo.endCycle(studioId)
}
