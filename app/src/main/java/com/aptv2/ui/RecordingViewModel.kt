package com.aptv2.ui

import android.app.Application
import android.media.MediaMetadataRetriever
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aptv2.recording.RecordingPhase
import com.aptv2.recording.RecordingService
import com.aptv2.recording.RecordingState
import com.aptv2.recording.RecordingUiState
import com.aptv2.storage.RecordingStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class RecordedVideo(
    val path: String,
    val fileName: String,
    val modifiedAt: Long,
    val sizeBytes: Long,
    val durationMs: Long
)

class RecordingViewModel(application: Application) : AndroidViewModel(application) {
    val recordingState = RecordingState.state

    private val mutableRecordings = MutableStateFlow<List<RecordedVideo>>(emptyList())
    val recordings = mutableRecordings.asStateFlow()

    private val mutableFilesMessage = MutableStateFlow<String?>(null)
    val filesMessage = mutableFilesMessage.asStateFlow()

    fun startRecording() {
        try {
            RecordingService.start(getApplication())
        } catch (error: Exception) {
            RecordingState.update(
                RecordingUiState(
                    phase = RecordingPhase.IDLE,
                    message = "Could not start recording: ${error.localizedMessage ?: error.javaClass.simpleName}"
                )
            )
        }
    }

    fun stopRecording() = RecordingService.stop(getApplication())

    fun refreshRecordings() {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    RecordingStorage.listRecordings(getApplication()).map(::toRecordedVideo)
                }
            }.onSuccess {
                mutableRecordings.value = it
                mutableFilesMessage.value = null
            }.onFailure {
                mutableFilesMessage.value = "Could not read private recordings: ${it.localizedMessage ?: "storage error"}"
            }
        }
    }

    fun deleteRecording(path: String) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { RecordingStorage.deleteRecording(getApplication(), path) }
            }
            result.onSuccess { deleted ->
                mutableFilesMessage.value = if (deleted) "Recording deleted." else "Could not delete this recording."
                refreshRecordings()
            }.onFailure {
                mutableFilesMessage.value = "Could not delete recording: ${it.localizedMessage ?: "storage error"}"
            }
        }
    }

    private fun toRecordedVideo(file: File): RecordedVideo {
        val duration = runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(file.absolutePath)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            } finally {
                retriever.release()
            }
        }.getOrDefault(0L)
        return RecordedVideo(file.absolutePath, file.name, file.lastModified(), file.length(), duration)
    }
}
