package com.smamove.android.feature.careplan

import org.junit.Assert.*
import org.junit.Test

/**
 * Unit tests verifying clinical content neutrality, absence of hardcoded demo tasks/protocols,
 * truthful representation of the empty care plan state, and reminder schedule isolation.
 */
class CarePlanClinicalNeutralityTest {

    @Test
    fun emptyCarePlan_displaysCorrectNeutralStateWithoutComplianceClaim() {
        val viewModel = CarePlanViewModel(initialTasks = emptyList())

        assertEquals(0, viewModel.totalCount)
        assertEquals(0, viewModel.completedCount)
        assertEquals(0, viewModel.remainingCount)
        assertFalse(viewModel.hasTasks)
        assertEquals(0f, viewModel.progressFraction, 0.001f)
        assertEquals(0, viewModel.progressPercent)

        // Empty state must show honest neutral message
        assertEquals("No care tasks scheduled today.", viewModel.getEncouragingMessage())
    }

    @Test
    fun defaultViewModel_containsNoFabricatedClinicalTasks() {
        val viewModel = CarePlanViewModel()

        // Production default must be strictly empty unless supplied by authenticated backend
        assertTrue("CarePlanViewModel must start empty by default", viewModel.tasks.isEmpty())

        viewModel.tasks.forEach { task ->
            assertFalse(task.title.contains("BiPAP", ignoreCase = true))
            assertFalse(task.title.contains("cough assist", ignoreCase = true))
            assertFalse(task.title.contains("Demo", ignoreCase = true))
        }
    }

    @Test
    fun emptyState_doesNotContainMisleadingFilterOrCategoryInstructions() {
        val viewModel = CarePlanViewModel(initialTasks = emptyList())
        val emptyMessage = viewModel.getEncouragingMessage()

        // Must not instruct patient to "Select All" when empty
        assertFalse(emptyMessage.contains("Select All", ignoreCase = true))
        assertFalse(emptyMessage.contains("Select 'All'", ignoreCase = true))
        assertFalse(emptyMessage.contains("0%", ignoreCase = true))
        assertFalse(emptyMessage.contains("failed", ignoreCase = true))
        assertFalse(emptyMessage.contains("non-compliant", ignoreCase = true))
    }

    @Test
    fun reminders_noGenericClinicalRemindersForPatientWithoutSchedule() {
        val viewModel = CarePlanViewModel(initialTasks = emptyList())

        // Tasks list is empty, meaning no scheduled care plan reminders can be fabricated
        val availableReminders = viewModel.tasks.map { "${it.title} (${it.scheduledTime})" }
        assertTrue("No reminders must exist when care plan is empty", availableReminders.isEmpty())

        // Ensure universal BiPAP or mobility reminders are never present
        assertFalse(availableReminders.any { it.contains("BiPAP", ignoreCase = true) })
        assertFalse(availableReminders.any { it.contains("Mobility & Stretch", ignoreCase = true) })
    }

    @Test
    fun reminders_legitimatePatientSpecificRemindersArePreserved() {
        val legitimateTasks = listOf(
            CarePlanTask(
                id = 10,
                title = "Evening Range of Motion",
                description = "Prescribed limb flexion routine",
                category = "Mobility",
                scheduledTime = "07:00 PM"
            ),
            CarePlanTask(
                id = 11,
                title = "Hydration Check",
                description = "Ensure fluid target reached",
                category = "Hydration",
                scheduledTime = "02:00 PM"
            )
        )

        val viewModel = CarePlanViewModel(initialTasks = legitimateTasks)

        assertEquals(2, viewModel.tasks.size)
        val reminderLabels = viewModel.tasks.map { "${it.title} (${it.scheduledTime})" }

        assertEquals(2, reminderLabels.size)
        assertTrue(reminderLabels.contains("Evening Range of Motion (07:00 PM)"))
        assertTrue(reminderLabels.contains("Hydration Check (02:00 PM)"))

        // Reminders originate strictly from the patient's actual tasks
        assertEquals(10, viewModel.tasks[0].id)
        assertEquals(11, viewModel.tasks[1].id)
    }
}
