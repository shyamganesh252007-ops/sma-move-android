package com.smamove.android.feature.journal

import kotlinx.serialization.Serializable

/**
 * Harmonized data model for patient daily wellbeing reflections.
 *
 * Cleanly separates energy, fatigue, comfort, and mobility/respiratory observations
 * without overloading fields or inferring clinical/diagnostic metrics.
 *
 * All selections represent self-reported patient observations.
 */
@Serializable
data class JournalEntry(
    val id: Long = System.currentTimeMillis(),
    val patientId: Int? = null,
    val energyLevel: String = "",
    val fatigueLevel: String = "",
    val comfortLevel: String = "",
    val mobilityObservation: String = "",
    val respiratoryComfortObservation: String = "",
    val upperBodyTensionObservation: String = "",
    val symptomNotes: String = "",
    val personalNotes: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val calendarDate: String = "",
    val mobilityAssistanceNeeded: Boolean = false,
    val mood: String = energyLevel,
    val notes: String = personalNotes
) {
    /**
     * Backward-compatibility property for callers expecting 'notes'.
     */
    val displayNotes: String
        get() = personalNotes.ifBlank { notes }.ifBlank { symptomNotes }

    /**
     * Helper to get a human-readable display string for energy rating.
     */
    val displayEnergy: String
        get() = energyLevel.ifBlank { mood }.ifBlank { "Steady" }
}
