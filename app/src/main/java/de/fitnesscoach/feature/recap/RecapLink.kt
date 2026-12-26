package de.fitnesscoach.feature.recap

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Ziel aus einer Benachrichtigung (z. B. „recap/MONTH/2026-11-01“).
 * MainActivity setzt es, AppRoot öffnet es und leert es wieder.
 */
object RecapLink {
    const val EXTRA = "recap_route"
    private val state = MutableStateFlow<String?>(null)
    val pending: StateFlow<String?> = state.asStateFlow()

    fun set(route: String?) { if (route != null) state.value = route }
    fun clear() { state.value = null }
}
