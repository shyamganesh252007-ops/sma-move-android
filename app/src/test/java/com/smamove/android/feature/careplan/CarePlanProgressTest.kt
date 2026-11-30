package com.smamove.android.feature.careplan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests verifying progress calculations, reactive state updates,
 * empty state handling, and encouraging messaging for the Today's Progress card.
 */
class CarePlanProgressTest {

    private val sampleTasks = listOf(
        CarePlanTask(id = 1, title = "Task 1", category = "Routine", isCompleted = true),
        CarePlanTask(id = 2, title = "Task 2", category = "Routine", isCompleted = false),
        CarePlanTask(id = 3, title = "Task 3", category = "Routine", isCompleted = false),
        CarePlanTask(id = 4, title = "Task 4", category = "Routine", isCompleted = false),
        CarePlanTask(id = 5, title = "Task 5", category = "Routine", isCompleted = true)
    )

    @Test
    fun defaultViewModel_startsEmptyWithoutFabricatedUniversalTasks() {
        val viewModel = CarePlanViewModel()

        assertEquals(0, viewModel.totalCount)
        assertEquals(0, viewModel.completedCount)
        assertEquals(0, viewModel.remainingCount)
        assertFalse(viewModel.hasTasks)
        assertFalse(viewModel.isAllCompleted)
        assertEquals(0f, viewModel.progressFraction, 0.001f)
        assertEquals(0, viewModel.progressPercent)
        assertEquals(
            "No care tasks scheduled today.",
            viewModel.getEncouragingMessage()
        )
    }

    @Test
    fun sampleTasks_calculatesCorrectInitialProgress() {
        val viewModel = CarePlanViewModel(initialTasks = sampleTasks)

        assertEquals(5, viewModel.totalCount)
        assertEquals(2, viewModel.completedCount)
        assertEquals(3, viewModel.remainingCount)
        assertTrue(viewModel.hasTasks)
        assertFalse(viewModel.isAllCompleted)

        // 2 of 5 = 40%
        assertEquals(0.4f, viewModel.progressFraction, 0.001f)
        assertEquals(40, viewModel.progressPercent)

        // Encouraging message for 40% (partial, >0% and <50%)
        assertEquals(
            "A positive start! Take things at your own comfortable pace.",
            viewModel.getEncouragingMessage()
        )
    }

    @Test
    fun toggleTask_updatesProgressAndEncouragingMessageImmediately() {
        val viewModel = CarePlanViewModel(initialTasks = sampleTasks)

        // Toggle Task 2 (was false -> now true: 3 of 5 = 60%)
        viewModel.toggleTask(2)
        assertEquals(3, viewModel.completedCount)
        assertEquals(0.6f, viewModel.progressFraction, 0.001f)
        assertEquals(60, viewModel.progressPercent)
        assertEquals(
            "Over halfway there! Great momentum on today's routine.",
            viewModel.getEncouragingMessage()
        )

        // Complete remaining tasks: 3 and 4 -> 5 of 5 = 100%
        viewModel.setTaskCompleted(3, true)
        viewModel.setTaskCompleted(4, true)

        assertEquals(5, viewModel.completedCount)
        assertEquals(1.0f, viewModel.progressFraction, 0.001f)
        assertEquals(100, viewModel.progressPercent)
        assertTrue(viewModel.isAllCompleted)
        assertEquals(
            "All care tasks completed today. Well done taking care of your rhythm!",
            viewModel.getEncouragingMessage()
        )

        // Undo task completion: undo 1 and 2
        viewModel.toggleTask(1)
        assertEquals(4, viewModel.completedCount)
        assertEquals(80, viewModel.progressPercent)
        assertFalse(viewModel.isAllCompleted)
    }

    @Test
    fun zeroCompletedTasks_showsReadyMessage() {
        val viewModel = CarePlanViewModel(initialTasks = sampleTasks)

        // Uncheck all initially completed tasks (1 and 5)
        viewModel.setTaskCompleted(1, false)
        viewModel.setTaskCompleted(5, false)

        assertEquals(0, viewModel.completedCount)
        assertEquals(0.0f, viewModel.progressFraction, 0.001f)
        assertEquals(0, viewModel.progressPercent)
        assertFalse(viewModel.isAllCompleted)
        assertEquals(
            "Ready when you are. Take your care rhythm one step at a time.",
            viewModel.getEncouragingMessage()
        )
    }

    @Test
    fun emptyTasks_handlesEmptyStateTruthfullyWithoutZeroPercentClaim() {
        val emptyViewModel = CarePlanViewModel(initialTasks = emptyList())

        assertEquals(0, emptyViewModel.totalCount)
        assertEquals(0, emptyViewModel.completedCount)
        assertEquals(0, emptyViewModel.remainingCount)
        assertFalse(emptyViewModel.hasTasks)
        assertFalse(emptyViewModel.isAllCompleted)
        assertEquals(0f, emptyViewModel.progressFraction, 0.001f)
        assertEquals(0, emptyViewModel.progressPercent)

        // Crucial requirement: If no tasks exist, show "No care tasks scheduled today"
        assertEquals(
            "No care tasks scheduled today.",
            emptyViewModel.getEncouragingMessage()
        )
    }

    @Test
    fun singleTaskPlan_calculatesProgressAccurately() {
        val singleTask = CarePlanTask(
            id = 99,
            title = "Evening Positioning Check",
            description = "Ensure comfortable wheelchair lumbar support.",
            category = "Positioning",
            duration = "5 mins",
            isCompleted = false
        )
        val viewModel = CarePlanViewModel(listOf(singleTask))

        assertEquals(1, viewModel.totalCount)
        assertEquals(0, viewModel.completedCount)
        assertEquals(0, viewModel.progressPercent)

        viewModel.toggleTask(99)
        assertEquals(1, viewModel.completedCount)
        assertEquals(100, viewModel.progressPercent)
        assertTrue(viewModel.isAllCompleted)
    }

    @Test
    fun nonClinicalAssurance_messagesDoNotClaimDiagnosticValue() {
        val viewModel = CarePlanViewModel(initialTasks = sampleTasks)
        val allMessages = listOf(
            viewModel.getEncouragingMessage(),
            CarePlanViewModel(initialTasks = emptyList()).getEncouragingMessage()
        )

        allMessages.forEach { msg ->
            assertFalse(msg.contains("diagnosis", ignoreCase = true))
            assertFalse(msg.contains("score", ignoreCase = true))
            assertFalse(msg.contains("clinical", ignoreCase = true))
            assertFalse(msg.contains("prescription", ignoreCase = true))
        }
    }
}
