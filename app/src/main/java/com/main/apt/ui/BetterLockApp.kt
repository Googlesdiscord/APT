package com.main.apt.ui

import android.Manifest
import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.provider.MediaStore
import android.provider.Settings
import android.view.ViewGroup
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.BatteryFull
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aptv2.recording.RecordingPhase
import com.aptv2.ui.RecordedVideo
import com.aptv2.ui.RecordingViewModel
import com.better.lock.DeviceAdminHelper
import com.better.lock.LockWatcherService
import com.better.lock.PermissionsHelper
import com.better.lock.Prefs
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.text.DateFormat
import java.util.Date
import kotlin.math.sin

private enum class AppScreen { HOME, CAMERA, SECURITY, FILES, PLAYER }
@Composable
fun BetterLockApp(viewModel: RecordingViewModel = viewModel()) {
    val context = LocalContext.current
    val activity = context.findActivity()
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val prefs = remember(context) { context.getSharedPreferences(AppThemePreferences.FILE_NAME, Context.MODE_PRIVATE) }
    var themeId by rememberSaveable { mutableStateOf(AppThemePreferences.themeId(context)) }
    var appearance by rememberSaveable {
        mutableStateOf(AppThemePreferences.appearance(context))
    }
    var screen by rememberSaveable { mutableStateOf(AppScreen.HOME) }
    var themeSheetOpen by rememberSaveable { mutableStateOf(false) }
    var lockEnabled by remember { mutableStateOf(Prefs.isLockToggleOn(context)) }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var newPassword by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var recordingPermissionsGranted by remember { mutableStateOf(hasRecordingPermissions(context)) }
    var batteryOptimizationIgnored by remember { mutableStateOf(isBatteryOptimizationIgnored(context)) }
    var pendingLockEnable by remember { mutableStateOf(false) }
    var pendingRecordingStart by remember { mutableStateOf(false) }
    var selectedPath by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<RecordedVideo?>(null) }
    var pendingGalleryExport by remember { mutableStateOf<RecordedVideo?>(null) }

    val recording by viewModel.recordingState.collectAsStateWithLifecycle()
    val recordings by viewModel.recordings.collectAsStateWithLifecycle()
    val filesMessage by viewModel.filesMessage.collectAsStateWithLifecycle()

    fun showMessage(message: String) {
        scope.launch { snackbar.showSnackbar(message) }
    }

    fun exportVideoToGallery(video: RecordedVideo) {
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { copyRecordingToGallery(context, video) }
            }
            result.onSuccess { showMessage("Video saved to your phone’s Movies/APT folder") }
                .onFailure { showMessage("Could not save video: ${it.localizedMessage ?: "storage error"}") }
        }
    }

    val legacyGalleryPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val video = pendingGalleryExport
        pendingGalleryExport = null
        if (granted && video != null) exportVideoToGallery(video)
        else if (!granted) showMessage("Storage permission is needed to save videos on this Android version")
    }

    fun requestGalleryExport(video: RecordedVideo) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            !isPermissionGranted(context, Manifest.permission.WRITE_EXTERNAL_STORAGE)
        ) {
            pendingGalleryExport = video
            legacyGalleryPermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else exportVideoToGallery(video)
    }

    fun completeLockSetup() {
        pendingLockEnable = false
        Prefs.setLockToggleOn(context, true)
        Prefs.setSuspendedUntilNewPassword(context, false)
        lockEnabled = true
        showMessage("Better Lock enabled")
        if (!DeviceAdminHelper.isActive(context) && activity != null) {
            showMessage("Enable device admin if you want escape attempts to lock the phone")
            runCatching { DeviceAdminHelper.requestActivation(activity) }
        }
    }

    val overlayPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (pendingLockEnable) {
            if (PermissionsHelper.canDrawOverlays(context)) completeLockSetup()
            else {
                pendingLockEnable = false
                showMessage("Display over other apps permission is required for Better Lock")
            }
        }
    }

    val lockPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        if (pendingLockEnable) {
            if (results.values.all { it } && results.isNotEmpty()) {
                if (PermissionsHelper.canDrawOverlays(context)) completeLockSetup()
                else {
                    val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                    runCatching { overlayPermissionLauncher.launch(intent) }
                        .onFailure { pendingLockEnable = false; showMessage("Could not open overlay permission settings") }
                }
            }
            else {
                pendingLockEnable = false
                showMessage("Camera and notification permissions are required for Better Lock")
            }
        }
    }

    fun continueLockSetup() {
        val runtimeMissing = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !isPermissionGranted(context, Manifest.permission.POST_NOTIFICATIONS)) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
            if (!isPermissionGranted(context, Manifest.permission.CAMERA)) add(Manifest.permission.CAMERA)
        }
        if (runtimeMissing.isNotEmpty()) {
            lockPermissionLauncher.launch(runtimeMissing.toTypedArray())
        } else if (!PermissionsHelper.canDrawOverlays(context)) {
            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
            runCatching { overlayPermissionLauncher.launch(intent) }
                .onFailure { pendingLockEnable = false; showMessage("Could not open overlay permission settings") }
        } else completeLockSetup()
    }

    val recordingPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        recordingPermissionsGranted = hasRecordingPermissions(context)
        if (pendingRecordingStart) {
            pendingRecordingStart = false
            if (recordingPermissionsGranted) viewModel.startRecording()
            else showMessage("Camera, microphone, and notification permissions are required to record")
        } else if (results.values.any { !it }) {
            showMessage("Some permissions were denied")
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                lockEnabled = Prefs.isLockToggleOn(context)
                recordingPermissionsGranted = hasRecordingPermissions(context)
                batteryOptimizationIgnored = isBatteryOptimizationIgnored(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(lockEnabled, Prefs.isLockEnabled(context)) {
        val enabledAndReady = lockEnabled && Prefs.isLockEnabled(context) && PermissionsHelper.allGranted(context)
        if (enabledAndReady) {
            val intent = Intent(context, LockWatcherService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ContextCompat.startForegroundService(context, intent)
            else context.startService(intent)
        } else context.stopService(Intent(context, LockWatcherService::class.java))
    }

    LaunchedEffect(screen, recording.phase) {
        if (screen == AppScreen.FILES || recording.phase == RecordingPhase.IDLE) viewModel.refreshRecordings()
    }

    BackHandler(enabled = themeSheetOpen || screen != AppScreen.HOME) {
        if (themeSheetOpen) themeSheetOpen = false
        else screen = when (screen) {
            AppScreen.PLAYER -> AppScreen.FILES
            AppScreen.FILES, AppScreen.CAMERA, AppScreen.SECURITY -> AppScreen.HOME
            AppScreen.HOME -> AppScreen.HOME
        }
    }

    val glassPhase = if (appearance == AppAppearance.GLASS) {
        val motionAllowed = remember(context) {
            runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f }
                .getOrDefault(true)
        }
        if (motionAllowed) {
            val transition = rememberInfiniteTransition(label = "liquid-glass-water")
            val phase by transition.animateFloat(
                initialValue = 0f,
                targetValue = (Math.PI * 2).toFloat(),
                animationSpec = infiniteRepeatable(tween(12_000, easing = LinearEasing), RepeatMode.Restart),
                label = "water-flow-phase"
            )
            phase
        } else 0f
    } else 0f

    BetterLockTheme(themeId, appearance) {
        val colors = appPalette
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbar) }
        ) { insetPadding ->
            Column(
                modifier = Modifier.fillMaxSize().padding(insetPadding).drawBehind {
                    drawRect(Brush.linearGradient(colors.backdrop))
                    if (appearance == AppAppearance.GLASS && glassPhase != 0f) {
                        drawLiquidGlassFlow(colors.accent, glassPhase)
                    }
                }
            ) {
                if (screen != AppScreen.PLAYER) {
                    AppHeader(
                        screen = screen,
                        onBack = { screen = AppScreen.HOME },
                        onOpenThemeStudio = { themeSheetOpen = true }
                    )
                }
                when (screen) {
                    AppScreen.HOME -> HomeScreen(
                        onOpenCamera = { screen = AppScreen.CAMERA },
                        onOpenSecurity = { screen = AppScreen.SECURITY }
                    )
                    AppScreen.CAMERA -> CameraScreen(
                        recording = recording,
                        permissionsGranted = recordingPermissionsGranted,
                        batteryOptimizationIgnored = batteryOptimizationIgnored,
                        latestRecording = recordings.firstOrNull(),
                        onOpenFiles = { screen = AppScreen.FILES; viewModel.refreshRecordings() },
                        onSaveLatestToGallery = { video -> requestGalleryExport(video) },
                        onToggleRecording = {
                            when (recording.phase) {
                                RecordingPhase.RECORDING, RecordingPhase.STARTING -> viewModel.stopRecording()
                                RecordingPhase.STOPPING -> Unit
                                RecordingPhase.IDLE -> {
                                    val missing = requiredRecordingPermissions(context).filterNot { isPermissionGranted(context, it) }
                                    if (missing.isEmpty()) viewModel.startRecording()
                                    else {
                                        pendingRecordingStart = true
                                        recordingPermissionLauncher.launch(missing.toTypedArray())
                                    }
                                }
                            }
                        },
                        onOpenBatterySettings = {
                            runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                                .onFailure { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
                        }
                    )
                    AppScreen.SECURITY -> SecurityScreen(
                        lockEnabled = lockEnabled,
                        passwordVisible = passwordVisible,
                        newPassword = newPassword,
                        confirmPassword = confirmPassword,
                        onPasswordVisibleChange = { passwordVisible = it },
                        onNewPasswordChange = { newPassword = it; confirmPassword = "" },
                        onConfirmPasswordChange = { confirmPassword = it },
                        onLockToggle = { enabled ->
                            if (!enabled) {
                                pendingLockEnable = false
                                lockEnabled = false
                                Prefs.setLockToggleOn(context, false)
                                context.stopService(Intent(context, LockWatcherService::class.java))
                                showMessage("Better Lock disabled")
                            } else {
                                pendingLockEnable = true
                                continueLockSetup()
                            }
                        },
                        onSavePassword = {
                            when {
                                newPassword.length != 4 || !newPassword.all(Char::isDigit) -> showMessage("PIN must be exactly 4 digits")
                                newPassword != confirmPassword -> showMessage("PINs do not match")
                                else -> {
                                    Prefs.setPassword(context, newPassword)
                                    Prefs.setSuspendedUntilNewPassword(context, false)
                                    newPassword = ""
                                    confirmPassword = ""
                                    showMessage("PIN saved")
                                }
                            }
                        },
                    )
                    AppScreen.FILES -> FilesScreen(
                        files = recordings,
                        message = filesMessage,
                        onRefresh = viewModel::refreshRecordings,
                        onOpen = { video -> selectedPath = video.path; screen = AppScreen.PLAYER },
                        onDelete = { pendingDelete = it },
                        onSaveToGallery = { requestGalleryExport(it) }
                    )
                    AppScreen.PLAYER -> {
                        val video = recordings.firstOrNull { it.path == selectedPath }
                        if (video == null) EmptyPlayerScreen(onBack = { screen = AppScreen.FILES })
                        else PlayerScreen(video = video, onBack = { screen = AppScreen.FILES })
                    }
                }
            }
        }

        if (themeSheetOpen) {
            ThemeStudioSheet(
                themeId = themeId,
                appearance = appearance,
                onAppearanceChange = {
                    appearance = it
                    prefs.edit().putString(AppThemePreferences.APPEARANCE_KEY, it.id).apply()
                },
                onThemeChange = {
                    themeId = it
                    prefs.edit().putString(AppThemePreferences.THEME_KEY, it).apply()
                },
                onClose = { themeSheetOpen = false }
            )
        }

        pendingDelete?.let { video ->
            AlertDialog(
                onDismissRequest = { pendingDelete = null },
                title = { Text("Delete recording?") },
                text = { Text("${video.fileName} will be permanently removed from private storage.") },
                confirmButton = {
                    TextButton(onClick = { viewModel.deleteRecording(video.path); pendingDelete = null }) { Text("Delete") }
                },
                dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } },
                containerColor = colors.surface
            )
        }
    }
}

