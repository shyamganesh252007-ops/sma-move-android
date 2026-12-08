package com.smamove.android.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Payload sent by patient to generate a secure caregiver invitation.
 */
@Serializable
data class CreateCaregiverInvitationRequest(
    @SerialName("caregiver_name") val caregiverName: String,
    @SerialName("caregiver_contact") val caregiverContact: String,
    @SerialName("relationship_type") val relationshipType: String,
    @SerialName("can_view_care_plan") val canViewCarePlan: Boolean = true,
    @SerialName("can_receive_summaries") val canReceiveSummaries: Boolean = true,
    @SerialName("can_edit_assistance") val canEditAssistance: Boolean = false,
    @SerialName("expires_in_days") val expiresInDays: Int = 7
)

/**
 * Legacy compatibility request DTO.
 */
@Serializable
data class InviteCaregiverRequest(
    @SerialName("relationship_type") val relationshipType: String = "Primary Family Member / Caregiver",
    @SerialName("caregiver_name") val caregiverName: String? = null,
    @SerialName("caregiver_contact") val caregiverContact: String? = null,
    @SerialName("can_view_care_plan") val canViewCarePlan: Boolean = true,
    @SerialName("can_receive_summaries") val canReceiveSummaries: Boolean = true,
    @SerialName("can_edit_assistance") val canEditAssistance: Boolean = false,
    @SerialName("notes") val notes: String? = null
)

/**
 * Generated invitation details returned to the patient for sharing.
 */
@Serializable
data class CaregiverInvitationResponseData(
    @SerialName("id") val id: Int = 0,
    @SerialName("patient_user_id") val patientUserId: Int = 0,
    @SerialName("invitation_code") val invitationCode: String = "",
    @SerialName("caregiver_name") val caregiverName: String? = null,
    @SerialName("caregiver_contact") val caregiverContact: String? = null,
    @SerialName("relationship_type") val relationshipType: String = "Primary Family Member / Caregiver",
    @SerialName("can_view_care_plan") @Serializable(with = FlexibleBooleanSerializer::class) val canViewCarePlan: Boolean = true,
    @SerialName("can_receive_summaries") @Serializable(with = FlexibleBooleanSerializer::class) val canReceiveSummaries: Boolean = true,
    @SerialName("can_edit_assistance") @Serializable(with = FlexibleBooleanSerializer::class) val canEditAssistance: Boolean = false,
    @SerialName("can_view_health_observations") @Serializable(with = FlexibleBooleanSerializer::class) val canViewHealthObservations: Boolean = false,
    @SerialName("can_assist_appointments") @Serializable(with = FlexibleBooleanSerializer::class) val canAssistAppointments: Boolean = false,
    @SerialName("can_schedule_care_tasks") @Serializable(with = FlexibleBooleanSerializer::class) val canScheduleCareTasks: Boolean = false,
    @SerialName("status") val status: String = "active",
    @SerialName("expires_at") val expiresAt: String? = null
)

/**
 * Backward compatibility alias.
 */
@Serializable
data class InvitationCodeData(
    @SerialName("invitation_code") val invitationCode: String,
    @SerialName("expires_at") val expiresAt: String? = null
)

/**
 * Caregiver submits code to preview patient and permission details.
 */
@Serializable
data class ValidateInvitationRequest(
    @SerialName("invitation_code") val invitationCode: String
)

/**
 * Preview data returned to caregiver upon validating invitation code.
 */
