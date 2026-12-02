package com.aptv2.recording

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.core.CameraSelector
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import com.main.apt.MainActivity
import com.main.apt.R
import com.aptv2.storage.RecordingStorage
import java.io.File
import java.util.concurrent.Executor

class RecordingService : LifecycleService() {
    private val cameraExecutor: Executor by lazy { ContextCompat.getMainExecutor(this) }
    private var cameraProvider: ProcessCameraProvider? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var activeRecording: androidx.camera.video.Recording? = null
    private var outputFile: File? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var stopRequested = false
    private var serviceStarted = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_START -> beginRecording()
            ACTION_STOP -> stopRecording()
            else -> stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    private fun beginRecording() {
        if (serviceStarted) return
        if (!hasPermission(Manifest.permission.CAMERA) || !hasPermission(Manifest.permission.RECORD_AUDIO)) {
            fail("Camera and microphone permissions are required to record.")
            return
        }
        serviceStarted = true
        stopRequested = false
        RecordingState.update(RecordingUiState(phase = RecordingPhase.STARTING, message = "Starting camera…"))
        try {
            createNotificationChannel()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    buildNotification("Starting recording…"),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIFICATION_ID, buildNotification("Starting recording…"))
            }
            acquireWakeLock()
            val providerFuture = ProcessCameraProvider.getInstance(this)
            providerFuture.addListener({
                if (stopRequested) return@addListener
                try {
                    cameraProvider = providerFuture.get()
                    startCameraRecording()
                } catch (error: Exception) {
                    fail("Could not open the rear camera: ${error.localizedMessage ?: "camera unavailable"}")
                }
            }, cameraExecutor)
        } catch (error: Exception) {
            fail("Could not start recording: ${error.localizedMessage ?: error.javaClass.simpleName}")
        }
    }

    @SuppressLint("MissingPermission")
    private fun startCameraRecording() {
        if (!hasPermission(Manifest.permission.CAMERA) || !hasPermission(Manifest.permission.RECORD_AUDIO)) {
            fail("Camera or microphone permission was removed before recording started.")
            return
        }
        val provider = cameraProvider ?: error("Camera provider is unavailable")
        val recorder = Recorder.Builder()
            .setQualitySelector(
                QualitySelector.from(Quality.HD, FallbackStrategy.lowerQualityOrHigherThan(Quality.SD))
            )
            .build()
        val capture = VideoCapture.withOutput(recorder)
        videoCapture = capture
        provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, capture)

        val file = RecordingStorage.newRecordingFile(this)
        outputFile = file
        val options = FileOutputOptions.Builder(file).build()
        try {
            activeRecording = recorder.prepareRecording(this, options)
                .withAudioEnabled()
                .start(cameraExecutor) { event ->
                when (event) {
                    is VideoRecordEvent.Start -> {
                        val startedAt = android.os.SystemClock.elapsedRealtime()
                        RecordingState.update(
                            RecordingUiState(
                                phase = RecordingPhase.RECORDING,
                                startedAtElapsedRealtime = startedAt,
                                message = "Recording is active. The camera and microphone are in use."
                            )
                        )
                        updateNotification("Recording is active")
                    }
                    is VideoRecordEvent.Finalize -> handleFinalize(event)
                    else -> Unit
                }
                }
        } catch (error: SecurityException) {
            fail("Camera or microphone permission is required to record.")
        }
    }

    private fun handleFinalize(event: VideoRecordEvent.Finalize) {
        releaseWakeLock()
        runCatching { videoCapture?.let { cameraProvider?.unbind(it) } }
        activeRecording = null
        val file = outputFile
        if (event.hasError()) {
            file?.takeIf { it.exists() && it.length() == 0L }?.delete()
            RecordingState.update(
                RecordingUiState(
                    phase = RecordingPhase.IDLE,
                    message = "Recording stopped with an error (${event.error}). Try again."
                )
            )
        } else {
            RecordingState.update(
                RecordingUiState(
                    phase = RecordingPhase.IDLE,
                    message = "Recording saved privately${file?.name?.let { ": $it" } ?: "."}",
                    lastSavedPath = file?.absolutePath
                )
            )
        }
        finishService()
    }

    private fun stopRecording() {
        if (!serviceStarted) {
            stopSelf()
            return
        }
        stopRequested = true
        val active = activeRecording
        if (active != null) {
            RecordingState.update(RecordingState.state.value.copy(phase = RecordingPhase.STOPPING, message = "Saving recording…"))
            active.stop()
        } else {
            outputFile?.takeIf { it.exists() && it.length() == 0L }?.delete()
            releaseWakeLock()
            finishService()
        }
    }

    private fun finishService() {
        serviceStarted = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun fail(message: String) {
        outputFile?.takeIf { it.exists() && it.length() == 0L }?.delete()
        releaseWakeLock()
        RecordingState.update(RecordingUiState(phase = RecordingPhase.IDLE, message = message))
        if (serviceStarted) stopForeground(STOP_FOREGROUND_REMOVE)
        serviceStarted = false
        stopSelf()
    }

    private fun acquireWakeLock() {
        val manager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = manager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "$packageName:video-recording").apply {
            setReferenceCounted(false)
            acquire()
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Video recording", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Shows when this app is actively recording video and audio."
                }
            )
        }
    }

    private fun buildNotification(status: String) = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_stat_record)
        .setContentTitle(getString(R.string.app_name))
        .setContentText(status)
        .setOngoing(true)
        .setCategory(NotificationCompat.CATEGORY_SERVICE)
        .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
        .setContentIntent(
            PendingIntent.getActivity(
                this, 0, Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        .addAction(
            R.drawable.ic_stop_notification,
            "Stop",
            PendingIntent.getService(
                this, STOP_REQUEST_CODE, Intent(this, RecordingService::class.java).setAction(ACTION_STOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        .build()

    private fun updateNotification(status: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification(status))
    }

    override fun onBind(intent: Intent): IBinder? {
        super.onBind(intent)
        return null
    }

    override fun onDestroy() {
        releaseWakeLock()
        runCatching { activeRecording?.stop() }
        runCatching { videoCapture?.let { cameraProvider?.unbind(it) } }
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.aptv2.action.START_RECORDING"
        const val ACTION_STOP = "com.aptv2.action.STOP_RECORDING"
        private const val CHANNEL_ID = "recording_channel"
        private const val NOTIFICATION_ID = 4102
        private const val STOP_REQUEST_CODE = 4103

        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, RecordingService::class.java).setAction(ACTION_START)
            )
        }

        fun stop(context: Context) {
            context.startService(Intent(context, RecordingService::class.java).setAction(ACTION_STOP))
        }
    }
}
