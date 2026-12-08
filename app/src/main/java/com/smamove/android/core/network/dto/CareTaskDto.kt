package com.smamove.android.core.network.dto

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull

/**
 * Robust serializer capable of decoding booleans whether delivered as JSON booleans (`true`/`false`),
 * integers (`1`/`0`), or strings (`"1"`/`"0"`/`"true"`/`"false"`).
 */
object FlexibleBooleanSerializer : KSerializer<Boolean> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleBoolean", PrimitiveKind.BOOLEAN)

    override fun serialize(encoder: Encoder, value: Boolean) {
        encoder.encodeBoolean(value)
    }

    override fun deserialize(decoder: Decoder): Boolean {
        return if (decoder is JsonDecoder) {
            val element = decoder.decodeJsonElement()
            if (element is JsonPrimitive) {
                element.booleanOrNull
                    ?: (element.intOrNull?.let { it != 0 })
                    ?: (element.content.equals("true", ignoreCase = true) || element.content == "1")
            } else {
                false
            }
        } else {
            decoder.decodeBoolean()
        }
    }
}

@Serializable
data class CareTaskStepData(
    @SerialName("id") val id: Int,
    @SerialName("task_id") val taskId: Int? = null,
    @SerialName("step_number") val stepNumber: Int,
    @SerialName("instruction") val instruction: String,
    @SerialName("title") val title: String? = null
)

@Serializable
data class CareTaskData(
    @SerialName("id") val id: Int,
    @SerialName("patient_user_id") val patientUserId: Int? = null,
    @SerialName("created_by_user_id") val createdByUserId: Int? = null,
    @SerialName("created_by_role") val createdByRole: String = "patient",
    @SerialName("task_source") val taskSource: String = "patient",
    @SerialName("title") val title: String,
    @SerialName("description") val description: String? = null,
    @SerialName("category") val category: String? = null,
    @SerialName("duration_text") val durationText: String? = null,
    @SerialName("scheduled_time") val scheduledTime: String? = null,
    @SerialName("schedule_type") val scheduleType: String = "daily",
    @SerialName("scheduled_date") val scheduledDate: String? = null,
    @SerialName("recurrence_days") val recurrenceDays: String? = null,
    @Serializable(with = FlexibleBooleanSerializer::class)
    @SerialName("reminder_enabled") val reminderEnabled: Boolean = false,
    @SerialName("reminder_minutes_before") val reminderMinutesBefore: Int = 0,
    @SerialName("prescribed_by") val prescribedBy: String? = null,
    @Serializable(with = FlexibleBooleanSerializer::class)
    @SerialName("is_active") val isActive: Boolean = true,
    @Serializable(with = FlexibleBooleanSerializer::class)
    @SerialName("is_completed") val isCompleted: Boolean = false,
    @SerialName("occurrence_status") val occurrenceStatus: String = "pending",
    @SerialName("occurrence_date") val occurrenceDate: String? = null,
    @SerialName("completed_at") val completedAt: String? = null,
    @SerialName("completion_notes") val completionNotes: String? = null,
    @SerialName("assistance_note") val assistanceNote: String? = null,
    @SerialName("assistance_provider_note") val assistanceProviderNote: String? = null,
    @SerialName("skip_reason") val skipReason: String? = null,
    @SerialName("postponed_to_date") val postponedToDate: String? = null,
    @SerialName("recommendation_status") val recommendationStatus: String = "none",
    @SerialName("safety_instructions") val safetyInstructions: String? = null,
    @SerialName("responded_at") val respondedAt: String? = null,
    @SerialName("recommended_by_name") val recommendedByName: String? = null,
    @SerialName("steps") val steps: List<CareTaskStepData> = emptyList()
) {
    val isTaskCompleted: Boolean
        get() = isCompleted || occurrenceStatus == "completed" || occurrenceStatus == "assistance_provided"
}

@Serializable
data class CarePlanSummaryData(
    @SerialName("total_tasks") val totalTasks: Int = 0,
    @SerialName("completed_tasks") val completedTasks: Int = 0,
    @SerialName("pending_tasks") val pendingTasks: Int = 0,
    @SerialName("assistance_requests") val assistanceRequests: Int = 0,
    @SerialName("progress_percent") val progressPercent: Int = 0,
    @SerialName("date") val date: String? = null
)

