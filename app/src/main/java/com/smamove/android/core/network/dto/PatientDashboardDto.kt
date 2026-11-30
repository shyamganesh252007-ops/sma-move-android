package com.smamove.android.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Patient profile summary returned in aggregated dashboard.
 */
@Serializable
data class DashboardPatientProfileData(
    @SerialName("id") val id: Int,
    @SerialName("full_name") val fullName: String,
    @SerialName("email") val email: String,
    @SerialName("preferred_language") val preferredLanguage: String? = "English",
    @SerialName("emergency_contact") val emergencyContact: EmergencyContactData? = null
)

/**
 * Daily care plan summary returned in aggregated dashboard.
 */
@Serializable
data class DashboardCarePlanData(
    @SerialName("total_tasks") val totalTasks: Int = 0,
    @SerialName("completed_tasks") val completedTasks: Int = 0,
    @SerialName("progress_percent") val progressPercent: Int = 0,
    @SerialName("date") val date: String? = null,
    @SerialName("tasks_preview") val tasksPreview: List<CareTaskData> = emptyList(),
    @SerialName("remaining_count") val remainingCount: Int = 0
)

/**
 * Wellbeing status returned in aggregated dashboard.
 */
@Serializable
data class DashboardWellbeingData(
    @Serializable(with = FlexibleBooleanSerializer::class)
    @SerialName("has_checked_in_today") val hasCheckedInToday: Boolean = false,
    @SerialName("latest_entry") val latestEntry: JournalEntryData? = null
)

/**
 * MoveTrack session status returned in aggregated dashboard.
 */
@Serializable
data class DashboardMoveTrackData(
    @Serializable(with = FlexibleBooleanSerializer::class)
    @SerialName("camera_consent_granted") val cameraConsentGranted: Boolean = false,
    @SerialName("total_sessions_completed") val totalSessionsCompleted: Int = 0,
    @SerialName("latest_session") val latestSession: MoveTrackSessionData? = null
)

/**
 * Aggregated patient dashboard response payload matching PHP GET api/patient/dashboard.php.
 */
@Serializable
data class PatientDashboardResponseData(
    @SerialName("patient") val patient: DashboardPatientProfileData,
    @SerialName("current_date") val currentDate: String,
    @SerialName("care_plan") val carePlan: DashboardCarePlanData,
    @SerialName("next_appointment") val nextAppointment: AppointmentData? = null,
    @SerialName("wellbeing") val wellbeing: DashboardWellbeingData,
    @SerialName("movetrack") val movetrack: DashboardMoveTrackData
)
