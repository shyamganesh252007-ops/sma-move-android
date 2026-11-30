package com.smamove.android.feature.caregiver

import androidx.compose.runtime.mutableStateListOf

data class CaregiverMember(
    val id: String,
    val name: String,
    val contact: String,
    val relation: String,
    val status: String, // "Active", "Pending Review", "Invited"
    val canViewCarePlan: Boolean = true,
    val canReceiveSummaries: Boolean = true,
    val canEditAssistance: Boolean = false,
    val addedDate: String = "24 Oct 2026"
)

object CaregiverStore {
    val caregivers = mutableStateListOf<CaregiverMember>()

    fun addCaregiver(
        name: String,
        contact: String,
        relation: String,
        canViewCarePlan: Boolean,
        canReceiveSummaries: Boolean
    ): CaregiverMember {
        val member = CaregiverMember(
            id = System.currentTimeMillis().toString(),
            name = name.trim(),
            contact = contact.trim(),
            relation = relation,
            status = "Invited (Local Demo)",
            canViewCarePlan = canViewCarePlan,
            canReceiveSummaries = canReceiveSummaries,
            addedDate = "Today"
        )
        caregivers.add(0, member)
        return member
    }

    fun removeCaregiver(id: String) {
        caregivers.removeAll { it.id == id }
    }

    fun approveCaregiver(id: String) {
        val index = caregivers.indexOfFirst { it.id == id }
        if (index >= 0) {
            val item = caregivers[index]
            caregivers[index] = item.copy(status = "Active")
        }
    }
}