@Serializable
data class InvitationPreviewData(
    @SerialName("invitation_id") val invitationId: Int = 0,
    @SerialName("invitation_code") val invitationCode: String = "",
    @SerialName("patient_user_id") val patientUserId: Int = 0,
    @SerialName("patient_name") val patientName: String = "",
    @SerialName("relationship_type") val relationshipType: String = "",
    @SerialName("can_view_care_plan") @Serializable(with = FlexibleBooleanSerializer::class) val canViewCarePlan: Boolean = true,
    @SerialName("can_receive_summaries") @Serializable(with = FlexibleBooleanSerializer::class) val canReceiveSummaries: Boolean = true,
    @SerialName("can_edit_assistance") @Serializable(with = FlexibleBooleanSerializer::class) val canEditAssistance: Boolean = false,
    @SerialName("can_view_health_observations") @Serializable(with = FlexibleBooleanSerializer::class) val canViewHealthObservations: Boolean = false,
    @SerialName("can_assist_appointments") @Serializable(with = FlexibleBooleanSerializer::class) val canAssistAppointments: Boolean = false,
    @SerialName("can_schedule_care_tasks") @Serializable(with = FlexibleBooleanSerializer::class) val canScheduleCareTasks: Boolean = false,
    @SerialName("expires_at") val expiresAt: String = "",
    @SerialName("status") val status: String = "valid",
    @SerialName("access_status") val accessStatus: String? = null,
    @SerialName("notice") val notice: String? = null
)

/**
 * Caregiver accepts patient invitation.
 */
@Serializable
data class AcceptInvitationRequest(
    @SerialName("invitation_code") val invitationCode: String
)

/**
 * Caregiver declines patient invitation.
 */
@Serializable
data class DeclineInvitationRequest(
    @SerialName("invitation_code") val invitationCode: String
)

/**
 * Caregiver requests access by invitation code (Workflow C).
 */
@Serializable
data class RequestCaregiverAccessRequest(
    @SerialName("invitation_code") val invitationCode: String,
    @SerialName("relationship_type") val relationshipType: String = "Primary Family Caregiver"
)

/**
 * Patient reviews and approves/rejects caregiver request.
 */
@Serializable
data class ApproveCaregiverRequest(
    @SerialName("relationship_id") val relationshipId: Int,
    @SerialName("action") val action: String = "approve",
    @SerialName("can_view_care_plan") val canViewCarePlan: Boolean = true,
    @SerialName("can_receive_summaries") val canReceiveSummaries: Boolean = true,
    @SerialName("can_edit_assistance") val canEditAssistance: Boolean = false,
    @SerialName("can_view_health_observations") val canViewHealthObservations: Boolean = false,
    @SerialName("can_assist_appointments") val canAssistAppointments: Boolean = false,
    @SerialName("can_schedule_care_tasks") val canScheduleCareTasks: Boolean = false
)

/**
 * Patient cancels an unaccepted invitation.
 */
@Serializable
data class CancelInvitationRequest(
    @SerialName("invitation_id") val invitationId: Int
)

/**
 * Revoke caregiver relationship access.
 */
@Serializable
data class RevokeCaregiverAccessRequest(
    @SerialName("relationship_id") val relationshipId: Int
)

/**
 * Full representation of a caregiver-patient relationship.
 */
@Serializable
data class CaregiverRelationshipData(
    @SerialName("id") val id: Int = 0,
    @SerialName("relationship_id") val relationshipId: Int = id,
    @SerialName("patient_user_id") val patientUserId: Int = 0,
    @SerialName("caregiver_user_id") val caregiverUserId: Int = 0,
    @SerialName("access_status") val accessStatus: String = "pending",
    @SerialName("relationship_type") val relationshipType: String = "Primary Family Member / Caregiver",
    @SerialName("can_view_care_plan") @Serializable(with = FlexibleBooleanSerializer::class) val canViewCarePlan: Boolean = true,
    @SerialName("can_receive_summaries") @Serializable(with = FlexibleBooleanSerializer::class) val canReceiveSummaries: Boolean = true,
    @SerialName("can_edit_assistance") @Serializable(with = FlexibleBooleanSerializer::class) val canEditAssistance: Boolean = false,
    @SerialName("can_view_health_observations") @Serializable(with = FlexibleBooleanSerializer::class) val canViewHealthObservations: Boolean = false,
    @SerialName("can_assist_appointments") @Serializable(with = FlexibleBooleanSerializer::class) val canAssistAppointments: Boolean = false,
    @SerialName("can_schedule_care_tasks") @Serializable(with = FlexibleBooleanSerializer::class) val canScheduleCareTasks: Boolean = false,
    @SerialName("caregiver_name") val caregiverName: String? = null,
    @SerialName("caregiver_email") val caregiverEmail: String? = null,
    @SerialName("contact_number") val contactNumber: String? = null,
    @SerialName("patient_name") val patientName: String? = null,
    @SerialName("patient_email") val patientEmail: String? = null,
    @SerialName("requested_at") val requestedAt: String? = null,
    @SerialName("approved_at") val approvedAt: String? = null,
    @SerialName("revoked_at") val revokedAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("notice") val notice: String? = null
)

