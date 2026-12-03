package de.fitnesscoach.feature.workout

import de.fitnesscoach.core.util.now
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Ein laufender Pausentimer (je Übung im Training einer). */
data class RestEntry(val key: String, val label: String, val endAt: Long, val totalSec: Int) {
    fun remainingSec(t: Long = now()): Long = ((endAt - t + 999) / 1000).coerceAtLeast(0)
}

/** Alle laufenden Pausentimer. key = Übung im Training (SessionExercise-ID). */
data class RestState(val timers: Map<String, RestEntry> = emptyMap()) {
    val running get() = timers.isNotEmpty()
    fun of(key: String): RestEntry? = timers[key]
    /** Der Timer, der als nächstes abläuft (für die Benachrichtigung). */
    val soonest: RestEntry? get() = timers.values.minByOrNull { it.endAt }
}

/**
 * Pausentimer – nur eine Hilfe, man kann jederzeit weitermachen.
 * Jede Übung hat ihren eigenen Timer; mehrere können gleichzeitig laufen (z. B. Übungen im Wechsel).
 */
class RestTimer {
    private val _state = MutableStateFlow(RestState())
    val state: StateFlow<RestState> = _state.asStateFlow()

    fun start(key: String, label: String, sec: Int) = _state.update {
        it.copy(timers = it.timers + (key to RestEntry(key, label, now() + sec * 1000L, sec)))
    }

    fun add(key: String, sec: Int) = _state.update { s ->
        val e = s.timers[key] ?: return@update s
        val newEnd = (e.endAt + sec * 1000L).coerceAtLeast(now())
        s.copy(timers = s.timers + (key to e.copy(endAt = newEnd, totalSec = (e.totalSec + sec).coerceAtLeast(0))))
    }

    fun skip(key: String) = _state.update { it.copy(timers = it.timers - key) }

    fun skipAll() { _state.value = RestState() }
}
