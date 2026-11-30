package com.smamove.android.core.permissions

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * Utility helper coordinating native Android runtime permission checks,
 * SDK level compatibility, and settings navigation.
 */
object PermissionHelper {

    const val CAMERA_PERMISSION = Manifest.permission.CAMERA
    const val POST_NOTIFICATIONS_PERMISSION = "android.permission.POST_NOTIFICATIONS"

    /**
     * Finds the nearest [Activity] in the context hierarchy, unwrapping [ContextWrapper]s if needed.
     */
    fun findActivity(context: Context): Activity? {
        var currentContext = context
        while (currentContext is ContextWrapper) {
            if (currentContext is Activity) {
                return currentContext
            }
            currentContext = currentContext.baseContext
        }
        return null
    }

    /**
     * Checks if Camera runtime permission is currently granted.
     */
    fun isCameraGranted(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            CAMERA_PERMISSION
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Checks if notification permission is active.
     * On Android 13+ (API 33+), checks both POST_NOTIFICATIONS runtime permission
     * and OS-level [NotificationManagerCompat.areNotificationsEnabled].
     * On Android 12 and below (API <= 32), checks OS-level enabled state.
     */
    fun isNotificationGranted(context: Context): Boolean {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) {
            return false
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                POST_NOTIFICATIONS_PERMISSION
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    /**
     * Returns true if the device OS requires the POST_NOTIFICATIONS runtime permission prompt (Android 13+).
     */
    fun requiresNotificationRuntimePermission(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    }

    /**
     * Evaluates permission state given runtime check outputs.
     * Pure function allowing deterministic unit testing without Android framework mocks.
     */
    fun evaluatePermissionStatus(
        isGranted: Boolean,
        hasRequestedBefore: Boolean,
        shouldShowRationale: Boolean
    ): PermissionState {
        return when {
            isGranted -> PermissionState.Granted
            !hasRequestedBefore -> PermissionState.NotRequested
            shouldShowRationale -> PermissionState.Denied(canRetry = true)
            else -> PermissionState.PermanentlyDenied
        }
    }

    /**
     * Checks whether a permission has been permanently denied ("Don't ask again") or blocked by OS policy.
     */
    fun isPermanentlyDenied(
        activity: Activity,
        permission: String,
        hasRequestedBefore: Boolean
    ): Boolean {
        if (!hasRequestedBefore) return false
        val isGranted = ContextCompat.checkSelfPermission(activity, permission) == PackageManager.PERMISSION_GRANTED
        if (isGranted) return false
        return !ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
    }

    /**
     * Opens the Android Application Details Settings screen for SMA-Move.
     */
    fun openAppSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
    }

    /**
     * Opens the App Notification Settings screen in Android Settings.
     * Falls back to general app settings on older Android versions.
     */
    fun openNotificationSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
        }
        context.startActivity(intent)
    }
}