@Composable
private fun AppHeader(screen: AppScreen, onBack: () -> Unit, onOpenThemeStudio: () -> Unit) {
    val colors = appPalette
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (screen != AppScreen.HOME) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp).background(colors.surface, RoundedCornerShape(16.dp))) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back to home", tint = colors.primary)
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            val isHome = screen == AppScreen.HOME
            Text(
                when (screen) {
                    AppScreen.HOME -> "PRIVACY SUITE"
                    AppScreen.CAMERA, AppScreen.FILES, AppScreen.PLAYER -> "CAMERA"
                    AppScreen.SECURITY -> "SECURITY"
                },
                color = colors.accent, fontSize = 11.sp, letterSpacing = 2.2.sp, fontWeight = FontWeight.Bold
            )
            Text(
                when (screen) {
                    AppScreen.HOME, AppScreen.SECURITY -> "Better Lock"
                    AppScreen.CAMERA -> "Discreet Recorder"
                    AppScreen.FILES -> "Your recordings"
                    AppScreen.PLAYER -> "Recording"
                },
                style = (if (isHome) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall).copy(
                    brush = Brush.linearGradient(listOf(colors.accent, lerp(colors.accent, colors.primary, .42f)))
                ),
                color = colors.primary,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(
            onClick = onOpenThemeStudio,
            modifier = Modifier.size(48.dp).background(colors.surface, RoundedCornerShape(16.dp))
        ) { Icon(Icons.Outlined.Palette, contentDescription = "Open Theme Studio", tint = colors.accent) }
    }
}

