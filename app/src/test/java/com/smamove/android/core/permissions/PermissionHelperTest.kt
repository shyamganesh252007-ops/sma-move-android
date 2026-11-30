package com.smamove.android.core.permissions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionHelperTest {

    @Test
    fun `evaluatePermissionStatus returns Granted when isGranted is true`() {
        val result = PermissionHelper.evaluatePermissionStatus(
            isGranted = true,
            hasRequestedBefore = true,
            shouldShowRationale = false
        )
        assertEquals(PermissionState.Granted, result)
    }

    @Test
    fun `evaluatePermissionStatus returns NotRequested when never requested before`() {
        val result = PermissionHelper.evaluatePermissionStatus(
            isGranted = false,
            hasRequestedBefore = false,
            shouldShowRationale = false
        )
        assertEquals(PermissionState.NotRequested, result)
    }

    @Test
    fun `evaluatePermissionStatus returns Denied with canRetry true when shouldShowRationale is true`() {
        val result = PermissionHelper.evaluatePermissionStatus(
            isGranted = false,
            hasRequestedBefore = true,
            shouldShowRationale = true
        )
        assertEquals(PermissionState.Denied(canRetry = true), result)
    }

    @Test
    fun `evaluatePermissionStatus returns PermanentlyDenied when requested before and rationale is false`() {
        val result = PermissionHelper.evaluatePermissionStatus(
            isGranted = false,
            hasRequestedBefore = true,
            shouldShowRationale = false
        )
        assertEquals(PermissionState.PermanentlyDenied, result)
    }

    @Test
    fun `permission constants match Android system values`() {
        assertEquals("android.permission.CAMERA", PermissionHelper.CAMERA_PERMISSION)
        assertEquals("android.permission.POST_NOTIFICATIONS", PermissionHelper.POST_NOTIFICATIONS_PERMISSION)
    }
}
