package com.smamove.android.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class JournalEntryData(
    @SerialName("id") val id: Int,
    @SerialName("patient_user_id") val patientUserId: Int,
    @SerialName("mood") val mood: String,
    @SerialName("comfort_level") val comfortLevel: String,
    @SerialName("fatigue_level") val fatigueLevel: String? = null,
    @Serializable(with = FlexibleBooleanSerializer::class)
    @SerialName("mobility_assistance_needed") val mobilityAssistanceNeeded: Boolean = false,
    @SerialName("notes") val notes: String? = null,
    @SerialName("symptom_notes") val symptomNotes: String? = null,
    @SerialName("entry_timestamp") val entryTimestamp: String? = null,
    @SerialName("created_at") val createdAt: String? = null
) {
    val mobilityAssistanceNeededInt: Int
        get() = if (mobilityAssistanceNeeded) 1 else 0
}

@Serializable
data class CreateJournalRequest(
    @SerialName("mood") val mood: String,
    @SerialName("comfort_level") val comfortLevel: String,
    @SerialName("fatigue_level") val fatigueLevel: String? = null,
    @Serializable(with = FlexibleBooleanSerializer::class)
    @SerialName("mobility_assistance_needed") val mobilityAssistanceNeeded: Boolean = false,
    @SerialName("notes") val notes: String? = null,
    @SerialName("symptom_notes") val symptomNotes: String? = null,
    @SerialName("patient_id") val patientId: Int? = null
)

@Serializable
data class CreateJournalResponseData(
    @SerialName("entry") val entry: JournalEntryData? = null,
    @SerialName("confirmation") val confirmation: String? = null
)