@Composable
private fun HomeScreen(onOpenCamera: () -> Unit, onOpenSecurity: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        FeatureCard(
            icon = Icons.Outlined.CameraAlt,
            title = "Rec",
            subtitle = "Record videos discreetly without letting anyone know",
            onClick = onOpenCamera
        )
        FeatureCard(
            icon = Icons.Outlined.Lock,
            title = "Lock",
            subtitle = "Additional security for your phone",
            onClick = onOpenSecurity
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun FeatureCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val colors = appPalette
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(144.dp),
        shape = RoundedCornerShape(28.dp),
        color = Color.Transparent,
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.border)
    ) {
        Row(Modifier.fillMaxWidth().background(Brush.linearGradient(colors.surfaceTones), RoundedCornerShape(28.dp)).padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(58.dp).background(colors.elevated, RoundedCornerShape(20.dp)), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(25.dp))
            }
            Column(Modifier.weight(1f).padding(start = 16.dp, end = 6.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge.copy(brush = Brush.linearGradient(listOf(colors.accent, lerp(colors.accent, colors.primary, .38f)))), fontWeight = FontWeight.ExtraBold)
                Text(subtitle, color = lerp(colors.secondary, colors.accent, .12f), style = MaterialTheme.typography.bodyMedium)
            }
            Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = colors.secondary)
        }
    }
}

