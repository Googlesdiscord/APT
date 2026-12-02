package com.aptv2.recording

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class RecordingPhase { IDLE, STARTING, RECORDING, STOPPING }

data class RecordingUiState(
    val phase: RecordingPhase = RecordingPhase.IDLE,
    val startedAtElapsedRealtime: Long? = null,
    val message: String? = null,
    val lastSavedPath: String? = null
)

object RecordingState {
    private val mutableState = MutableStateFlow(RecordingUiState())
    val state = mutableState.asStateFlow()

    internal fun update(value: RecordingUiState) {
        mutableState.value = value
    }
}
