package com.better.lock

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

object PermissionsHelper {

    fun canDrawOverlays(context: Context): Boolean =
        try {
            Settings.canDrawOverlays(context)
        } catch (_: Exception) {
            false
        }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return false
            }
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun hasCameraPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

    /** Permissions needed for second lock + intruder photo + foreground service. */
    fun allGranted(context: Context): Boolean =
        canDrawOverlays(context) &&
            hasNotificationPermission(context) &&
            hasCameraPermission(context)

    fun firstMissing(context: Context): MissingPermission? = when {
        !canDrawOverlays(context) -> MissingPermission.OVERLAY
        !hasNotificationPermission(context) -> MissingPermission.NOTIFICATIONS
        !hasCameraPermission(context) -> MissingPermission.CAMERA
        else -> null
    }

    enum class MissingPermission {
        OVERLAY,
        NOTIFICATIONS,
        CAMERA
    }
}