@Composable
private fun CameraScreen(
    recording: com.aptv2.recording.RecordingUiState,
    permissionsGranted: Boolean,
    batteryOptimizationIgnored: Boolean,
    latestRecording: RecordedVideo?,
    onOpenFiles: () -> Unit,
    onSaveLatestToGallery: (RecordedVideo) -> Unit,
    onToggleRecording: () -> Unit,
    onOpenBatterySettings: () -> Unit
) {
    val colors = appPalette
    val isActive = recording.phase == RecordingPhase.STARTING || recording.phase == RecordingPhase.RECORDING || recording.phase == RecordingPhase.STOPPING
    var now by remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
    LaunchedEffect(recording.startedAtElapsedRealtime, recording.phase) {
        while (recording.phase == RecordingPhase.RECORDING || recording.phase == RecordingPhase.STOPPING) {
            now = android.os.SystemClock.elapsedRealtime()
            delay(1000)
        }
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        val warningColor = if (colors.background.luminance() > .5f) Color(0xFFB42318) else Color(0xFFFF8795)
        Surface(shape = RoundedCornerShape(20.dp), color = colors.surface, border = androidx.compose.foundation.BorderStroke(1.dp, warningColor.copy(alpha = .58f))) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("UNINSTALL WARNING", color = warningColor, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                Text(
                    "Uninstalling APT permanently deletes recordings saved only inside the app. Save videos to your phone’s gallery to keep them.",
                    color = colors.primary, fontSize = 13.sp, lineHeight = 19.sp
                )
            }
        }
        FeatureCard(Icons.Outlined.FolderOpen, "View Media", "Browse and manage your past recordings", onOpenFiles)
        latestRecording?.let { video ->
            Button(
                onClick = { onSaveLatestToGallery(video) },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(17.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
            ) {
                Icon(Icons.Outlined.FolderOpen, contentDescription = null)
                Spacer(Modifier.width(9.dp))
                Text("SAVE LATEST VIDEO TO GALLERY", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, letterSpacing = .7.sp)
            }
        }
        Surface(
            onClick = onToggleRecording,
            enabled = recording.phase != RecordingPhase.STOPPING,
            modifier = Modifier.fillMaxWidth().height(136.dp),
            shape = RoundedCornerShape(28.dp), color = colors.surface,
            border = androidx.compose.foundation.BorderStroke(1.dp, colors.border)
        ) {
            Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(56.dp).background(colors.elevated, RoundedCornerShape(20.dp)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Videocam, contentDescription = null, tint = colors.accent, modifier = Modifier.size(25.dp))
                    Box(Modifier.align(Alignment.TopEnd).padding(10.dp).size(7.dp).background(Color(0xFFFF5368), CircleShape))
                }
                Column(Modifier.weight(1f).padding(start = 16.dp, end = 6.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        when (recording.phase) {
                            RecordingPhase.RECORDING -> "Stop Recording"
                            RecordingPhase.STARTING -> "Starting camera…"
                            RecordingPhase.STOPPING -> "Saving video…"
                            RecordingPhase.IDLE -> "Start Recording"
                        },
                        color = colors.primary, fontSize = 18.sp, fontWeight = FontWeight.Bold
                    )
                    Text(
                        when (recording.phase) {
                            RecordingPhase.RECORDING -> "Recording is active. Tap to stop."
                            RecordingPhase.STARTING -> "Preparing the rear camera"
                            RecordingPhase.STOPPING -> "Finishing and saving the video"
                            RecordingPhase.IDLE -> "Capture a new video discreetly"
                        },
                        color = colors.secondary, fontSize = 13.sp, lineHeight = 19.sp
                    )
                }
                if (recording.phase == RecordingPhase.STARTING || recording.phase == RecordingPhase.STOPPING) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = colors.accent)
                } else Icon(
                    if (recording.phase == RecordingPhase.RECORDING) Icons.Outlined.Close else Icons.Outlined.ChevronRight,
                    contentDescription = null, tint = if (recording.phase == RecordingPhase.RECORDING) colors.accent else colors.secondary
                )
            }
        }
        if (isActive) {
            val elapsed = ((now - (recording.startedAtElapsedRealtime ?: now)).coerceAtLeast(0L) / 1000L)
            Surface(shape = RoundedCornerShape(18.dp), color = colors.elevated, border = androidx.compose.foundation.BorderStroke(1.dp, colors.border)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).background(Color(0xFFFF5368), CircleShape))
                    Text("  Recording active", Modifier.weight(1f), color = colors.primary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("%02d:%02d".format(elapsed / 60, elapsed % 60), color = colors.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        recording.message?.let { message ->
            Text(message, color = colors.secondary, fontSize = 12.sp, lineHeight = 17.sp)
        }
        if (!permissionsGranted && !isActive) {
            Surface(shape = RoundedCornerShape(20.dp), color = colors.elevated) {
                Text("Recording permissions are requested when you start a recording.", Modifier.padding(16.dp), color = colors.secondary, fontSize = 13.sp)
            }
        }
        Surface(shape = RoundedCornerShape(20.dp), color = colors.surface, border = androidx.compose.foundation.BorderStroke(1.dp, colors.border)) {
            Row(Modifier.fillMaxWidth().clickable(onClick = onOpenBatterySettings).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.BatteryFull, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("Battery setting", color = colors.primary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(
                        if (batteryOptimizationIgnored) "Android reports optimization is disabled" else "Android reports optimization is active",
                        color = colors.secondary, fontSize = 11.sp
                    )
                }
                Text("OPEN", color = colors.accent, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp)
            }
        }
        Text("Videos stay in this app’s private storage and are not added to your photo gallery.", color = colors.secondary, fontSize = 12.sp, lineHeight = 18.sp)
    }
}

