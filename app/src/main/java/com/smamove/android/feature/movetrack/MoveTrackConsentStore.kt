
package com.smamove.android.feature.movetrack

import android.content.Context

data class MoveTrackConsentRecord(
    val cameraOptIn: Boolean,
    val caregiverSharingOptIn: Boolean,
    val consentVersion: String,
    val updatedAtMillis: Long
)

class MoveTrackConsentStore(
    context: Context,
    private val patientIdProvider: () -> Int? = { null }
) {

    private val preferences = context.applicationContext
        .getSharedPreferences(
            PREFERENCES_NAME,
            Context.MODE_PRIVATE
        )

    private fun key(base: String): String {
        val pid = patientIdProvider()?.takeIf { it > 0 }
        return if (pid != null) "p${pid}_$base" else base
    }

    fun saveChoices(
        cameraOptIn: Boolean,
        caregiverSharingOptIn: Boolean
    ): MoveTrackConsentRecord {
        val record = MoveTrackConsentRecord(
            cameraOptIn = cameraOptIn,
            caregiverSharingOptIn = caregiverSharingOptIn,
            consentVersion = CONSENT_VERSION,
            updatedAtMillis = System.currentTimeMillis()
        )

        val saved = preferences.edit()
            .putBoolean(key(KEY_CAMERA_OPT_IN), record.cameraOptIn)
            .putBoolean(
                key(KEY_CAREGIVER_SHARING),
                record.caregiverSharingOptIn
            )
            .putString(
                key(KEY_CONSENT_VERSION),
                record.consentVersion
            )
            .putLong(
                key(KEY_UPDATED_AT),
                record.updatedAtMillis
            )
            .commit()

        check(saved) {
            "Could not save MoveTrack consent preferences."
        }

        return record
    }

    fun getChoices(): MoveTrackConsentRecord? {
        if (!preferences.contains(key(KEY_UPDATED_AT))) {
            return null
        }

        return MoveTrackConsentRecord(
            cameraOptIn = preferences.getBoolean(
                key(KEY_CAMERA_OPT_IN),
                false
            ),
            caregiverSharingOptIn = preferences.getBoolean(
                key(KEY_CAREGIVER_SHARING),
                false
            ),
            consentVersion = preferences.getString(
                key(KEY_CONSENT_VERSION),
                CONSENT_VERSION
            ) ?: CONSENT_VERSION,
            updatedAtMillis = preferences.getLong(
                key(KEY_UPDATED_AT),
                0L
            )
        )
    }

    fun withdrawCameraConsent(): Boolean {
        return preferences.edit()
            .putBoolean(key(KEY_CAMERA_OPT_IN), false)
            .putLong(
                key(KEY_UPDATED_AT),
                System.currentTimeMillis()
            )
            .commit()
    }

    fun withdrawCaregiverSharing(): Boolean {
        return preferences.edit()
            .putBoolean(key(KEY_CAREGIVER_SHARING), false)
            .putLong(
                key(KEY_UPDATED_AT),
                System.currentTimeMillis()
            )
            .commit()
    }

    fun withdrawAllChoices(): Boolean {
        return preferences.edit()
            .putBoolean(key(KEY_CAMERA_OPT_IN), false)
            .putBoolean(key(KEY_CAREGIVER_SHARING), false)
            .putLong(
                key(KEY_UPDATED_AT),
                System.currentTimeMillis()
            )
            .commit()
    }

    fun clearChoices(): Boolean {
        return preferences.edit()
            .remove(key(KEY_CAMERA_OPT_IN))
            .remove(key(KEY_CAREGIVER_SHARING))
            .remove(key(KEY_CONSENT_VERSION))
            .remove(key(KEY_UPDATED_AT))
            .commit()
    }

    companion object {
        private const val PREFERENCES_NAME =
            "smamove_movetrack_consent"

        private const val KEY_CAMERA_OPT_IN =
            "camera_opt_in"

        private const val KEY_CAREGIVER_SHARING =
            "caregiver_sharing_opt_in"

        private const val KEY_CONSENT_VERSION =
            "consent_version"

        private const val KEY_UPDATED_AT =
            "updated_at_millis"

        const val CONSENT_VERSION = "1.0"
    }
}
