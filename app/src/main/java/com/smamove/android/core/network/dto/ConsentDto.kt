package com.smamove.android.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ConsentItemData(
    @Serializable(with = FlexibleBooleanSerializer::class)
    @SerialName("is_granted") val isGranted: Boolean = false,
    @SerialName("granted_at") val grantedAt: String? = null,
    @SerialName("revoked_at") val revokedAt: String? = null
) {
    val isGrantedInt: Int
        get() = if (isGranted) 1 else 0
}

@Serializable
data class ConsentPreferencesData(
    @SerialName("camera_tracking") val cameraTracking: ConsentItemData? = null,
    @SerialName("caregiver_sharing") val caregiverSharing: ConsentItemData? = null,
    @SerialName("clinical_sharing") val clinicalSharing: ConsentItemData? = null
)

@Serializable
data class UpdateConsentRequest(
    @SerialName("consent_type") val consentType: String,
    @Serializable(with = FlexibleBooleanSerializer::class)
    @SerialName("is_granted") val isGranted: Boolean
)
