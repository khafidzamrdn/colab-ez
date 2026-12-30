package com.colabez.app.core.runtime

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class LiveActivityState(
    val title: String,
    val badge: String,
    val detail: String,
    val targetRoute: String,
    val actionLabel: String = "Open",
    val isSpinner: Boolean = false,
    val onStop: (() -> Unit)? = null,
)

class LiveActivityHub {
    private val _state = MutableStateFlow<LiveActivityState?>(null)
    val state: StateFlow<LiveActivityState?> = _state.asStateFlow()

    fun update(state: LiveActivityState?) {
        _state.value = state
    }

    fun clear() {
        _state.value = null
    }
}
