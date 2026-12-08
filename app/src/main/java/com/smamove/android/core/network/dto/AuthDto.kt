package com.smamove.android.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import com.smamove.android.core.network.ApiClient

@Serializable
data class LoginRequest(
    @SerialName("email") val email: String,
    @SerialName("password") val password: String
)

@Serializable
data class SignupRequest(
    @SerialName("full_name") val fullName: String,
    @SerialName("email") val email: String,
    @SerialName("password") val password: String,
    @SerialName("role") val role: String
)

@Serializable
data class VerifyEmailRequest(
    @SerialName("email") val email: String,
    @SerialName("code") val code: String
)

@Serializable
data class ForgotPasswordRequest(
    @SerialName("email") val email: String
)

@Serializable
data class ForgotPasswordData(
    @SerialName("message") val message: String = "",
    @SerialName("dev_reset_token") val devResetToken: String? = null
)

@Serializable
data class ResetPasswordRequest(
    @SerialName("token") val token: String,
    @SerialName("new_password") val newPassword: String
)

@Serializable
data class AuthTokensData(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String,
    @SerialName("token_type") val tokenType: String = "Bearer",
    @SerialName("expires_in") val expiresIn: Long = 86400L
)

@Serializable
data class PatientProfileDetails(
    @SerialName("date_of_birth") val dateOfBirth: String? = null,
    @SerialName("preferred_language") val preferredLanguage: String? = null,
    @SerialName("emergency_contact_name") val emergencyContactName: String? = null,
    @SerialName("emergency_contact_phone") val emergencyContactPhone: String? = null,
    @SerialName("profile_completed") val profileCompleted: Int? = null
)

@Serializable
data class CaregiverProfileDetails(
    @SerialName("contact_number") val contactNumber: String? = null,
    @SerialName("relationship_description") val relationshipDescription: String? = null
)

@Serializable
data class ProfessionalProfileDetails(
    @SerialName("professional_title") val professionalTitle: String? = null,
    @SerialName("qualification") val qualification: String? = null,
    @SerialName("registration_number") val registrationNumber: String? = null,
    @SerialName("institution_name") val institutionName: String? = null,
    @SerialName("verification_status") val verificationStatus: String? = null
)

@Serializable
data class UserData(
    @SerialName("id") val id: Int,
    @SerialName("full_name") val fullName: String,
    @SerialName("email") val email: String,
    @SerialName("role") val role: String,
    @SerialName("account_status") val accountStatus: String,
    @SerialName("email_verified_at") val emailVerifiedAt: String? = null,
    @SerialName("email_verified") val emailVerified: Boolean? = null,
    @SerialName("activation_notice") val activationNotice: String? = null,
    @SerialName("dev_verification_code") val devVerificationCode: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("profile") val rawProfile: JsonObject? = null
) {
    val isEmailVerified: Boolean
        get() = emailVerified == true || !emailVerifiedAt.isNullOrBlank()

    val patientProfile: PatientProfileDetails?
        get() = if (role.equals("patient", ignoreCase = true)) {
            rawProfile?.let {
                try {
                    ApiClient.jsonConfiguration.decodeFromJsonElement(PatientProfileDetails.serializer(), it)
                } catch (_: Exception) { null }
            }
        } else null

    val caregiverProfile: CaregiverProfileDetails?
        get() = if (role.equals("caregiver", ignoreCase = true)) {
            rawProfile?.let {
                try {
                    ApiClient.jsonConfiguration.decodeFromJsonElement(CaregiverProfileDetails.serializer(), it)
                } catch (_: Exception) { null }
            }
        } else null

    val professionalProfile: ProfessionalProfileDetails?
        get() = if (role.equals("professional", ignoreCase = true)) {
            rawProfile?.let {
                try {
                    ApiClient.jsonConfiguration.decodeFromJsonElement(ProfessionalProfileDetails.serializer(), it)
                } catch (_: Exception) { null }
            }
        } else null
}

@Serializable
data class LoginData(
    @SerialName("access_token") val accessToken: String? = null,
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("token_type") val tokenType: String = "Bearer",
    @SerialName("expires_at") val expiresAt: String? = null,
    @SerialName("tokens") val rawTokens: AuthTokensData? = null,
    @SerialName("user") val user: UserData
) {
    /**
     * Backward-compatible accessor for existing test suites and consumers.
     */
    val tokens: AuthTokensData
        get() = rawTokens ?: AuthTokensData(
            accessToken = accessToken ?: "",
            refreshToken = refreshToken ?: "",
            tokenType = tokenType
        )

    val resolvedAccessToken: String
        get() = accessToken ?: rawTokens?.accessToken ?: ""

    val resolvedRefreshToken: String
        get() = refreshToken ?: rawTokens?.refreshToken ?: ""
}

