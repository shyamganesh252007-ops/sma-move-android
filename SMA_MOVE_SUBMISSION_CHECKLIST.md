# SMA-Move — Pre-Submission Verification Checklist
**Target Submission Date:** December 2, 2026  
**Document Version:** 1.0 (Release Candidate RC-1)

---

## 1. Database Migration Execution Instructions

MariaDB 10.4 runs locally under XAMPP (`C:\xampp\mysql`).  
Database Name: `sma_move`

### Verification of Current Migration State
Before executing, check the migration history table:
```sql
SELECT migration, executed_at FROM migrations ORDER BY id ASC;
```
*Expected applied state:* `001_initial_schema.sql` through `015_...sql` (15 migrations recorded).

### Step 1: Execute Migration 016 (Connected Care Ecosystem)
Open PowerShell or Command Prompt:
```powershell
Get-Content "C:\xampp\htdocs\sma-move-backend\database\migrations\016_connected_care_ecosystem.sql" | C:\xampp\mysql\bin\mysql.exe -u root -p sma_move
```
*Or execute inside MySQL CLI:*
```sql
USE sma_move;
SOURCE C:/xampp/htdocs/sma-move-backend/database/migrations/016_connected_care_ecosystem.sql;
```

**Verification Queries for Migration 016:**
```sql
-- Verify caregiver access status enum
SHOW COLUMNS FROM caregiver_relationships LIKE 'access_status';

-- Verify professional access status enum
SHOW COLUMNS FROM patient_professional_access LIKE 'access_status';

-- Verify profession_category column in professional_profiles
SHOW COLUMNS FROM professional_profiles LIKE 'profession_category';

-- Verify existing professional records have NULL profession_category
SELECT id, user_id, specialty, profession_category, verification_status FROM professional_profiles;
```

### Step 2: Execute Migration 017 (Patient Medical Documents)
```powershell
Get-Content "C:\xampp\htdocs\sma-move-backend\database\migrations\017_patient_medical_documents.sql" | C:\xampp\mysql\bin\mysql.exe -u root -p sma_move
```
*Or execute inside MySQL CLI:*
```sql
USE sma_move;
SOURCE C:/xampp/htdocs/sma-move-backend/database/migrations/017_patient_medical_documents.sql;
```

**Verification Queries for Migration 017:**
```sql
-- Verify table structure
DESCRIBE patient_medical_documents;

-- Verify indexes
SHOW INDEX FROM patient_medical_documents;
```

---

## 2. Backend PHP Linting & Service Check

Execute in PowerShell:
```powershell
C:\xampp\php\php.exe -l C:\xampp\htdocs\sma-move-backend\models\PatientMedicalDocument.php
C:\xampp\php\php.exe -l C:\xampp\htdocs\sma-move-backend\api\documents\list.php
C:\xampp\php\php.exe -l C:\xampp\htdocs\sma-move-backend\api\documents\upload.php
C:\xampp\php\php.exe -l C:\xampp\htdocs\sma-move-backend\api\documents\delete.php
C:\xampp\php\php.exe -l C:\xampp\htdocs\sma-move-backend\services\ProfessionalService.php
C:\xampp\php\php.exe -l C:\xampp\htdocs\sma-move-backend\models\ProfessionalProfile.php
C:\xampp\php\php.exe -l C:\xampp\htdocs\sma-move-backend\services\AuthService.php
```
*Expected result:* `No syntax errors detected` for all files.

---

## 3. Android Client Build Instructions

Execute inside `C:\Users\SCAD LAB\StudioProjects\sma-move-android`:

### A. Debug Build (for LAN evaluation / emulator)
```powershell
cd "C:\Users\SCAD LAB\StudioProjects\sma-move-android"
.\gradlew.bat assembleDebug
```
*Output location:* `app/build/outputs/apk/debug/app-debug.apk`

### B. Release Candidate Build
```powershell
.\gradlew.bat assembleRelease
```
*Output location:* `app/build/outputs/apk/release/app-release-unsigned.apk` (or signed APK if keystore configured).

---

## 4. Hardware Verification (OnePlus Nord 5 / Android 16 - CPH2707)

Connect the physical OnePlus Nord 5 via USB with USB Debugging enabled:

```powershell
adb devices
# Expected: <device_id> device (CPH2707)

# Install debug APK
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

### Android 16 Specific Checks
1. **Edge-to-Edge Insets:** Verify status bar and gesture navigation bar do not overlap top bar buttons or bottom action bars.
2. **Camera Hardware:** Open MoveTrack; verify CameraX binds to the camera sensor without crashing on Android 16 permission gates.
3. **Biometrics:** Open AppLockScreen; verify BiometricPrompt displays and handles fingerprint authentication seamlessly.

---

## 5. End-to-End Multi-Role Smoke Test Suite

### Test 1: Patient Journey
- [ ] Launch app; select **Patient** role.
- [ ] Log in with patient credentials (or register new patient).
- [ ] Verify Patient Dashboard displays with greeting, daily care plan summary, and quick action cards.
- [ ] Tap **Medical Records** vault card:
  - [ ] Verify empty document list (or existing list).
  - [ ] Tap **Upload Document** (`+` button).
  - [ ] Fill in title: `Pulmonary Function Test 2026`, Category: `pulmonology`, enter sample notes.
  - [ ] Submit; verify document appears in list with correct category chip.
  - [ ] Tap document; verify Document Details dialog opens.
  - [ ] Tap Delete; verify document is cleanly removed from list.
- [ ] Tap **MoveTrack**:
  - [ ] Verify multi-step informed consent dialog displays.
  - [ ] Accept consent; verify camera preview starts with local skeleton landmark overlay.
  - [ ] Complete 10 seconds of movement; end session.
  - [ ] Verify Session Summary displays with repetition metrics and no network upload of video.
- [ ] Tap **Care Plan**: Check off a daily task; verify completion progress updates.
- [ ] Background app; resume; verify **AppLockScreen** appears and unlocks via biometric or PIN.

### Test 2: Caregiver Journey
- [ ] Sign out from Patient profile.
- [ ] Select **Caregiver** role.
- [ ] Log in with caregiver credentials.
- [ ] Verify Caregiver Dashboard loads patient status summary, active care plan tasks, and emergency SOS contacts.
- [ ] Navigate to **Connected Care / Care Circle**:
  - [ ] View connected patient.
  - [ ] Verify access status is `approved`.
- [ ] Verify access to patient documents reflects the consent model.

### Test 3: Healthcare Professional Journey
- [ ] Sign out from Caregiver profile.
- [ ] Select **Healthcare Professional** role.
- [ ] Log in with professional credentials.
- [ ] If unverified, verify `ProfessionalVerificationPendingScreen` displays with status badge.
- [ ] If verified, verify Patient Roster displays with consented patients.
- [ ] Check Profile screen: verify `profession_category` renders `"Profession not selected"` or human-readable title without crashing or showing raw enum strings.

---

## 6. Pre-Submission Sign-Off

| Milestone | Target Date | Owner | Status |
|---|---|---|---|
| Source Code Remediation | Nov 30, 2026 | Antigravity AI | COMPLETED |
| PHP Endpoint Linting | Nov 30, 2026 | Antigravity AI | COMPLETED |
| Migration 016 & 017 DDL Review | Nov 30, 2026 | Antigravity AI | COMPLETED |
| Database Migration Execution | Nov 30 / Dec 1, 2026 | User | PENDING USER RUN |
| Android Build & Device Test | Dec 1, 2026 | User | PENDING USER RUN |
| Final Release Submission | Dec 2, 2026 | User | SCHEDULED |
