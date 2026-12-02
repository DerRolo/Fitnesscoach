package de.fitnesscoach.feature.workout

import de.fitnesscoach.core.util.now
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class RestState(val endAt: Long? = null, val totalSec: Int = 0) {
    val running get() = endAt != null
    fun remainingSec(t: Long = now()): Long = endAt?.let { ((it - t + 999) / 1000).coerceAtLeast(0) } ?: 0
}

/** Pausentimer – nur eine Hilfe, man kann jederzeit weitermachen. */
class RestTimer {
    private val _state = MutableStateFlow(RestState())
    val state: StateFlow<RestState> = _state.asStateFlow()

    fun start(sec: Int) { _state.value = RestState(now() + sec * 1000L, sec) }
    fun add(sec: Int) {
        val s = _state.value
        val end = s.endAt ?: return
        val newEnd = (end + sec * 1000L).coerceAtLeast(now())
        _state.value = s.copy(endAt = newEnd, totalSec = (s.totalSec + sec).coerceAtLeast(0))
    }
    fun skip() { _state.value = RestState() }
}
