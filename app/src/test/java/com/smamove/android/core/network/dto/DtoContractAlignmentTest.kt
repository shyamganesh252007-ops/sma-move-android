package com.smamove.android.core.network.dto

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests verifying contract alignment between Android DTOs and PHP backend responses.
 *
 * Verifies flexible serialization/deserialization for:
 * 1. JournalDto (JournalEntryData, CreateJournalRequest)
 *    - Boolean true / false
 *    - Integer 1 / 0
 *    - Missing / default values
 * 2. ConsentDto (ConsentItemData, ConsentPreferencesData, UpdateConsentRequest)
 *    - Boolean true / false
 *    - Integer 1 / 0
 *    - Missing / default values
 * 3. Existing DTO behavior regression verification (CareTaskData, ToggleTaskData)
 */
class DtoContractAlignmentTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
        coerceInputValues = true
    }

    // =========================================================================
    // 1. Wellbeing Journal DTO Tests
    // =========================================================================

    @Test
    fun journalEntryData_deserializesWithBooleanTrue() {
        val payload = """
            {
                "id": 101,
                "patient_user_id": 42,
                "mood": "Energized",
                "comfort_level": "Good",
                "fatigue_level": "Low",
                "mobility_assistance_needed": true,
                "notes": "Morning walk completed",
                "symptom_notes": "None",
                "entry_timestamp": "2026-11-20 08:30:00",
                "created_at": "2026-11-20 08:30:00"
            }
        """.trimIndent()

        val entry = json.decodeFromString<JournalEntryData>(payload)
        assertTrue(entry.mobilityAssistanceNeeded)
        assertEquals(1, entry.mobilityAssistanceNeededInt)
        assertEquals(101, entry.id)
        assertEquals(42, entry.patientUserId)
        assertEquals("Energized", entry.mood)
        assertEquals("Good", entry.comfortLevel)
    }

    @Test
    fun journalEntryData_deserializesWithBooleanFalse() {
        val payload = """
            {
                "id": 102,
                "patient_user_id": 42,
                "mood": "Calm",
                "comfort_level": "Stable",
                "fatigue_level": "Mild",
                "mobility_assistance_needed": false,
                "notes": "Resting comfortably"
            }
        """.trimIndent()

        val entry = json.decodeFromString<JournalEntryData>(payload)
        assertFalse(entry.mobilityAssistanceNeeded)
        assertEquals(0, entry.mobilityAssistanceNeededInt)
        assertEquals(102, entry.id)
        assertEquals("Calm", entry.mood)
    }

    @Test
    fun journalEntryData_deserializesWithInteger1() {
        val payload = """
            {
                "id": 103,
                "patient_user_id": 42,
                "mood": "Tired",
                "comfort_level": "Moderate",
                "mobility_assistance_needed": 1
            }
        """.trimIndent()

        val entry = json.decodeFromString<JournalEntryData>(payload)
        assertTrue(entry.mobilityAssistanceNeeded)
        assertEquals(1, entry.mobilityAssistanceNeededInt)
    }

    @Test
    fun journalEntryData_deserializesWithInteger0() {
        val payload = """
            {
                "id": 104,
                "patient_user_id": 42,
                "mood": "Energetic",
                "comfort_level": "High",
                "mobility_assistance_needed": 0
            }
        """.trimIndent()

        val entry = json.decodeFromString<JournalEntryData>(payload)
        assertFalse(entry.mobilityAssistanceNeeded)
        assertEquals(0, entry.mobilityAssistanceNeededInt)
    }

    @Test
    fun journalEntryData_handlesMissingMobilityAssistanceDefaultValue() {
        val payload = """
            {
                "id": 105,
                "patient_user_id": 42,
                "mood": "Neutral",
                "comfort_level": "Fair"
            }
        """.trimIndent()

        val entry = json.decodeFromString<JournalEntryData>(payload)
        assertFalse(entry.mobilityAssistanceNeeded)
        assertEquals(0, entry.mobilityAssistanceNeededInt)
    }

    @Test
    fun journalEntryData_handlesStringBooleanValues() {
        val payloadTrue = """{"id":1,"patient_user_id":1,"mood":"M","comfort_level":"C","mobility_assistance_needed":"true"}"""
        val payloadFalse = """{"id":2,"patient_user_id":1,"mood":"M","comfort_level":"C","mobility_assistance_needed":"false"}"""
        val payloadString1 = """{"id":3,"patient_user_id":1,"mood":"M","comfort_level":"C","mobility_assistance_needed":"1"}"""
        val payloadString0 = """{"id":4,"patient_user_id":1,"mood":"M","comfort_level":"C","mobility_assistance_needed":"0"}"""

        assertTrue(json.decodeFromString<JournalEntryData>(payloadTrue).mobilityAssistanceNeeded)
        assertFalse(json.decodeFromString<JournalEntryData>(payloadFalse).mobilityAssistanceNeeded)
        assertTrue(json.decodeFromString<JournalEntryData>(payloadString1).mobilityAssistanceNeeded)
        assertFalse(json.decodeFromString<JournalEntryData>(payloadString0).mobilityAssistanceNeeded)
    }

    @Test
    fun journalEntryData_serializesToBooleanJson() {
        val entry = JournalEntryData(
            id = 200,
            patientUserId = 10,
            mood = "Good",
            comfortLevel = "Stable",
            mobilityAssistanceNeeded = true
        )

        val encoded = json.encodeToString(entry)
        assertTrue(encoded.contains("\"mobility_assistance_needed\":true"))

        val roundTrip = json.decodeFromString<JournalEntryData>(encoded)
        assertTrue(roundTrip.mobilityAssistanceNeeded)
        assertEquals(entry.id, roundTrip.id)
    }

    @Test
    fun createJournalRequest_flexiblyDecodesAndEncodes() {
        val requestTrue = json.decodeFromString<CreateJournalRequest>(
            """{"mood":"Good","comfort_level":"High","mobility_assistance_needed":1}"""
        )
        assertTrue(requestTrue.mobilityAssistanceNeeded)

        val requestFalse = json.decodeFromString<CreateJournalRequest>(
            """{"mood":"Good","comfort_level":"High","mobility_assistance_needed":0}"""
        )
        assertFalse(requestFalse.mobilityAssistanceNeeded)

        val requestMissing = json.decodeFromString<CreateJournalRequest>(
            """{"mood":"Good","comfort_level":"High"}"""
        )
        assertFalse(requestMissing.mobilityAssistanceNeeded)

        val encoded = json.encodeToString(CreateJournalRequest(
            mood = "Happy",
            comfortLevel = "Comfortable",
            mobilityAssistanceNeeded = true
        ))
        assertTrue(encoded.contains("\"mobility_assistance_needed\":true"))
    }

    // =========================================================================
    // 2. Consent DTO Tests
    // =========================================================================

    @Test
    fun consentItemData_deserializesWithBooleanTrue() {
        val payload = """
            {
                "is_granted": true,
                "granted_at": "2026-11-20 09:00:00",
                "revoked_at": null
            }
        """.trimIndent()

        val item = json.decodeFromString<ConsentItemData>(payload)
        assertTrue(item.isGranted)
        assertEquals(1, item.isGrantedInt)
        assertEquals("2026-11-20 09:00:00", item.grantedAt)
        assertNull(item.revokedAt)
    }

    @Test
    fun consentItemData_deserializesWithBooleanFalse() {
        val payload = """
            {
                "is_granted": false,
                "granted_at": "2026-11-19 14:00:00",
                "revoked_at": "2026-11-20 10:15:00"
            }
        """.trimIndent()

        val item = json.decodeFromString<ConsentItemData>(payload)
        assertFalse(item.isGranted)
        assertEquals(0, item.isGrantedInt)
        assertEquals("2026-11-19 14:00:00", item.grantedAt)
        assertEquals("2026-11-20 10:15:00", item.revokedAt)
    }

    @Test
    fun consentItemData_deserializesWithInteger1() {
        val payload = """
            {
                "is_granted": 1,
                "granted_at": "2026-11-20 11:00:00",
                "revoked_at": null
            }
        """.trimIndent()

        val item = json.decodeFromString<ConsentItemData>(payload)
        assertTrue(item.isGranted)
        assertEquals(1, item.isGrantedInt)
        assertEquals("2026-11-20 11:00:00", item.grantedAt)
        assertNull(item.revokedAt)
    }

    @Test
    fun consentItemData_deserializesWithInteger0() {
        val payload = """
            {
                "is_granted": 0,
                "granted_at": null,
                "revoked_at": "2026-11-20 11:30:00"
            }
        """.trimIndent()

        val item = json.decodeFromString<ConsentItemData>(payload)
        assertFalse(item.isGranted)
        assertEquals(0, item.isGrantedInt)
        assertNull(item.grantedAt)
        assertEquals("2026-11-20 11:30:00", item.revokedAt)
    }

    @Test
    fun consentItemData_handlesMissingIsGrantedDefaultValue() {
        val payload = """
            {
                "granted_at": null,
                "revoked_at": null
            }
        """.trimIndent()

        val item = json.decodeFromString<ConsentItemData>(payload)
        assertFalse(item.isGranted)
        assertEquals(0, item.isGrantedInt)
        assertNull(item.grantedAt)
        assertNull(item.revokedAt)
    }

    @Test
    fun consentItemData_emptyJsonObject_hasDefaultValues() {
        val item = json.decodeFromString<ConsentItemData>("{}")
        assertFalse(item.isGranted)
        assertEquals(0, item.isGrantedInt)
        assertNull(item.grantedAt)
        assertNull(item.revokedAt)
    }

    @Test
    fun consentItemData_handlesStringBooleanValues() {
        val payloadTrue = """{"is_granted": "true"}"""
        val payloadFalse = """{"is_granted": "false"}"""
        val payload1 = """{"is_granted": "1"}"""
        val payload0 = """{"is_granted": "0"}"""

        assertTrue(json.decodeFromString<ConsentItemData>(payloadTrue).isGranted)
        assertFalse(json.decodeFromString<ConsentItemData>(payloadFalse).isGranted)
        assertTrue(json.decodeFromString<ConsentItemData>(payload1).isGranted)
        assertFalse(json.decodeFromString<ConsentItemData>(payload0).isGranted)
    }

    @Test
    fun consentItemData_serializesToBooleanJson() {
        val itemGranted = ConsentItemData(isGranted = true, grantedAt = "2026-11-20 08:00:00")
        val itemRevoked = ConsentItemData(isGranted = false, revokedAt = "2026-11-20 12:00:00")

        val encodedGranted = json.encodeToString(itemGranted)
        val encodedRevoked = json.encodeToString(itemRevoked)

        assertTrue(encodedGranted.contains("\"is_granted\":true"))
        assertTrue(encodedRevoked.contains("\"is_granted\":false"))

        val roundTrip = json.decodeFromString<ConsentItemData>(encodedGranted)
        assertTrue(roundTrip.isGranted)
        assertEquals("2026-11-20 08:00:00", roundTrip.grantedAt)
    }

    @Test
    fun consentPreferencesData_deserializesPhpMixedFormat() {
        // Simulates PHP getAllConsents returning integer 0 defaults alongside boolean DB values
        val phpPayload = """
            {
                "camera_tracking": {
                    "is_granted": 0,
                    "granted_at": null,
                    "revoked_at": null
                },
                "caregiver_sharing": {
                    "id": 5,
                    "is_granted": true,
                    "consent_version": "1.0.0",
                    "granted_at": "2026-11-15 10:00:00",
                    "revoked_at": null,
                    "updated_at": "2026-11-15 10:00:00"
                },
                "clinical_sharing": {
                    "id": 6,
                    "is_granted": false,
                    "consent_version": "1.0.0",
                    "granted_at": "2026-11-10 09:00:00",
                    "revoked_at": "2026-11-18 16:30:00",
                    "updated_at": "2026-11-18 16:30:00"
                }
            }
        """.trimIndent()

        val prefs = json.decodeFromString<ConsentPreferencesData>(phpPayload)

        assertNotNull(prefs.cameraTracking)
        assertFalse(prefs.cameraTracking!!.isGranted)
        assertNull(prefs.cameraTracking!!.grantedAt)

        assertNotNull(prefs.caregiverSharing)
        assertTrue(prefs.caregiverSharing!!.isGranted)
        assertEquals("2026-11-15 10:00:00", prefs.caregiverSharing!!.grantedAt)

        assertNotNull(prefs.clinicalSharing)
        assertFalse(prefs.clinicalSharing!!.isGranted)
        assertEquals("2026-11-18 16:30:00", prefs.clinicalSharing!!.revokedAt)
    }

    @Test
    fun updateConsentRequest_serializesAndDeserializes() {
        val request = UpdateConsentRequest(
            consentType = "camera_tracking",
            isGranted = true
        )

        val encoded = json.encodeToString(request)
        assertTrue(encoded.contains("\"is_granted\":true"))
        assertTrue(encoded.contains("\"consent_type\":\"camera_tracking\""))

        val decodedInt = json.decodeFromString<UpdateConsentRequest>(
            """{"consent_type":"clinical_sharing","is_granted":0}"""
        )
        assertEquals("clinical_sharing", decodedInt.consentType)
        assertFalse(decodedInt.isGranted)
    }

    // =========================================================================
    // 3. Regression: CareTaskDto Existing Behavior Preservation
    // =========================================================================

    @Test
    fun careTaskData_continuesToSupportFlexibleBoolean() {
        val payload = """
            {
                "id": 1,
                "title": "Daily Breath Exercise",
                "is_active": 1,
                "is_completed": false
            }
        """.trimIndent()

        val task = json.decodeFromString<CareTaskData>(payload)
        assertEquals(1, task.id)
        assertTrue(task.isActive)
        assertFalse(task.isCompleted)
        assertFalse(task.isTaskCompleted)
    }

    @Test
    fun toggleTaskData_continuesToSupportFlexibleBoolean() {
        val payload = """
            {
                "task_id": 42,
                "is_completed": 1,
                "completed_date": "2026-11-20"
            }
        """.trimIndent()

        val toggle = json.decodeFromString<ToggleTaskData>(payload)
        assertEquals(42, toggle.taskId)
        assertTrue(toggle.isCompleted)
    }

    // =========================================================================
    // 4. CareCircle & Caregiver DTO Contract Verification
    // =========================================================================

    @Test
    fun careCircleData_deserializesWithIntegerBooleans() {
        val payload = """
            {
                "connected_caregivers": [
                    {
                        "relationship_id": 5,
                        "patient_user_id": 2,
                        "caregiver_user_id": 3,
                        "relationship_type": "Primary Family Caregiver",
                        "access_status": "approved",
                        "can_view_care_plan": 1,
                        "can_receive_summaries": 1,
                        "can_edit_assistance": 0,
                        "caregiver_name": "Jane Doe",
                        "caregiver_email": "jane@example.com"
                    }
                ],
                "pending_requests": [],
                "active_invitations": [
                    {
                        "id": 10,
                        "patient_user_id": 2,
                        "invitation_code": "CARE-1234",
                        "can_view_care_plan": 1,
                        "can_receive_summaries": 1,
                        "can_edit_assistance": 0,
                        "status": "active"
                    }
                ]
            }
        """.trimIndent()

        val data = json.decodeFromString<CareCircleData>(payload)
        assertEquals(1, data.connectedCaregivers.size)
        val cg = data.connectedCaregivers.first()
        assertEquals(5, cg.relationshipId)
        assertTrue(cg.canViewCarePlan)
        assertTrue(cg.canReceiveSummaries)
        assertFalse(cg.canEditAssistance)

        assertEquals(1, data.activeInvitations.size)
        val inv = data.activeInvitations.first()
        assertEquals("CARE-1234", inv.invitationCode)
        assertTrue(inv.canViewCarePlan)
        assertTrue(inv.canReceiveSummaries)
        assertFalse(inv.canEditAssistance)
    }

    @Test
    fun careCircleData_deserializesWithStandardBooleans() {
        val payload = """
            {
                "connected_caregivers": [
                    {
                        "id": 5,
                        "relationship_id": 5,
                        "patient_user_id": 2,
                        "caregiver_user_id": 3,
                        "relationship_type": "Primary Family Caregiver",
                        "access_status": "approved",
                        "can_view_care_plan": true,
                        "can_receive_summaries": true,
                        "can_edit_assistance": false,
                        "caregiver_name": "Jane Doe"
                    }
                ],
                "pending_requests": [],
                "active_invitations": []
            }
        """.trimIndent()

        val data = json.decodeFromString<CareCircleData>(payload)
        assertEquals(1, data.connectedCaregivers.size)
        assertTrue(data.connectedCaregivers.first().canViewCarePlan)
    }
}