@Serializable
data class CareTaskActivityItemData(
    @SerialName("id") val id: Int = 0,
    @SerialName("task_id") val taskId: Int = 0,
    @SerialName("task_title") val taskTitle: String = "",
    @SerialName("occurrence_date") val occurrenceDate: String = "",
    @SerialName("actor_user_id") val actorUserId: Int = 0,
    @SerialName("actor_role") val actorRole: String = "",
    @SerialName("action") val action: String = "",
    @SerialName("status_from") val statusFrom: String? = null,
    @SerialName("status_to") val statusTo: String = "",
    @SerialName("note") val note: String? = null,
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
data class CarePlanResponseData(
    @SerialName("date") val date: String,
    @SerialName("summary") val summary: CarePlanSummaryData? = null,
    @SerialName("tasks") val tasks: List<CareTaskData> = emptyList(),
    @SerialName("upcoming_tasks") val upcomingTasks: List<CareTaskData> = emptyList(),
    @SerialName("assistance_requests") val assistanceRequests: List<CareTaskData> = emptyList(),
    @SerialName("recent_activity") val recentActivity: List<CareTaskActivityItemData> = emptyList()
)

@Serializable
data class ToggleTaskRequest(
    @SerialName("task_id") val taskId: Int,
    @SerialName("is_completed") val isCompleted: Boolean,
    @SerialName("completed_date") val completedDate: String? = null,
    @SerialName("notes") val notes: String? = null,
    @SerialName("patient_id") val patientId: Int? = null
)

@Serializable
data class ToggleTaskData(
    @SerialName("task_id") val taskId: Int,
    @Serializable(with = FlexibleBooleanSerializer::class)
    @SerialName("is_completed") val isCompleted: Boolean,
    @SerialName("completed_date") val completedDate: String,
    @SerialName("completed_at") val completedAt: String? = null
)

@Serializable
data class ScheduleCareTaskRequest(
    @SerialName("patient_id") val patientId: Int? = null,
    @SerialName("title") val title: String,
    @SerialName("description") val description: String = "",
    @SerialName("category") val category: String,
    @SerialName("scheduled_time") val scheduledTime: String = "09:00 AM",
    @SerialName("duration_text") val durationText: String = "15 mins",
    @SerialName("schedule_type") val scheduleType: String = "one_time",
    @SerialName("scheduled_date") val scheduledDate: String? = null,
    @SerialName("recurrence_days") val recurrenceDays: String? = null,
    @SerialName("reminder_enabled") val reminderEnabled: Boolean = false,
    @SerialName("reminder_minutes_before") val reminderMinutesBefore: Int = 0
)

@Serializable
data class UpdateCareTaskRequest(
    @SerialName("task_id") val taskId: Int,
    @SerialName("patient_id") val patientId: Int? = null,
    @SerialName("title") val title: String,
    @SerialName("description") val description: String = "",
    @SerialName("category") val category: String,
    @SerialName("scheduled_time") val scheduledTime: String = "09:00 AM",
    @SerialName("duration_text") val durationText: String = "15 mins",
    @SerialName("schedule_type") val scheduleType: String = "one_time",
    @SerialName("scheduled_date") val scheduledDate: String? = null,
    @SerialName("recurrence_days") val recurrenceDays: String? = null,
    @SerialName("reminder_enabled") val reminderEnabled: Boolean = false,
    @SerialName("reminder_minutes_before") val reminderMinutesBefore: Int = 0
)

@Serializable
data class CancelCareTaskRequest(
    @SerialName("task_id") val taskId: Int,
    @SerialName("patient_id") val patientId: Int? = null,
    @SerialName("reason") val reason: String? = null
)

@Serializable
data class UpdateTaskStatusRequest(
    @SerialName("task_id") val taskId: Int,
    @SerialName("status") val status: String,
    @SerialName("occurrence_date") val occurrenceDate: String? = null,
    @SerialName("patient_id") val patientId: Int? = null,
    @SerialName("note") val note: String? = null,
    @SerialName("postponed_to_date") val postponedToDate: String? = null
)

@Serializable
data class CareTaskMutationResponseData(
    @SerialName("task") val task: CareTaskData? = null,
    @SerialName("summary") val summary: CarePlanSummaryData? = null
)

@Serializable
data class CareTaskHistoryResponseData(
    @SerialName("history") val history: List<CareTaskActivityItemData> = emptyList()
)

@Serializable
data class RecommendCareTaskRequest(
    @SerialName("patient_id") val patientId: Int,
    @SerialName("title") val title: String,
    @SerialName("description") val description: String = "",
    @SerialName("safety_instructions") val safetyInstructions: String? = null,
    @SerialName("category") val category: String,
    @SerialName("scheduled_time") val scheduledTime: String = "09:00 AM",
    @SerialName("duration_text") val durationText: String = "15 mins",
    @SerialName("schedule_type") val scheduleType: String = "daily",
    @SerialName("scheduled_date") val scheduledDate: String? = null,
    @SerialName("recurrence_days") val recurrenceDays: String? = null
)

@Serializable
data class RespondRecommendationRequest(
    @SerialName("task_id") val taskId: Int,
    @SerialName("action") val action: String,
    @SerialName("note") val note: String? = null
)

@Serializable
data class CareRecommendationsListData(
    @SerialName("recommendations") val recommendations: List<CareTaskData> = emptyList(),
    @SerialName("pending_count") val pendingCount: Int = 0,
    @SerialName("total_count") val totalCount: Int = 0
)

@Serializable
data class CareRecommendationMutationData(
    @SerialName("recommendation") val recommendation: CareTaskData? = null
)