/**
 * Comprehensive CareCircle state returned by review_requests.php.
 */
@Serializable
data class CareCircleData(
    @SerialName("connected_caregivers") val connectedCaregivers: List<CaregiverRelationshipData> = emptyList(),
    @SerialName("pending_requests") val pendingRequests: List<CaregiverRelationshipData> = emptyList(),
    @SerialName("active_invitations") val activeInvitations: List<CaregiverInvitationResponseData> = emptyList(),
    @SerialName("invitation_history") val invitationHistory: List<CaregiverInvitationResponseData> = emptyList(),
    @SerialName("connected_professionals") val connectedProfessionals: List<ProfessionalAccessItemData> = emptyList(),
    @SerialName("pending_professionals") val pendingProfessionals: List<PendingProfessionalItemData> = emptyList()
)

@Serializable
data class PendingProfessionalItemData(
    @SerialName("access_id") val accessId: Int = 0,
    @SerialName("professional_user_id") val professionalUserId: Int = 0,
    @SerialName("professional_name") val professionalName: String? = null,
    @SerialName("clinical_scope") val clinicalScope: String = "",
    @SerialName("specialty") val specialty: String? = null,
    @SerialName("institution_name") val institutionName: String? = null,
    @SerialName("verification_status") val verificationStatus: String = "not_submitted",
    @SerialName("access_status") val accessStatus: String = "pending"
)

@Serializable
data class IncomingInvitationsListData(
    @SerialName("invitations") val invitations: List<InvitationPreviewData> = emptyList(),
    @SerialName("total_count") val totalCount: Int = 0
)

/**
 * Representation of an authorized healthcare professional connected to the patient.
 */
@Serializable
data class ProfessionalAccessItemData(
    @SerialName("access_id") val accessId: Int = 0,
    @SerialName("professional_user_id") val professionalUserId: Int = 0,
    @SerialName("professional_name") val professionalName: String? = null,
    @SerialName("professional_email") val professionalEmail: String? = null,
    @SerialName("clinical_scope") val clinicalScope: String = "Physical Therapy & Respiratory Monitoring",
    @SerialName("council_jurisdiction") val councilJurisdiction: String? = null,
    @SerialName("registration_number") val registrationNumber: String? = null,
    @SerialName("verification_status") val verificationStatus: String = "verified",
    @SerialName("current_designation") val currentDesignation: String? = null,
    @SerialName("hospital_affiliation") val hospitalAffiliation: String? = null,
    @SerialName("clinical_specialization") val clinicalSpecialization: String? = null,
    @SerialName("clinical_notes_access") @Serializable(with = FlexibleBooleanSerializer::class) val clinicalNotesAccess: Boolean = false,
    @SerialName("care_plan_manage_access") @Serializable(with = FlexibleBooleanSerializer::class) val carePlanManageAccess: Boolean = false,
    @SerialName("movetrack_access") @Serializable(with = FlexibleBooleanSerializer::class) val movetrackAccess: Boolean = false,
    @SerialName("clinical_consent_granted") @Serializable(with = FlexibleBooleanSerializer::class) val clinicalConsentGranted: Boolean = false,
    @SerialName("authorized_at") val authorizedAt: String? = null
)

