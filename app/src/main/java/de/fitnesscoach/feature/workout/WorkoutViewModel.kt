package de.fitnesscoach.feature.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.fitnesscoach.AppContainer
import de.fitnesscoach.core.settings.Feature
import de.fitnesscoach.data.TrainingRepository
import de.fitnesscoach.data.db.SessionEntity
import de.fitnesscoach.data.db.SessionExerciseEntity
import de.fitnesscoach.data.db.SessionStatus
import de.fitnesscoach.data.db.SetEntity
import de.fitnesscoach.data.exercisedb.Exercise
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SeUi(val se: SessionExerciseEntity, val exercise: Exercise?, val sets: List<SetEntity>) {
    val work get() = sets.filter { !it.isWarmup }
    val doneCount get() = work.count { it.done }
    val done get() = work.isNotEmpty() && work.all { it.done }
}

data class WorkoutState(val loaded: Boolean = false, val session: SessionEntity? = null, val items: List<SeUi> = emptyList()) {
    val setsDone get() = items.sumOf { it.doneCount }
    val setsTotal get() = items.sumOf { it.work.size }
    val allDone get() = items.isNotEmpty() && items.all { it.done }
}

class WorkoutViewModel(private val c: AppContainer, val sessionId: String) : ViewModel() {
    private val repo = c.repo

    val state: StateFlow<WorkoutState> = combine(
        repo.dao.session(sessionId), repo.dao.sessionExercises(sessionId), repo.dao.setsForSession(sessionId), c.catalog.all,
    ) { s, ses, sets, _ ->
        WorkoutState(true, s, ses.map { se -> SeUi(se, c.catalog.get(se.exerciseId), sets.filter { it.sessionExerciseId == se.id }.sortedBy { it.idx }) })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WorkoutState())

    fun reorder(ids: List<String>) = viewModelScope.launch { repo.reorderSessionExercises(ids) }
    suspend fun remove(seId: String): TrainingRepository.RemovedSessionExercise? = repo.removeSessionExercise(seId)
    fun restore(r: TrainingRepository.RemovedSessionExercise) = viewModelScope.launch { repo.restoreSessionExercise(r) }

    /** Änderung ausführen; im abgeschlossenen Training (Historie bearbeiten) updatedAt für den Sync erhöhen. */
    private fun edit(block: suspend () -> Unit) = viewModelScope.launch {
        block()
        if (state.value.session?.status == SessionStatus.FINISHED) repo.touchSession(sessionId)
    }

    fun addSet(seId: String) = edit { repo.addSet(seId) }
    fun removeLastSet(seId: String) = edit { repo.removeLastSet(seId) }
    fun removeSet(setId: String) = edit { repo.removeSet(setId) }
    fun addWarmup(seId: String) = edit { repo.addWarmupSet(seId) }
    fun reps(setId: String, v: Int) = edit { repo.updateSetReps(setId, v) }
    fun weight(setId: String, raw: Double, unit: String) = edit { repo.updateSetWeight(setId, raw, unit) }
    fun rir(setId: String, v: Int?) = edit { repo.updateSetRir(setId, v) }
    fun unit(seId: String, unit: String) = edit { repo.setExerciseUnit(seId, unit) }
    fun rest(seId: String, sec: Int) = edit { repo.setExerciseRest(seId, sec) }
    fun repRange(seId: String, min: Int, max: Int) = edit { repo.setExerciseRepRange(seId, min, max) }
    fun weightHint(seId: String, hint: String) = edit { repo.setWeightHint(seId, hint) }

    /** Satz abhaken → Pausentimer starten (falls aktiviert). */
    fun toggleDone(set: SetEntity, label: String = "", onDone: () -> Unit = {}) = viewModelScope.launch {
        val rest = repo.setDone(set.id, !set.done)
        if (state.value.session?.status == SessionStatus.FINISHED) repo.touchSession(sessionId)
        if (rest != null) {
            if (c.settings.current().on(Feature.AUTO_REST) && rest > 0) c.restTimer.start(set.sessionExerciseId, label, rest)
            onDone()
        } else if (set.done) c.restTimer.skip(set.sessionExerciseId)
    }

    /** Satz abhaken mit gleichzeitig gesetzter Reserve (Abfrage beim Abhaken). */
    fun doneWithRir(set: SetEntity, rir: Int, label: String) = viewModelScope.launch {
        repo.updateSetRir(set.id, rir)
        val rest = repo.setDone(set.id, true)
        if (state.value.session?.status == SessionStatus.FINISHED) repo.touchSession(sessionId)
        if (rest != null && rest > 0 && c.settings.current().on(Feature.AUTO_REST)) c.restTimer.start(set.sessionExerciseId, label, rest)
    }

    suspend fun pause() { repo.pause(sessionId); c.restTimer.skipAll() }
    suspend fun finish() {
        repo.finish(sessionId)
        c.restTimer.skipAll()
        runCatching { c.backups.create() } // automatische Sicherung nach jedem Training
        c.sync.schedule(0)
    }
    suspend fun discard() { repo.discard(sessionId); c.restTimer.skipAll() }
    suspend fun delete() { repo.deleteSession(sessionId) }
}