@Composable
private fun SecurityScreen(
    lockEnabled: Boolean,
    passwordVisible: Boolean,
    newPassword: String,
    confirmPassword: String,
    onPasswordVisibleChange: (Boolean) -> Unit,
    onNewPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onLockToggle: (Boolean) -> Unit,
    onSavePassword: () -> Unit
) {
    val colors = appPalette
    val confirmationMismatch = confirmPassword.isNotEmpty() && newPassword.isNotEmpty() && !newPassword.startsWith(confirmPassword)
    val passwordsMatch = newPassword.length == 4 && confirmPassword.length == 4 && newPassword == confirmPassword
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Surface(shape = RoundedCornerShape(28.dp), color = colors.surface, border = androidx.compose.foundation.BorderStroke(1.dp, colors.border)) {
            Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(64.dp).background(colors.elevated, RoundedCornerShape(21.dp)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Security, contentDescription = null, tint = colors.accent, modifier = Modifier.size(28.dp))
                }
                Column(Modifier.weight(1f).padding(start = 16.dp)) {
                    Text("Better lock", color = colors.primary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(if (lockEnabled) "On" else "Off", color = if (lockEnabled) colors.accent else colors.secondary, fontSize = 14.sp)
                }
                Switch(checked = lockEnabled, onCheckedChange = onLockToggle)
            }
        }
        Surface(shape = RoundedCornerShape(28.dp), color = colors.surface, border = androidx.compose.foundation.BorderStroke(1.dp, colors.border)) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("SET NEW PASSWORD", Modifier.weight(1f), color = colors.accent, fontSize = 12.sp, letterSpacing = 1.7.sp, fontWeight = FontWeight.ExtraBold)
                    IconButton(onClick = { onPasswordVisibleChange(!passwordVisible) }) {
                        Icon(if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, contentDescription = if (passwordVisible) "Hide password" else "Show password", tint = colors.accent)
                    }
                }
                PinField("New password", newPassword, passwordVisible, onNewPasswordChange)
                PinField("Confirm password", confirmPassword, passwordVisible, onConfirmPasswordChange)
                if (confirmationMismatch) {
                    Text(
                        "Passwords don’t match. Re-enter the confirmation PIN.",
                        color = if (colors.background.luminance() > .5f) Color(0xFFB42318) else Color(0xFFFF7C86),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Button(
                    onClick = onSavePassword,
                    enabled = passwordsMatch,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) {
                    Icon(Icons.Outlined.Check, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("SAVE PASSWORD", fontWeight = FontWeight.ExtraBold, letterSpacing = 1.3.sp, fontSize = 13.sp)
                }
                Text("Use a 4 digit PIN for the second lock.", color = colors.secondary, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun PinField(label: String, value: String, visible: Boolean, onValueChange: (String) -> Unit) {
    val colors = appPalette
    OutlinedTextField(
        value = value,
        onValueChange = { typed -> onValueChange(typed.filter(Char::isDigit).take(4)) },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label, color = colors.secondary) },
        placeholder = { Text("••••", color = colors.secondary) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        shape = CircleShape
    )
}

@Composable
private fun FilesScreen(
    files: List<RecordedVideo>,
    message: String?,
    onRefresh: () -> Unit,
    onOpen: (RecordedVideo) -> Unit,
    onDelete: (RecordedVideo) -> Unit,
    onSaveToGallery: (RecordedVideo) -> Unit
) {
    val colors = appPalette
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onRefresh) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, tint = colors.accent)
                Text("Refresh", color = colors.accent)
            }
        }
        if (!message.isNullOrBlank()) Text(message, Modifier.padding(horizontal = 4.dp, vertical = 6.dp), color = colors.secondary, fontSize = 12.sp)
        if (files.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No recordings yet", color = colors.secondary)
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
                items(items = files, key = { it.path }, contentType = { "recording" }) { video ->
                    RecordingFileCard(
                        video,
                        onOpen = { onOpen(video) },
                        onDelete = { onDelete(video) },
                        onSaveToGallery = { onSaveToGallery(video) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RecordingFileCard(video: RecordedVideo, onOpen: () -> Unit, onDelete: () -> Unit, onSaveToGallery: () -> Unit) {
    val colors = appPalette
    Surface(shape = RoundedCornerShape(22.dp), color = colors.surface, border = androidx.compose.foundation.BorderStroke(1.dp, colors.border)) {
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, top = 12.dp, end = 6.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).clickable(onClick = onOpen), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).background(colors.elevated, RoundedCornerShape(15.dp)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = "Play ${video.fileName}", tint = colors.accent)
                }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(video.fileName, color = colors.primary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${formatDuration(video.durationMs)} · ${formatFileSize(video.sizeBytes)}", color = colors.secondary, fontSize = 12.sp)
                    Text(formatDate(video.modifiedAt), color = colors.secondary, fontSize = 11.sp)
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                TextButton(onClick = onSaveToGallery) {
                    Text("DOWNLOAD", color = colors.accent, fontWeight = FontWeight.ExtraBold, fontSize = 9.sp, letterSpacing = .3.sp, maxLines = 1)
                }
                IconButton(onClick = onDelete) { Icon(Icons.Outlined.Delete, contentDescription = "Delete ${video.fileName}", tint = colors.secondary) }
            }
        }
    }
}

