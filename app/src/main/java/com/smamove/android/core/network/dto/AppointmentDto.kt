
package com.smamove.android.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Appointment DTOs aligned with the SMA-Move Phase 8.1 PHP backend.
 *
 * Backend:
 * - appointments/list.php
 * - appointments/details.php
 * - appointments/create.php
 * - appointments/update_status.php
 */

/**
 * Individual appointment returned by the PHP backend.
 */
@Serializable
data class AppointmentData(

    @SerialName("id")
    val id: Int,

    @SerialName("patient_user_id")
    val patientUserId: Int,

    @SerialName("professional_user_id")
    val professionalUserId: Int? = null,

    @SerialName("specialist_name")
    val specialistName: String,

    @SerialName("specialist_title")
    val specialistTitle: String? = null,

    @SerialName("appointment_date")
    val appointmentDate: String,

    @SerialName("appointment_time")
    val appointmentTime: String,

    /**
     * Valid backend values:
     * Virtual Care Consultation
     * In-Person Assessment
     * Follow-up Review
     */
    @SerialName("session_type")
    val sessionType: String,

    /**
     * Valid backend values:
     * scheduled, completed, cancelled, rescheduled
     */
    @SerialName("status")
    val status: String,

    @SerialName("meeting_link")
    val meetingLink: String? = null,

    @SerialName("preparation_notes")
    val preparationNotes: String? = null,

    @SerialName("created_at")
    val createdAt: String? = null,

    @SerialName("updated_at")
    val updatedAt: String? = null
)

/**
 * Wrapper returned by appointments/list.php.
 *
 * PHP response data:
 * {
 *   "total": 2,
 *   "appointments": [...]
 * }
 */
@Serializable
data class AppointmentListData(

    @SerialName("total")
    val total: Int,

    @SerialName("appointments")
    val appointments: List<AppointmentData>
)

/**
 * Request for appointments/create.php.
 *
 * Patient:
 * - professionalUserId can identify the selected professional.
 * - patientId is not required; backend derives it from authentication.
 *
 * Professional:
 * - patientId is required.
 * - backend derives professionalUserId from authentication.
 */
@Serializable
data class CreateAppointmentRequest(

    @SerialName("professional_user_id")
    val professionalUserId: Int? = null,

    @SerialName("patient_id")
    val patientId: Int? = null,

    @SerialName("specialist_name")
    val specialistName: String,

    @SerialName("specialist_title")
    val specialistTitle: String? = "Specialist",

    @SerialName("appointment_date")
    val appointmentDate: String,

    @SerialName("appointment_time")
    val appointmentTime: String,

    /**
     * Must match the backend/database enum exactly.
     */
    @SerialName("session_type")
    val sessionType: String = "Virtual Care Consultation",

    @SerialName("preparation_notes")
    val preparationNotes: String? = null
)

/**
 * Request for appointments/update_status.php.
 */
@Serializable
data class UpdateAppointmentStatusRequest(

    @SerialName("appointment_id")
    val appointmentId: Int,

    @SerialName("status")
    val status: String,

    @SerialName("preparation_notes")
    val preparationNotes: String? = null
)
