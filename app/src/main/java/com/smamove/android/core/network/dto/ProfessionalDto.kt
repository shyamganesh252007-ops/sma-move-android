package com.smamove.android.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Healthcare Professional Verification & Workspace DTOs.
 */

@Serializable
data class ProfessionalDocumentData(
    @SerialName("id") val id: Int = 0,
    @SerialName("document_type") val documentType: String = "",
    @SerialName("file_name") val fileName: String = "",
    @SerialName("file_size") val fileSize: Long = 0L,
    @SerialName("mime_type") val mimeType: String = "",
    @SerialName("status") val status: String = "submitted",
    @SerialName("uploaded_at") val uploadedAt: String = ""
)

@Serializable
data class ProfessionalVerificationStatusData(
    @SerialName("verification_status") val verificationStatus: String = "not_submitted",
    @SerialName("profession_category") val professionCategory: String? = null,
    @SerialName("registration_number") val registrationNumber: String? = null,
    @SerialName("council_name") val councilName: String? = null,
    @SerialName("state_jurisdiction") val stateJurisdiction: String? = null,
    @SerialName("hpr_id") val hprId: String? = null,
    @SerialName("nmr_id") val nmrId: String? = null,
    @SerialName("institution_name") val institutionName: String? = null,
    @SerialName("specialty") val specialty: String? = null,
    @SerialName("professional_title") val professionalTitle: String? = null,
    @SerialName("qualification") val qualification: String? = null,
    @Serializable(with = FlexibleBooleanSerializer::class)
    @SerialName("can_access_clinical_records") val canAccessClinicalRecords: Boolean = false,
    @SerialName("verified_at") val verifiedAt: String? = null,
    @SerialName("verification_notes") val verificationNotes: String? = null,
    @SerialName("verification_rejection_reason") val verificationRejectionReason: String? = null,
    @SerialName("submitted_at") val submittedAt: String? = null,
    @SerialName("documents") val documents: List<ProfessionalDocumentData> = emptyList()
)

@Serializable
data class SubmitProfessionalVerificationRequest(
    @SerialName("registration_number") val registrationNumber: String,
    @SerialName("institution_name") val institutionName: String,
    @SerialName("profession_category") val professionCategory: String? = null,
    @SerialName("council_name") val councilName: String? = null,
    @SerialName("state_jurisdiction") val stateJurisdiction: String? = null,
    @SerialName("hpr_id") val hprId: String? = null,
    @SerialName("nmr_id") val nmrId: String? = null,
    @SerialName("specialty") val specialty: String? = null,
    @SerialName("professional_title") val professionalTitle: String? = null,
    @SerialName("qualification") val qualification: String? = null
)

@Serializable
data class AuthorizedPatientItem(
    @SerialName("access_id") val accessId: Int? = null,
    @SerialName("patient_user_id") val patientUserId: Int = 0,
    @SerialName("patient_name") val patientName: String = "",
    @SerialName("patient_email") val patientEmail: String? = null,
    @SerialName("clinical_scope") val clinicalScope: String? = null,
    @Serializable(with = FlexibleBooleanSerializer::class)
    @SerialName("clinical_notes_access") val clinicalNotesAccess: Boolean = false,
    @Serializable(with = FlexibleBooleanSerializer::class)
    @SerialName("care_plan_manage_access") val carePlanManageAccess: Boolean = false,
    @SerialName("authorized_at") val authorizedAt: String? = null,
    @SerialName("preferred_language") val preferredLanguage: String? = null,
    @SerialName("date_of_birth") val dateOfBirth: String? = null,
    @SerialName("emergency_contact_name") val emergencyContactName: String? = null,
    @SerialName("emergency_contact_phone") val emergencyContactPhone: String? = null
)

@Serializable
data class PendingProfessionalRequestItem(
    @SerialName("access_id") val accessId: Int = 0,
    @SerialName("patient_user_id") val patientUserId: Int = 0,
    @SerialName("patient_name") val patientName: String = "",
    @SerialName("clinical_scope") val clinicalScope: String? = null,
    @SerialName("requested_at") val requestedAt: String? = null,
    @Serializable(with = FlexibleBooleanSerializer::class)
    @SerialName("clinical_consent_granted") val clinicalConsentGranted: Boolean = false
)

