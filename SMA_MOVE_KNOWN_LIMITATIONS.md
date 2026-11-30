# SMA-Move — Known Limitations & Honest Prototype Disclosure
**Document Version:** 1.0  
**Date:** November 30, 2026  
**Status:** Canonical Disclosure Document

---

## 1. Regulatory & Clinical Non-Diagnostic Disclosure

> [!IMPORTANT]
> **SMA-Move is an assistive management, adherence tracking, and tele-rehabilitation support research prototype.**  
> It is **NOT** a certified Medical Device under the Central Drugs Standard Control Organisation (CDSCO), US FDA 510(k), or EU MDR 2017/745. It does not diagnose, treat, cure, or prevent Spinal Muscular Atrophy or any other disease.

### Scope of Tele-Rehabilitation Guidance
1. **Care Plan & Exercise Instructions:**
   - Exercise routines, repetition targets, and non-invasive ventilation (BiPAP/CoughAssist) parameters displayed within the app are demo/reference templates.
   - Patients and caregivers must strictly follow the individualized written prescription of their treating multidisciplinary clinical team (neurologist, pulmonologist, physiotherapist).
   - The application does not dynamically calculate or titrate respiratory pressures or medication dosages (e.g., Nusinersen, Risdiplam, Onasemnogene abeparvovec).

---

## 2. Computer Vision & MoveTrack Limitations

1. **Research-Grade Pose Tracking:**
   - MoveTrack utilizes Google MediaPipe Pose running 100% on-device on Android 16 (CPH2707 - OnePlus Nord 5).
   - Pose estimation accuracy is contingent upon ambient room illumination, non-occluded line of sight, and wheelchair/bed armrest obstruction.
   - Joint angles, ROM (Range of Motion) degrees, and repetition counters provide qualitative feedback for personal motivation and tele-rehabilitation monitoring; they are not calibrated clinical goniometric measurements.
2. **Zero Raw Video Retention:**
   - To safeguard patient privacy, raw camera frames and video recordings are strictly held in volatile memory buffers for real-time landmark calculation and immediately discarded.
   - No video footage can be replayed, exported, or submitted for retroactive clinical review.

---

## 3. Telehealth & External Registry Integration Status

1. **ABDM (Ayushman Bharat Digital Mission) Health ID:**
   - The ABDM verification flow implemented in the professional and patient registration journeys is an architectural prototype operating against local validation endpoints.
   - It is not connected to production National Health Authority (NHA) / ABDM production gateways or live Aadhaar OTP verification servers.
2. **Telehealth Video Consultations:**
   - Video consultation screens display functional WebRTC/call-state mockups and secure room tokens.
   - A production deployment requires integration with a HIPAA/DISHA-compliant signaling and TURN/STUN infrastructure.
3. **Emergency SOS & Care Circle Alerts:**
   - Emergency contacts and SOS buttons initiate Android system intents (dialer and SMS composition).
   - The application does not dispatch automated emergency medical services (108/112 ambulance dispatch) directly.

---

## 4. Hardware & Operating System Considerations

1. **Target Architecture:**
   - Optimized specifically for Android 16 (API 36 / Vanilla Ice Cream) running on the OnePlus Nord 5 (CPH2707).
   - Uses Android 15/16 edge-to-edge window insets. Older devices (API 26–29) will display standard system bars.
2. **Biometrics:**
   - Supports BiometricPrompt Class 3 (Strong) and Class 2 (Weak). Devices without hardware fingerprint/face scanners automatically fallback to PBKDF2 PIN verification.
3. **Offline Resilience:**
   - Local Room cache and EncryptedSharedPreferences allow offline care plan viewing and journal entry logging.
   - Document upload (`api/documents/upload.php`) requires an active network connection to the backend server.

---

**Authentic Disclosure Verified By:**  
SMA-Move Clinical Engineering & Development Team  
Bangalore, India · November 2026
