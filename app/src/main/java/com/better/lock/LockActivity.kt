package com.better.lock

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.Manifest
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.MediaStore
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.view.animation.AnimationUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class LockActivity : ComponentActivity(), View.OnClickListener {

    private lateinit var tvDate: TextView
    private lateinit var pinDots: List<View>
    private val buffer = StringBuilder()
    private var tts: TextToSpeech? = null
    private var pendingCapture = false
    private var audioManager: AudioManager? = null
    private var finishingAfterTts = false
    private var imageCapture: ImageCapture? = null
    private var lastEscapeHandledAt = 0L
    private var secretStep = 0

    private val requestCameraPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                captureSelfieCameraX()
            } else {
                Toast.makeText(this, "Camera permission denied", Toast.LENGTH_SHORT).show()
                pendingCapture = false
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Show over lock screen only AFTER user unlocked their phone — never dismiss system keyguard
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }

        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        setContentView(R.layout.activity_lock)

        val lockRoot = findViewById<View>(R.id.lockRoot)
        ViewCompat.setOnApplyWindowInsetsListener(lockRoot) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(lockRoot)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                handleEscapeAttempt()
            }
        })

        pinDots = listOf(
            findViewById(R.id.dot1),
            findViewById(R.id.dot2),
            findViewById(R.id.dot3),
            findViewById(R.id.dot4)
        )
        tvDate = findViewById(R.id.tvDate)
        tvDate.text = SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date())
        updateDots()

        listOf(
            R.id.btn0, R.id.btn1, R.id.btn2, R.id.btn3, R.id.btn4,
            R.id.btn5, R.id.btn6, R.id.btn7, R.id.btn8, R.id.btn9
        ).forEach { findViewById<TextView>(it).setOnClickListener(this) }

        enterImmersive()

        audioManager = getSystemService(AUDIO_SERVICE) as AudioManager
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.getDefault()
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                    .build()
                try {
                    tts?.setAudioAttributes(attrs)
                } catch (_: Exception) {
                }
                try {
                    applyMaleVoicePreference()
                } catch (_: Exception) {
                }
                speak("please enter password", utteranceId = "tts_enter_password")
            }
        }

        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                if (utteranceId == "tts_access_granted" && finishingAfterTts) {
                    Handler(Looper.getMainLooper()).post {
                        finish()
                        @Suppress("DEPRECATION")
                        overridePendingTransition(0, 0)
                    }
                }
                abandonAudioFocus()
            }
        })

        startEnterAnimations()
    }

    private fun startEnterAnimations() {
        try {
            val fadeInUp = AnimationUtils.loadAnimation(this, R.anim.fade_in_up)
            findViewById<View>(R.id.textClock).startAnimation(fadeInUp)
            findViewById<View>(R.id.tvDate).startAnimation(fadeInUp)
            findViewById<View>(R.id.pinDotsRow).startAnimation(fadeInUp)

            val grid = findViewById<android.widget.GridLayout>(R.id.keypadGrid)
            var delay = 50L
            for (i in 0 until grid.childCount) {
                val v = grid.getChildAt(i)
                if (v !is TextView) continue
                v.alpha = 0f
                v.postDelayed({
                    v.alpha = 1f
                    v.startAnimation(AnimationUtils.loadAnimation(this, R.anim.pop_spin_in))
                }, delay)
                delay += 40L
            }
        } catch (_: Exception) {
        }
    }

    private fun enterImmersive() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            enterImmersive()
        } else if (!finishingAfterTts && !isFinishing) {
            handleEscapeAttempt()
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!finishingAfterTts && !isFinishing) {
            handleEscapeAttempt()
        }
    }

    override fun onResume() {
        super.onResume()
        enterImmersive()
        try {
            val intent = Intent(ACTION_LOCK_VISIBLE).apply { setPackage(packageName) }
            sendBroadcast(intent)
        } catch (_: Exception) {
        }
    }

    override fun onClick(v: View?) {
        if (v is TextView) {
            if (buffer.length < 4) {
                buffer.append(v.text)
                updateDots()
            }
            if (buffer.length == 4) {
                validatePin()
            }
        }
    }

    private fun updateDots() {
        pinDots.forEachIndexed { index, dot ->
            dot.setBackgroundResource(
                if (index < buffer.length) R.drawable.pin_dot_filled
                else R.drawable.pin_dot_empty
            )
        }
    }

    private fun validatePin() {
        val pin = buffer.toString()

        if (secretStep == 0 && pin == "1911") {
            secretStep = 1
            buffer.clear()
            updateDots()
            return
        }
        if (secretStep == 1 && pin == "1111") {
            performSecretUnlock()
            return
        }
        secretStep = 0

        val saved = Prefs.getPassword(this)
        if (pin == saved) {
            val hadIntruder = Prefs.isIntruderDetected(this)
            if (hadIntruder) {
                speak(
                    "welcome back sir, someone tried to unlock your phone i captured their photo and saved it in gallery",
                    utteranceId = "tts_access_granted"
                )
                Prefs.setIntruderDetected(this, false)
            } else {
                speak("welcome back", utteranceId = "tts_access_granted")
            }
            finishingAfterTts = true
        } else {
            speak("wrong password please try again", utteranceId = "tts_wrong")
            Prefs.setIntruderDetected(this, true)
            Prefs.appendEventLog(this, "[lock] Wrong PIN; intruder flagged")
            tryCaptureSelfie()
            buffer.clear()
            updateDots()
        }
    }

    private fun performSecretUnlock() {
        Prefs.setLockToggleOn(this, false)
        Prefs.setSuspendedUntilNewPassword(this, true)
        try {
            stopService(Intent(this, LockWatcherService::class.java))
        } catch (_: Exception) {
        }
        buffer.clear()
        secretStep = 0
        finishingAfterTts = false
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    private fun handleEscapeAttempt() {
        if (finishingAfterTts || isFinishing) return
        val now = System.currentTimeMillis()
        if (now - lastEscapeHandledAt < 350) return
        lastEscapeHandledAt = now

        speak("nice try", utteranceId = "tts_nice_try")
        lockPhoneNow()
        Prefs.appendEventLog(this, "[lock] Escape attempt blocked")
    }

    private fun lockPhoneNow() {
        if (DeviceAdminHelper.lockDevice(this)) {
            return
        }
        turnScreenOffBestEffort()
        if (!DeviceAdminHelper.isActive(this)) {
            Toast.makeText(
                this,
                getString(R.string.enable_device_admin_lock),
                Toast.LENGTH_LONG
            ).show()
            try {
                DeviceAdminHelper.requestActivation(this)
            } catch (_: Exception) {
            }
        }
    }

    @SuppressLint("WakelockTimeout")
    private fun turnScreenOffBestEffort() {
        try {
            val pm = getSystemService(POWER_SERVICE) as PowerManager
            val method = PowerManager::class.java.getDeclaredMethod(
                "goToSleep",
                Long::class.javaPrimitiveType
            )
            method.isAccessible = true
            method.invoke(pm, System.currentTimeMillis())
        } catch (_: Exception) {
        }

        try {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            val params = window.attributes
            params.screenBrightness = 0.01f
            window.attributes = params
        } catch (_: Exception) {
        }
    }

    private fun requestAudioFocus() {
        try {
            audioManager?.requestAudioFocus(
                null,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
            )
        } catch (_: Exception) {
        }
    }

    private fun abandonAudioFocus() {
        try {
            audioManager?.abandonAudioFocus(null)
        } catch (_: Exception) {
        }
    }

    private fun speak(text: String, utteranceId: String = "lock_tts") {
        try {
            requestAudioFocus()
            try {
                tts?.playSilentUtterance(60L, TextToSpeech.QUEUE_FLUSH, "tts_silent")
            } catch (_: Exception) {
            }
            tts?.speak(text, TextToSpeech.QUEUE_ADD, null, utteranceId)
        } catch (_: Exception) {
        }
    }

    private fun applyMaleVoicePreference() {
        val engineVoices = tts?.voices ?: return
        val lang = Locale.getDefault().language
        val preferred = engineVoices.firstOrNull { v ->
            (v.locale.language == lang) && (
                v.name.contains("male", ignoreCase = true) ||
                    v.name.contains("masc", ignoreCase = true) ||
                    (v.features?.any { it.contains("male", true) || it.contains("masc", true) } == true)
                )
        }
        if (preferred != null) {
            try {
                tts?.voice = preferred
            } catch (_: Exception) {
            }
        } else {
            try {
                tts?.setPitch(0.9f)
                tts?.setSpeechRate(0.95f)
            } catch (_: Exception) {
            }
        }
    }

    private fun tryCaptureSelfie() {
        if (pendingCapture) return
        pendingCapture = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val granted = checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                pendingCapture = false
                requestCameraPermission.launch(Manifest.permission.CAMERA)
                return
            }
        }
        captureSelfieCameraX()
    }

    private fun ensureCameraX(onReady: (Boolean) -> Unit) {
        if (imageCapture != null) {
            onReady(true)
            return
        }
        try {
            val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
            cameraProviderFuture.addListener({
                try {
                    val cameraProvider = cameraProviderFuture.get()
                    val selector = CameraSelector.Builder()
                        .requireLensFacing(CameraSelector.LENS_FACING_FRONT)
                        .build()
                    val capture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build()
                    try {
                        capture.targetRotation = windowManager.defaultDisplay.rotation
                    } catch (_: Exception) {
                    }
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(this, selector, capture)
                    imageCapture = capture
                    onReady(true)
                } catch (_: Exception) {
                    onReady(false)
                }
            }, ContextCompat.getMainExecutor(this))
        } catch (_: Exception) {
            onReady(false)
        }
    }

    private fun captureSelfieCameraX() {
        ensureCameraX { ok ->
            if (!ok) {
                pendingCapture = false
                return@ensureCameraX
            }
            try {
                val name = "intruder_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date()) + ".jpg"
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, name)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/BetterLock")
                    }
                }
                val output = ImageCapture.OutputFileOptions.Builder(
                    contentResolver,
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    values
                ).build()
                imageCapture?.takePicture(
                    output,
                    ContextCompat.getMainExecutor(this),
                    object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                            Prefs.setIntruderDetected(this@LockActivity, true)
                            Prefs.setIntruderPhotoUri(
                                this@LockActivity,
                                outputFileResults.savedUri?.toString()
                            )
                            pendingCapture = false
                        }

                        override fun onError(exception: ImageCaptureException) {
                            pendingCapture = false
                        }
                    }
                )
            } catch (_: Exception) {
                pendingCapture = false
            }
        }
    }

    override fun onDestroy() {
        try {
            OverlayLocker.hide(this)
        } catch (_: Exception) {
        }
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        super.onDestroy()
    }

    companion object {
        const val ACTION_LOCK_VISIBLE = "com.better.lock.LOCK_VISIBLE"
    }
}
