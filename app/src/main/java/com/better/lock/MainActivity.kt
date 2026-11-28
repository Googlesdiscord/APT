package com.better.lock

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.text.method.DigitsKeyListener
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import android.graphics.drawable.Drawable
import android.media.AudioAttributes
import android.media.AudioManager

class MainActivity : ComponentActivity() {
    private lateinit var tvStatus: TextView
    private lateinit var tvLockStatus: TextView
    private lateinit var tvSupport: TextView
    private lateinit var etNew: EditText
    private lateinit var etConfirm: EditText
    private lateinit var btnSave: Button
    private lateinit var switchEnable: Switch
    private lateinit var btnToggleVisibility: ImageButton
    private lateinit var cardToggle: LinearLayout
    private var passwordsVisible = false
    private var requestingPermissions = false
    private var pendingEnableLockAfterPermissions = false
    private var suppressSwitchListener = false

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
            requestingPermissions = false
            onPermissionStepFinished()
        }

    private val cameraPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
            requestingPermissions = false
            onPermissionStepFinished()
        }

    private val overlaySettingsLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            requestingPermissions = false
            onPermissionStepFinished()
        }

    private fun toggleWatcherService(enable: Boolean) {
        val service = Intent(this, LockWatcherService::class.java)
        if (enable) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(this, service)
            } else {
                startService(service)
            }
        } else {
            stopService(service)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        etNew = findViewById(R.id.etNew)
        etConfirm = findViewById(R.id.etConfirm)
        btnSave = findViewById(R.id.btnSave)
        switchEnable = findViewById(R.id.switchEnable)
        btnToggleVisibility = findViewById(R.id.btnToggleVisibility)
        tvStatus = findViewById(R.id.tvStatus)
        tvLockStatus = findViewById(R.id.tvLockStatus)
        tvSupport = findViewById(R.id.tvSupport)
        cardToggle = findViewById(R.id.cardToggle)

        findViewById<ImageButton>(R.id.btnCheck).visibility = android.view.View.GONE

        setupPinFields()

        setSwitchCheckedQuiet(Prefs.isLockToggleOn(this))
        updateLockUi(switchEnable.isChecked)

        switchEnable.setOnCheckedChangeListener { _, isChecked ->
            if (suppressSwitchListener) return@setOnCheckedChangeListener
            if (isChecked && !PermissionsHelper.allGranted(this)) {
                setSwitchCheckedQuiet(false)
                Prefs.setLockToggleOn(this, false)
                pendingEnableLockAfterPermissions = true
                Toast.makeText(
                    this,
                    getString(R.string.grant_permissions_to_enable),
                    Toast.LENGTH_LONG
                ).show()
                requestMissingPermissions()
                return@setOnCheckedChangeListener
            }
            applyLockEnabled(isChecked)
        }

        btnSave.setOnClickListener {
            val newPass = etNew.text?.toString()?.trim() ?: ""
            val confirmPass = etConfirm.text?.toString()?.trim() ?: ""

            if (newPass.length != 4 || confirmPass.length != 4) {
                Toast.makeText(this, R.string.pin_must_be_4_digits, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (!newPass.all { it.isDigit() }) {
                Toast.makeText(this, R.string.pin_digits_only, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (newPass != confirmPass) {
                Toast.makeText(this, R.string.pin_mismatch, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            Prefs.setPassword(this, newPass)
            Prefs.setSuspendedUntilNewPassword(this, false)
            Toast.makeText(this, R.string.pin_saved, Toast.LENGTH_SHORT).show()
            etNew.text?.clear()
            etConfirm.text?.clear()
            refreshSaveButton()
        }

        etNew.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (etConfirm.text?.isNotEmpty() == true) etConfirm.text?.clear()
                refreshSaveButton()
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        etConfirm.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                refreshSaveButton()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        btnToggleVisibility.setOnClickListener { togglePasswordVisibility() }
        tvSupport.setOnClickListener { openInstagramSupport() }

        updateStatusBanner()
        refreshSaveButton()

        if (Prefs.isLockEnabled(this)) {
            toggleWatcherService(true)
        }

        if (PermissionsHelper.firstMissing(this) != null) {
            requestMissingPermissions()
        }
    }

    private fun setupPinFields() {
        val digitFilter = InputFilter.LengthFilter(4)
        val digitsOnly = DigitsKeyListener.getInstance("0123456789")
        val pinHint = getString(R.string.pin_hint_dots)
        listOf(etNew, etConfirm).forEach { field ->
            field.filters = arrayOf(digitFilter)
            field.keyListener = digitsOnly
            field.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            field.hint = pinHint
        }
    }

    private fun applyLockEnabled(enabled: Boolean) {
        Prefs.setLockToggleOn(this, enabled)
        if (enabled) {
            Prefs.setSuspendedUntilNewPassword(this, false)
        }
        Toast.makeText(
            this,
            if (enabled) getString(R.string.toast_lock_enabled) else getString(R.string.toast_lock_disabled),
            Toast.LENGTH_SHORT
        ).show()
        if (enabled && !DeviceAdminHelper.isActive(this)) {
            Toast.makeText(this, getString(R.string.enable_device_admin_lock), Toast.LENGTH_LONG).show()
            try {
                DeviceAdminHelper.requestActivation(this)
            } catch (_: Exception) {
            }
        }
        updateLockUi(enabled)
        updateStatusBanner()
        toggleWatcherService(Prefs.isLockEnabled(this))
    }

    override fun onResume() {
        super.onResume()
        setSwitchCheckedQuiet(Prefs.isLockToggleOn(this))
        updateLockUi(switchEnable.isChecked)
        updateStatusBanner()

        if (requestingPermissions && PermissionsHelper.firstMissing(this) == null) {
            requestingPermissions = false
            onPermissionStepFinished()
        } else if (!requestingPermissions && PermissionsHelper.firstMissing(this) != null) {
            requestMissingPermissions()
        }

        if (Prefs.isLockEnabled(this) && PermissionsHelper.allGranted(this)) {
            toggleWatcherService(true)
        }
    }

    private fun requestMissingPermissions() {
        if (requestingPermissions) return
        when (PermissionsHelper.firstMissing(this)) {
            null -> return
            PermissionsHelper.MissingPermission.OVERLAY -> {
                requestingPermissions = true
                Toast.makeText(this, R.string.permission_overlay_required, Toast.LENGTH_LONG).show()
                openOverlaySettings()
            }
            PermissionsHelper.MissingPermission.NOTIFICATIONS -> {
                requestingPermissions = true
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
                    android.content.pm.PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    Toast.makeText(this, R.string.permission_notifications_required, Toast.LENGTH_LONG).show()
                    openNotificationSettings()
                }
            }
            PermissionsHelper.MissingPermission.CAMERA -> {
                requestingPermissions = true
                Toast.makeText(this, R.string.permission_camera_required, Toast.LENGTH_LONG).show()
                cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
            }
        }
    }

    private fun onPermissionStepFinished() {
        if (PermissionsHelper.firstMissing(this) != null) {
            requestMissingPermissions()
            return
        }
        if (pendingEnableLockAfterPermissions && PermissionsHelper.allGranted(this)) {
            pendingEnableLockAfterPermissions = false
            setSwitchCheckedQuiet(true)
            applyLockEnabled(true)
        }
    }

    private fun setSwitchCheckedQuiet(checked: Boolean) {
        suppressSwitchListener = true
        switchEnable.isChecked = checked
        suppressSwitchListener = false
    }

    private fun openOverlaySettings() {
        try {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            overlaySettingsLauncher.launch(intent)
        } catch (_: Exception) {
            val fallback = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:$packageName")
            )
            overlaySettingsLauncher.launch(fallback)
        }
    }

    private fun openNotificationSettings() {
        try {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                putExtra("app_package", packageName)
                putExtra("app_uid", applicationInfo.uid)
            }
            startActivity(intent)
        } catch (_: Exception) {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:$packageName")
                }
            )
        }
    }

    private fun updateLockUi(enabled: Boolean) {
        tvLockStatus.text = if (enabled) getString(R.string.toggle_on) else getString(R.string.toggle_off)
        tvLockStatus.setTextColor(
            getColor(if (enabled) R.color.lock_accent else R.color.lock_text_secondary)
        )
        cardToggle.setBackgroundResource(
            if (enabled) R.drawable.bubble_card_toggle_active else R.drawable.bubble_card_toggle
        )
    }

    private fun refreshSaveButton() {
        val newPass = etNew.text?.toString()?.trim() ?: ""
        val confirmPass = etConfirm.text?.toString()?.trim() ?: ""
        val ready = newPass.length == 4 && confirmPass.length == 4 &&
            newPass.all { it.isDigit() } && newPass == confirmPass

        btnSave.isEnabled = ready
        val color = getColor(if (ready) R.color.lock_accent else R.color.lock_text_muted)
        btnSave.setTextColor(color)
        tintButtonDrawable(btnSave.compoundDrawablesRelative[0], color)
    }

    private fun tintButtonDrawable(drawable: Drawable?, color: Int) {
        drawable ?: return
        val wrapped = DrawableCompat.wrap(drawable.mutate())
        DrawableCompat.setTint(wrapped, color)
        btnSave.setCompoundDrawablesRelativeWithIntrinsicBounds(wrapped, null, null, null)
    }

    private fun togglePasswordVisibility() {
        passwordsVisible = !passwordsVisible
        val inputType = if (passwordsVisible) {
            InputType.TYPE_CLASS_NUMBER
        } else {
            InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        etNew.inputType = inputType
        etConfirm.inputType = inputType
        setupPinFields()
        etNew.setSelection(etNew.text?.length ?: 0)
        etConfirm.setSelection(etConfirm.text?.length ?: 0)
        btnToggleVisibility.setImageResource(
            if (passwordsVisible) R.drawable.ic_eye_off_cyan else R.drawable.ic_eye_cyan
        )
    }

    private fun openInstagramSupport() {
        SupportLinkHelper.openInstagramSupport(this, getString(R.string.instagram_username))
    }

    private fun updateStatusBanner() {
        val lockEnabled = Prefs.isLockToggleOn(this)
        val notifOk = PermissionsHelper.hasNotificationPermission(this)
        val overlayOk = PermissionsHelper.canDrawOverlays(this)
        tvStatus.text = buildString {
            append(if (lockEnabled) "Lock: On" else "Lock: Off")
            append(" | Overlay: ")
            append(if (overlayOk) "OK" else "No")
            append(" | Notif: ")
            append(if (notifOk) "OK" else "No")
        }
        updateLockUi(lockEnabled)
    }

}
