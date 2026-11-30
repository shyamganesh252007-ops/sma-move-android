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
    @SerialName("title") val title: String,
    @SerialName("description") val description: String? = null,
    @SerialName("category") val category: String? = null,
    @SerialName("duration_text") val durationText: String? = null,
    @SerialName("scheduled_time") val scheduledTime: String? = null,
    @SerialName("prescribed_by") val prescribedBy: String? = null,
    @Serializable(with = FlexibleBooleanSerializer::class)
    @SerialName("is_active") val isActive: Boolean = true,
    @Serializable(with = FlexibleBooleanSerializer::class)
    @SerialName("is_completed") val isCompleted: Boolean = false,
    @SerialName("completed_at") val completedAt: String? = null,
    @SerialName("completion_notes") val completionNotes: String? = null,
    @SerialName("steps") val steps: List<CareTaskStepData> = emptyList()
) {
    val isTaskCompleted: Boolean
        get() = isCompleted
}

@Serializable
data class CarePlanSummaryData(
    @SerialName("total_tasks") val totalTasks: Int = 0,
    @SerialName("completed_tasks") val completedTasks: Int = 0,
    @SerialName("progress_percent") val progressPercent: Int = 0,
    @SerialName("date") val date: String? = null
)

@Serializable
data class CarePlanResponseData(
    @SerialName("date") val date: String,
    @SerialName("summary") val summary: CarePlanSummaryData? = null,
    @SerialName("tasks") val tasks: List<CareTaskData> = emptyList()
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
