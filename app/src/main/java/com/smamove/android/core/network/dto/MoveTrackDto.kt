
package com.smamove.android.core.network.dto

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.ExperimentalSerializationApi
/**
 * MoveTrack API DTOs.
 *
 * Field names are aligned with the Phase 8.1 PHP backend.
 * The backend stores session metadata only, not camera footage.
 */

@Serializable
data class StartSessionRequest(
    @SerialName("session_type")
    val sessionType: String = "Posture Guidance Evaluation",

    @SerialName("model_version")
    val modelVersion: String = "on-device-v1.0"
)

/**
 * Response from POST movetrack/start_session.php
 */
@Serializable
data class StartSessionData(
    @SerialName("session_uuid")
    val sessionUuid: String,

    @SerialName("session_type")
    val sessionType: String,

    @SerialName("session_status")
    val sessionStatus: String,

    @SerialName("start_time")
    val startTime: String,

    @SerialName("model_version")
    val modelVersion: String,

    @SerialName("privacy_notice")
    val privacyNotice: String,

    @SerialName("disclaimer")
    val disclaimer: String
)

/**
 * Request to POST movetrack/complete_session.php
 *
 * Null optional measurements are omitted because the PHP endpoint
 * rejects explicitly supplied null values for these fields.
 */
@Serializable
data class CompleteSessionRequest(
    @SerialName("session_uuid")
    val sessionUuid: String,

    @SerialName("duration_seconds")
    val durationSeconds: Int,

    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("consistency_percentage")
    val consistencyPercentage: Int? = null,

    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("reps_completed")
    val repsCompleted: Int? = null,

    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("tracking_quality_summary")
    val trackingQualitySummary: String? = null
)

/**
 * Session record returned by the PHP MoveTrack model.
 */
@Serializable
data class MoveTrackSessionData(
    @SerialName("id")
    val id: Long? = null,

    @SerialName("session_uuid")
    val sessionUuid: String,

    @SerialName("patient_user_id")
    val patientUserId: Long,

    @SerialName("session_type")
    val sessionType: String,

    @SerialName("session_status")
    val sessionStatus: String,

    @SerialName("start_time")
    val startTime: String,

    @SerialName("end_time")
    val endTime: String? = null,

    @SerialName("duration_seconds")
    val durationSeconds: Int = 0,

    @SerialName("model_version")
    val modelVersion: String,

    @SerialName("tracking_quality_summary")
    val trackingQualitySummary: String? = "Not assessed",

    @SerialName("consistency_percentage")
    val consistencyPercentage: Int? = null,

    @SerialName("reps_completed")
    val repsCompleted: Int = 0,

    @SerialName("user_notes")
    val userNotes: String? = null,

    @SerialName("created_at")
    val createdAt: String? = null,

    @SerialName("disclaimer")
    val disclaimer: String? = null
) {
    /**
     * Resolves the tracking quality display text.
     * Guaranteed non-clinical and truthful:
     * Never displays clinical assessments like 'Satisfactory Alignment'.
     * Defaults to 'Not assessed' when unassessed or absent.
     */
    val displayTrackingQuality: String
        get() = when {
            trackingQualitySummary.isNullOrBlank() -> "Not assessed"
            trackingQualitySummary.equals("Satisfactory Alignment", ignoreCase = true) -> "Not assessed"
            trackingQualitySummary.equals("Session In Progress", ignoreCase = true) -> "Session In Progress"
            else -> trackingQualitySummary
        }
}

/**
 * Request to POST movetrack/abort_session.php
 */
@Serializable
data class AbortSessionRequest(
    @SerialName("session_uuid")
    val sessionUuid: String,

    @SerialName("reason")
    val reason: String = "cancelled"
)

/**
 * Wrapper returned by GET movetrack/sessions.php.
 */
@Serializable
data class MoveTrackSessionsListData(
    @SerialName("total")
    val total: Int,

    @SerialName("sessions")
    val sessions: List<MoveTrackSessionData>,

    @SerialName("disclaimer")
    val disclaimer: String
)
