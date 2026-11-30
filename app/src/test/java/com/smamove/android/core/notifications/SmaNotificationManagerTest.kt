package com.smamove.android.core.notifications

import org.junit.Assert.assertEquals
import org.junit.Test

class SmaNotificationManagerTest {

    @Test
    fun `channel IDs conform to SMA-Move specification`() {
        assertEquals("sma_care_plan_reminders", SmaNotificationManager.CHANNEL_CARE_PLAN_ID)
        assertEquals("sma_appointment_notices", SmaNotificationManager.CHANNEL_APPOINTMENTS_ID)
        assertEquals("sma_evening_reflections", SmaNotificationManager.CHANNEL_REFLECTIONS_ID)
    }
}