@Serializable
data class ProfessionalConnectionHistoryItem(
    @SerialName("access_id") val accessId: Int = 0,
    @SerialName("patient_user_id") val patientUserId: Int = 0,
    @SerialName("patient_name") val patientName: String = "",
    @SerialName("access_status") val accessStatus: String = "pending",
    @SerialName("clinical_scope") val clinicalScope: String? = null,
    @SerialName("requested_at") val requestedAt: String? = null,
    @SerialName("authorized_at") val authorizedAt: String? = null,
    @SerialName("revoked_at") val revokedAt: String? = null,
    @SerialName("revocation_reason") val revocationReason: String? = null
)

@Serializable
data class ProfessionalPatientsListData(
    @SerialName("verification_status") val verificationStatus: String = "not_submitted",
    @Serializable(with = FlexibleBooleanSerializer::class)
    @SerialName("is_verified") val isVerified: Boolean = false,
    @SerialName("patients") val patients: List<AuthorizedPatientItem> = emptyList(),
    @SerialName("pending_requests") val pendingRequests: List<PendingProfessionalRequestItem> = emptyList(),
    @SerialName("connection_history") val connectionHistory: List<ProfessionalConnectionHistoryItem> = emptyList(),
    @SerialName("total_count") val totalCount: Int = 0,
    @SerialName("notice") val notice: String? = null
)

@Serializable
data class DirectoryProfessionalItem(
    @SerialName("professional_user_id") val professionalUserId: Int = 0,
    @SerialName("full_name") val fullName: String = "",
    @SerialName("profession_category") val professionCategory: String? = null,
    @SerialName("specialty") val specialty: String? = null,
    @SerialName("institution_name") val institutionName: String? = null,
    @SerialName("registration_number") val registrationNumber: String? = null,
    @SerialName("council_name") val councilName: String? = null,
    @SerialName("state_jurisdiction") val stateJurisdiction: String? = null,
    @SerialName("verification_status") val verificationStatus: String = "not_submitted",
    @Serializable(with = FlexibleBooleanSerializer::class)
    @SerialName("is_verified") val isVerified: Boolean = false
)

@Serializable
data class ProfessionalDirectoryResponseData(
    @SerialName("professionals") val professionals: List<DirectoryProfessionalItem> = emptyList(),
    @SerialName("total_count") val totalCount: Int = 0
)

@Serializable
data class RespondProfessionalRequestPayload(
    @SerialName("patient_user_id") val patientUserId: Int,
    @SerialName("action") val action: String
)

@Serializable
data class ProfessionalDocumentUploadResponse(
    @SerialName("id") val id: Int = 0,
    @SerialName("document_type") val documentType: String = "",
    @SerialName("file_name") val fileName: String = "",
    @SerialName("file_size") val fileSize: Long = 0L,
    @SerialName("mime_type") val mimeType: String = "",
    @SerialName("status") val status: String = "submitted",
    @SerialName("uploaded_at") val uploadedAt: String = "",
    @SerialName("message") val message: String? = null
)

/**
 * Payload sent by patient to authorize or revoke a clinical specialist.
 */
@Serializable
data class AuthorizeProfessionalRequest(
    @SerialName("professional_user_id") val professionalUserId: Int,
    @SerialName("action") val action: String = "authorize",
    @SerialName("clinical_scope") val clinicalScope: String = "Physical Therapy & Respiratory Monitoring",
    @SerialName("clinical_notes_access") val clinicalNotesAccess: Boolean = false,
    @SerialName("care_plan_manage_access") val carePlanManageAccess: Boolean = false,
    @SerialName("reason") val reason: String? = null
)

@Serializable
data class PatientClinicalDataResponse(
    @SerialName("patient_id") val patientId: Int = 0,
    @SerialName("patient_name") val patientName: String = "",
    @SerialName("date_of_birth") val dateOfBirth: String? = null,
    @SerialName("preferred_language") val preferredLanguage: String? = null,
    @SerialName("emergency_contact") val emergencyContact: EmergencyContactData? = null,
    @SerialName("clinical_monitoring_status") val clinicalMonitoringStatus: String = "authorized",
    @Serializable(with = FlexibleBooleanSerializer::class)
    @SerialName("clinical_notes_access") val clinicalNotesAccess: Boolean = false,
    @Serializable(with = FlexibleBooleanSerializer::class)
    @SerialName("care_plan_manage_access") val carePlanManageAccess: Boolean = false,
    @SerialName("care_plan_today") val carePlanToday: CarePlanSummaryData? = null,
    @SerialName("recent_wellbeing_checkins") val recentWellbeingCheckins: List<JournalEntryData> = emptyList(),
    @SerialName("recent_movetrack_sessions") val recentMoveTrackSessions: List<MoveTrackSessionData> = emptyList(),
    @SerialName("data_scope_notice") val dataScopeNotice: String? = null
)
