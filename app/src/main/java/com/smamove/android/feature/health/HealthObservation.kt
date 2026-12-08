package com.smamove.android.feature.health

import kotlinx.serialization.Serializable

/**
 * Patient-centred daily health observation record.
 *
 * All entries are self-reported by the patient, stored locally in encrypted storage by default,
 * and never interpreted as clinical diagnoses or arbitrary numeric scores.
 */
@Serializable
data class HealthObservation(
    val id: Long = System.currentTimeMillis(),
    val patientId: Int? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val calendarDate: String = "",
    val comfortAndPain: String = "",
    val comfortNotes: String = "",
    val energyAndFatigue: String = "",
    val energyNotes: String = "",
    val movementAndMobility: String = "",
    val movementNotes: String = "",
    val sleepAndRest: String = "",
    val sleepNotes: String = "",
    val breathingComfort: String = "",
    val breathingNotes: String = "",
    val eatingAndSwallowing: String = "",
    val eatingNotes: String = "",
    val emotionalWellbeing: String = "",
    val emotionalNotes: String = "",
    val whatWouldHelpToday: List<String> = emptyList(),
    val generalNotes: String = "",
    val isOptedInToShare: Boolean = false,
    val migratedFromJournal: Boolean = false
) {
    val hasUrgentRespiratoryOrSwallowingFlag: Boolean
        get() = breathingComfort in setOf("Effortful", "Difficulty lying flat") ||
            eatingAndSwallowing in setOf("Mild difficulty", "Choking / coughing")

    fun summaryTags(): List<Pair<String, String>> = buildList {
        if (emotionalWellbeing.isNotBlank()) add("Emotional" to emotionalWellbeing)
        if (comfortAndPain.isNotBlank()) add("Comfort & Pain" to comfortAndPain)
        if (energyAndFatigue.isNotBlank()) add("Energy & Fatigue" to energyAndFatigue)
        if (movementAndMobility.isNotBlank()) add("Movement & Mobility" to movementAndMobility)
        if (sleepAndRest.isNotBlank()) add("Sleep & Rest" to sleepAndRest)
        if (breathingComfort.isNotBlank()) add("Breathing Comfort" to breathingComfort)
        if (eatingAndSwallowing.isNotBlank()) add("Eating & Swallowing" to eatingAndSwallowing)
    }
}

enum class ProgressDateRange(val label: String, val days: Int?) {
    WEEK("Last 7 Days", 7),
    MONTH("Last 30 Days", 30),
    ALL("All Recorded", null)
}