@Composable
private fun PlayerScreen(video: RecordedVideo, onBack: () -> Unit) {
    val colors = appPalette
    var player by remember(video.path) { mutableStateOf<VideoView?>(null) }
    DisposableEffect(video.path) {
        onDispose { player?.stopPlayback() }
    }
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back to recordings", tint = colors.primary) }
            Text(video.fileName, Modifier.weight(1f), color = colors.primary, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
        }
        AndroidView(
            modifier = Modifier.fillMaxWidth().weight(1f),
            factory = { context ->
                VideoView(context).apply {
                    player = this
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    setVideoURI(Uri.fromFile(File(video.path)))
                    setMediaController(MediaController(context).also { it.setAnchorView(this) })
                    setOnPreparedListener { it.isLooping = false; start() }
                }
            },
            update = { view ->
                if (view.tag != video.path) {
                    view.tag = video.path
                    view.setVideoURI(Uri.fromFile(File(video.path)))
                    view.start()
                }
            }
        )
        Text("Saved privately on this device", color = colors.secondary, fontSize = 12.sp)
    }
}

@Composable
private fun EmptyPlayerScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("This recording is no longer available.", color = appPalette.primary)
        TextButton(onClick = onBack) { Text("Back to recordings") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThemeStudioSheet(
    themeId: String,
    appearance: AppAppearance,
    onAppearanceChange: (AppAppearance) -> Unit,
    onThemeChange: (String) -> Unit,
    onClose: () -> Unit
) {
    val colors = appPalette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var paletteExpanded by rememberSaveable { mutableStateOf(appearance == AppAppearance.DARK || appearance == AppAppearance.LIGHT) }
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = sheetState,
        // Keep the modal opaque: transparent glass here lets the live screen bleed through text.
        containerColor = if (colors.glass) Color(0xF2040B0E) else colors.background,
        contentColor = colors.primary,
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("APPEARANCE", color = colors.accent, fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                    Text("Theme Studio", color = colors.primary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
                IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, contentDescription = "Close Theme Studio", tint = colors.secondary) }
            }
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppearanceButton("Dark", appearance == AppAppearance.DARK) {
                    onAppearanceChange(AppAppearance.DARK)
                    paletteExpanded = true
                }
                AppearanceButton("Light", appearance == AppAppearance.LIGHT) {
                    onAppearanceChange(AppAppearance.LIGHT)
                    paletteExpanded = true
                }
                AppearanceButton("Liquid Glass", appearance == AppAppearance.GLASS) {
                    onAppearanceChange(AppAppearance.GLASS)
                    paletteExpanded = false
                }
                AppearanceButton("Samsung B&W", appearance == AppAppearance.MONO) {
                    onAppearanceChange(AppAppearance.MONO)
                    paletteExpanded = false
                }
            }
            val selectedName = AppThemes.firstOrNull { it.id == themeId }?.name ?: AppThemes.first().name
            Surface(
                onClick = { if (appearance != AppAppearance.MONO) paletteExpanded = !paletteExpanded },
                enabled = appearance != AppAppearance.MONO,
                modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
                shape = RoundedCornerShape(18.dp), color = colors.elevated,
                border = androidx.compose.foundation.BorderStroke(1.dp, colors.border)
            ) {
                Column(Modifier.padding(horizontal = 15.dp, vertical = 13.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(22.dp).background(Brush.linearGradient(listOf(AppThemes.first { it.id == themeId }.accent, colors.accent)), CircleShape))
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(if (appearance == AppAppearance.MONO) "MONOCHROME" else "COLOR PALETTE", color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp)
                            Text(if (appearance == AppAppearance.MONO) "Palette is locked in monochrome" else selectedName, color = colors.secondary, fontSize = 12.sp)
                        }
                        if (appearance != AppAppearance.MONO) Icon(Icons.Outlined.ChevronRight, contentDescription = if (paletteExpanded) "Collapse palettes" else "Expand palettes", tint = colors.accent, modifier = Modifier.size(20.dp))
                    }
                    if (paletteExpanded && appearance != AppAppearance.MONO) {
                        Spacer(Modifier.height(12.dp))
                        listOf("BOLD & CLASSIC", "VIBRANT & ELEGANT").forEach { group ->
                            Text(group, Modifier.padding(top = 8.dp, bottom = 6.dp), color = colors.secondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
                            AppThemes.filter { it.group == group }.forEach { theme ->
                                Row(
                                    Modifier.fillMaxWidth().height(48.dp).clickable { onThemeChange(theme.id) }.padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(Modifier.size(20.dp).background(Brush.linearGradient(listOf(theme.accent.copy(alpha = .45f), theme.accent, colors.primary.copy(alpha = .3f))), CircleShape))
                                    Text(theme.name, Modifier.weight(1f).padding(start = 12.dp), color = colors.primary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    if (themeId == theme.id) Icon(Icons.Outlined.Check, contentDescription = "Selected", tint = colors.accent, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppearanceButton(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = appPalette
    Surface(onClick = onClick, modifier = Modifier.height(44.dp), shape = RoundedCornerShape(15.dp), color = if (selected) colors.surface else colors.input, border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) colors.accent else colors.border)) {
        Box(Modifier.padding(horizontal = 13.dp), contentAlignment = Alignment.Center) {
            Text(label, color = if (selected) colors.primary else colors.secondary, fontSize = 12.sp, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold, maxLines = 1)
        }
    }
}

private val RecordingPermissionList: List<String>
    get() = buildList {
        add(Manifest.permission.CAMERA)
        add(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
    }

private fun requiredRecordingPermissions(context: Context): List<String> = RecordingPermissionList.filterNot { isPermissionGranted(context, it) }

private fun hasRecordingPermissions(context: Context): Boolean = requiredRecordingPermissions(context).isEmpty()

private fun isPermissionGranted(context: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == android.content.pm.PackageManager.PERMISSION_GRANTED

private fun isBatteryOptimizationIgnored(context: Context): Boolean = runCatching {
    val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    powerManager.isIgnoringBatteryOptimizations(context.packageName)
}.getOrDefault(false)

private fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun formatDuration(durationMs: Long): String {
    val seconds = (durationMs / 1000).coerceAtLeast(0)
    return "%d:%02d".format(seconds / 60, seconds % 60)
}

private fun formatDate(timestamp: Long): String = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(timestamp))

private fun formatFileSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> "%.0f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}

private fun DrawScope.drawLiquidGlassFlow(accent: Color, phase: Float) {
    val width = size.width
    val height = size.height
    if (width <= 0f || height <= 0f) return

    val cyan = androidx.compose.ui.graphics.lerp(Color(0xFF149BB8), accent, .38f)
    val deepTeal = androidx.compose.ui.graphics.lerp(Color(0xFF0B5263), accent, .24f)
    val blobs = listOf(
        Triple(Offset(width * (.18f + .08f * sin(phase)), height * (.15f + .05f * sin(phase * .72f))), maxOf(width, height) * .48f, Color(0xFF0D7A94)),
        Triple(Offset(width * (.78f + .11f * sin(phase + 1.6f)), height * (.73f + .06f * sin(phase + 2.1f))), maxOf(width, height) * .54f, cyan),
        Triple(Offset(width * (.43f + .07f * sin(phase + 3.7f)), height * (.47f + .05f * sin(phase + .8f))), maxOf(width, height) * .39f, deepTeal)
    )
    blobs.forEach { (center, radius, color) ->
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(color.copy(alpha = .52f), color.copy(alpha = .24f), color.copy(alpha = .07f), Color.Transparent),
                center = center,
                radius = radius
            ),
            radius = radius,
            center = center
        )
    }
}

private fun copyRecordingToGallery(context: Context, video: RecordedVideo) {
    val source = File(video.path)
    require(source.isFile) { "Recording no longer exists" }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, video.fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/APT")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Could not create a gallery item")
        try {
            val output = context.contentResolver.openOutputStream(uri)
                ?: throw IOException("Could not open the gallery item")
            output.use { stream -> source.inputStream().use { input -> input.copyTo(stream) } }
            val published = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            context.contentResolver.update(uri, published, null, null)
        } catch (error: Exception) {
            context.contentResolver.delete(uri, null, null)
            throw error
        }
    } else {
        @Suppress("DEPRECATION")
        val movies = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
        val directory = File(movies, "APT")
        if (!directory.exists() && !directory.mkdirs()) throw IOException("Could not create the Movies/APT folder")
        val baseName = video.fileName.removeSuffix(".mp4")
        var destination = File(directory, video.fileName)
        var copyIndex = 2
        while (destination.exists()) {
            destination = File(directory, "${baseName}_$copyIndex.mp4")
            copyIndex++
        }
        source.inputStream().use { input -> destination.outputStream().use { input.copyTo(it) } }
        MediaScannerConnection.scanFile(context, arrayOf(destination.absolutePath), arrayOf("video/mp4"), null)
    }
}
