package com.smamove.android.core.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

/**
 * Manages notification channels and system notification registration for SMA-Move.
 * Conforms to Android 8.0+ (API 26+) notification channel requirements and
 * Android 13+ (API 33+) POST_NOTIFICATIONS architecture.
 */
object SmaNotificationManager {

    const val CHANNEL_CARE_PLAN_ID = "sma_care_plan_reminders"
    const val CHANNEL_APPOINTMENTS_ID = "sma_appointment_notices"
    const val CHANNEL_REFLECTIONS_ID = "sma_evening_reflections"

    /**
     * Initializes all standard notification channels idempotently.
     * Safe to invoke from application startup or dynamically when preferences change.
     */
    fun ensureNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return

            val channels = listOf(
                NotificationChannel(
                    CHANNEL_CARE_PLAN_ID,
                    "Care Task Reminders",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Reminders for scheduled daily physiotherapy, respiratory care, and mobility routines."
                    setShowBadge(true)
                },
                NotificationChannel(
                    CHANNEL_APPOINTMENTS_ID,
                    "Clinical Appointments",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Timely alerts for scheduled multidisciplinary consultations and clinical visits."
                    setShowBadge(true)
                    enableLights(true)
                    enableVibration(true)
                },
                NotificationChannel(
                    CHANNEL_REFLECTIONS_ID,
                    "Wellbeing Reflections",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Gentle evening reminders to record comfort, energy, and symptom logs."
                    setShowBadge(false)
                }
            )

            notificationManager.createNotificationChannels(channels)
        }
    }
}