/**
 * Patient summary for authenticated caregiver.
 */
@Serializable
data class CaregiverPatientSummaryData(
    @SerialName("patient_id") val patientId: Int,
    @SerialName("patient_name") val patientName: String,
    @SerialName("relationship_type") val relationshipType: String,
    @SerialName("access_status") val accessStatus: String,
    @SerialName("permissions") val permissions: CaregiverPermissionsData? = null,
    @SerialName("emergency_contact") val emergencyContact: EmergencyContactData? = null,
    @SerialName("preferred_language") val preferredLanguage: String? = null
)

@Serializable
data class CaregiverPermissionsData(
    @SerialName("can_view_care_plan") @Serializable(with = FlexibleBooleanSerializer::class) val canViewCarePlan: Boolean = false,
    @SerialName("can_receive_summaries") @Serializable(with = FlexibleBooleanSerializer::class) val canReceiveSummaries: Boolean = false,
    @SerialName("can_edit_assistance") @Serializable(with = FlexibleBooleanSerializer::class) val canEditAssistance: Boolean = false
)

@Serializable
data class EmergencyContactData(
    @SerialName("name") val name: String? = null,
    @SerialName("phone") val phone: String? = null
)

/**
 * Item in the authorized patients list for a caregiver (GET /api/caregiver/patients.php).
 */
@Serializable
data class CaregiverPatientItemData(
    @SerialName("relationship_id") val relationshipId: Int = 0,
    @SerialName("access_status") val accessStatus: String = "approved",
    @SerialName("relationship_type") val relationshipType: String = "",
    @SerialName("can_view_care_plan") @Serializable(with = FlexibleBooleanSerializer::class) val canViewCarePlan: Boolean = false,
    @SerialName("can_receive_summaries") @Serializable(with = FlexibleBooleanSerializer::class) val canReceiveSummaries: Boolean = false,
    @SerialName("can_edit_assistance") @Serializable(with = FlexibleBooleanSerializer::class) val canEditAssistance: Boolean = false,
    @SerialName("can_view_health_observations") @Serializable(with = FlexibleBooleanSerializer::class) val canViewHealthObservations: Boolean = false,
    @SerialName("can_assist_appointments") @Serializable(with = FlexibleBooleanSerializer::class) val canAssistAppointments: Boolean = false,
    @SerialName("can_schedule_care_tasks") @Serializable(with = FlexibleBooleanSerializer::class) val canScheduleCareTasks: Boolean = false,
    @SerialName("patient_user_id") val patientUserId: Int = 0,
    @SerialName("patient_name") val patientName: String = "",
    @SerialName("patient_email") val patientEmail: String? = null,
    @SerialName("preferred_language") val preferredLanguage: String? = null,
    @SerialName("emergency_contact_name") val emergencyContactName: String? = null,
    @SerialName("emergency_contact_phone") val emergencyContactPhone: String? = null,
    @SerialName("approved_at") val approvedAt: String? = null,
    @SerialName("requested_at") val requestedAt: String? = null
)

/**
 * List response wrapper for GET /api/caregiver/patients.php.
 */
@Serializable
data class CaregiverPatientsListData(
    @SerialName("total") val total: Int = 0,
    @SerialName("patients") val patients: List<CaregiverPatientItemData> = emptyList()
)

@Serializable
data class UpdateCaregiverPermissionsRequest(
    @SerialName("relationship_id") val relationshipId: Int,
    @SerialName("can_view_care_plan") val canViewCarePlan: Boolean? = null,
    @SerialName("can_receive_summaries") val canReceiveSummaries: Boolean? = null,
    @SerialName("can_edit_assistance") val canEditAssistance: Boolean? = null,
    @SerialName("can_view_health_observations") val canViewHealthObservations: Boolean? = null,
    @SerialName("can_assist_appointments") val canAssistAppointments: Boolean? = null,
    @SerialName("can_schedule_care_tasks") val canScheduleCareTasks: Boolean? = null
)
