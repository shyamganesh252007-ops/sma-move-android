package com.smamove.android.feature

import com.smamove.android.feature.careplan.CarePlanTask
import com.smamove.android.feature.careplan.CarePlanViewModel
import com.smamove.android.feature.journal.JournalViewModel
import org.junit.Assert.assertEquals
import org.junit.Test

class DashboardDataViewModelTest {

    @Test
    fun carePlanTaskChangesUpdateCompletionCount() {
        val sampleTasks = listOf(
            CarePlanTask(id = 1, title = "Task 1", isCompleted = true),
            CarePlanTask(id = 2, title = "Task 2", isCompleted = false),
            CarePlanTask(id = 3, title = "Task 3", isCompleted = false),
            CarePlanTask(id = 4, title = "Task 4", isCompleted = false),
            CarePlanTask(id = 5, title = "Task 5", isCompleted = true)
        )
        val viewModel = CarePlanViewModel(sampleTasks)

        assertEquals(2, viewModel.completedCount)

        viewModel.toggleTask(taskId = 2)
        assertEquals(3, viewModel.completedCount)

        viewModel.toggleTask(taskId = 2)
        assertEquals(2, viewModel.completedCount)

        viewModel.toggleTask(taskId = -1)
        assertEquals(2, viewModel.completedCount)
    }

    @Test
    fun journalSavesTrimmedEntriesNewestFirst() {
        val viewModel = JournalViewModel()

        viewModel.saveEntry(
            mood = "Good",
            comfortLevel = "Comfortable",
            notes = "  First note  "
        )
        viewModel.saveEntry(
            mood = "Fair",
            comfortLevel = "Some discomfort",
            notes = "  Second note  "
        )

        assertEquals(2, viewModel.entries.size)
        assertEquals("Fair", viewModel.entries[0].mood)
        assertEquals("Second note", viewModel.entries[0].notes)
        assertEquals("Good", viewModel.entries[1].mood)
        assertEquals("First note", viewModel.entries[1].notes)
    }
}
