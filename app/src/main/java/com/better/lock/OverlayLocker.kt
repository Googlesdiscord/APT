package com.better.lock

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout

object OverlayLocker {
    private var overlayView: View? = null

    fun canDrawOverlays(context: Context): Boolean =
        PermissionsHelper.canDrawOverlays(context)

    fun show(context: Context) {
        if (overlayView != null) return
        if (!canDrawOverlays(context)) return

        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val root = FrameLayout(context).apply {
            setBackgroundColor(Color.parseColor("#01000000"))
            isClickable = true
            isFocusable = true
            setOnClickListener { launchLockActivity(context) }
        }

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            type,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_FULLSCREEN or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }
        try {
            wm.addView(root, lp)
            overlayView = root
        } catch (_: Exception) {
        }
    }

    fun showAndLaunchLock(context: Context) {
        if (!canDrawOverlays(context)) {
            launchLockActivity(context)
            return
        }
        show(context)
        launchLockActivity(context)
    }

    fun launchLockActivity(context: Context) {
        try {
            val intent = Intent(context, LockActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    fun hide(context: Context) {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        overlayView?.let {
            try {
                wm.removeView(it)
            } catch (_: Exception) {
            }
            overlayView = null
        }
    }
}
