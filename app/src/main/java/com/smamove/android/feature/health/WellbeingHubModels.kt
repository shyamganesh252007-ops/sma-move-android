package com.smamove.android.feature.health

import kotlinx.serialization.Serializable

enum class EnergyPacingStatus(val label: String) {
    PLANNED("Planned"),
    COMPLETED("Completed"),
    POSTPONED("Postponed"),
    NEEDS_ASSISTANCE("Needs Assistance")
}

@Serializable
data class EnergyPacingItem(
    val id: Long = System.currentTimeMillis(),
    val patientId: Int? = null,
    val date: String = "",
    val timeLabel: String = "",
    val title: String = "",
    val isRestBreak: Boolean = false,
    val status: EnergyPacingStatus = EnergyPacingStatus.PLANNED,
    val notes: String = ""
)

enum class HelpPriority(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    URGENT("Urgent")
}

@Serializable
data class HelpMeTodayItem(
    val id: Long = System.currentTimeMillis(),
    val patientId: Int? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val calendarDate: String = "",
    val category: String = "",
    val notes: String = "",
    val priority: HelpPriority = HelpPriority.MEDIUM,
    val isResolved: Boolean = false
)

enum class CareReminderCategory(val label: String) {
    MEDICATION("Medication Schedule"),
    APPOINTMENT("Appointment"),
    CARE_PLAN("Care Plan Activity"),
    ROUTINE("Personal Routine")
}

@Serializable
data class CareReminderItem(
    val id: Long = System.currentTimeMillis(),
    val patientId: Int? = null,
    val title: String = "",
    val category: CareReminderCategory = CareReminderCategory.ROUTINE,
    val timeLabel: String = "09:00",
    val hourOfDay: Int = 9,
    val minute: Int = 0,
    val notes: String = "",
    val isCompleted: Boolean = false,
    val snoozedUntilMillis: Long? = null
)

@Serializable
data class VisitPrepData(
    val questionsToAsk: String = "",
    val changesNoticed: String = "",
    val personalNotes: String = "",
    val selectedDocumentIds: List<String> = emptyList()
)
