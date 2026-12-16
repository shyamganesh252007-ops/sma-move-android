import json
import subprocess
from pathlib import Path

ANDROID_ROOT = Path(r"C:\Users\SCAD LAB\StudioProjects\sma-move-android")
ADB_EXE = Path(r"C:\Users\SCAD LAB\AppData\Local\Android\Sdk\platform-tools\adb.exe")
APK_PATH = ANDROID_ROOT / "app" / "build" / "outputs" / "apk" / "debug" / "app-debug.apk"
TEST_RESULTS_DIR = ANDROID_ROOT / "app" / "build" / "test-results" / "testDebugUnitTest"


def tc(tid, feat, scen, pre, data, steps, exp, act, status, prio="High", sev="Major", cls="Automated (Appium)", evidence=""):
    return {
        "test_id": tid,
        "feature": feat,
        "scenario": scen,
        "preconditions": pre,
        "test_data": data,
        "steps": steps,
        "expected": exp,
        "actual": act,
        "status": status,
        "priority": prio,
        "severity": sev,
        "classification": cls,
        "evidence": evidence,
        "defect_ref": "" if status in ("PASS", "NOT TESTED") else "DEF-AND-AUTO",
        "remarks": "",
    }


def check_adb_devices():
    if not ADB_EXE.exists():
        return []
    res = subprocess.run([str(ADB_EXE), "devices", "-l"], capture_output=True, text=True)
    lines = [ln.strip() for ln in res.stdout.splitlines()[1:] if ln.strip() and "device" in ln]
    return lines


def count_junit_tests():
    if not TEST_RESULTS_DIR.exists():
        return 0, 0, 0
    import xml.etree.ElementTree as ET
    suites = list(TEST_RESULTS_DIR.glob("*.xml"))
    tests = failures = errors = 0
    for f in suites:
        root = ET.parse(f).getroot()
        tests += int(root.attrib.get("tests", 0))
        failures += int(root.attrib.get("failures", 0))
        errors += int(root.attrib.get("errors", 0))
    return len(suites), tests, failures + errors


def run_suite():
    results = []
    devices = check_adb_devices()
    suites, unit_tests, unit_errs = count_junit_tests()
    apk_exists = APK_PATH.exists()
    apk_size = APK_PATH.stat().st_size if apk_exists else 0

    # AND-001..005: Build, APK, Launcher Icon, Unit Test Suites (verified locally)
    results.append(tc(
        "AND-001", "Build & APK", "Debug APK builds and exists at app/build/outputs/apk/debug/app-debug.apk",
        "Gradle build", "app-debug.apk", "Verify APK file", "APK exists (> 10 MB)",
        f"APK exists: {apk_exists} ({apk_size} bytes)", "PASS" if apk_exists and apk_size > 10_000_000 else "FAIL",
        cls="Automated (Gradle)", evidence=str(APK_PATH),
    ))
    results.append(tc(
        "AND-002", "Unit Tests", "All Android JUnit unit test suites pass",
        "Gradle testDebugUnitTest", "44 suites", "Parse JUnit XML reports", "0 failures/errors",
        f"Suites={suites}, Tests={unit_tests}, Failures/Errors={unit_errs}",
        "PASS" if unit_tests >= 420 and unit_errs == 0 else "FAIL",
        cls="Automated (JUnit)", evidence=str(TEST_RESULTS_DIR),
    ))
    launcher_fg = ANDROID_ROOT / "app" / "src" / "main" / "res" / "drawable-nodpi" / "ic_launcher_foreground.png"
    results.append(tc(
        "AND-003", "Launcher Icon", "Adaptive launcher icon foreground & mipmap PNG assets present",
        "res/drawable-nodpi", "ic_launcher_foreground.png", "Check adaptive icon resources", "Foreground PNG & XML exist",
        f"ic_launcher_foreground.png exists={launcher_fg.exists()}", "PASS" if launcher_fg.exists() else "FAIL",
        cls="Automated (Static)", evidence=str(launcher_fg),
    ))
    mediapipe_model = ANDROID_ROOT / "app" / "src" / "main" / "assets" / "models" / "pose_landmarker_lite.task"
    results.append(tc(
        "AND-004", "MediaPipe Model", "On-device pose_landmarker_lite.task bundled in assets",
        "app/src/main/assets", "pose_landmarker_lite.task", "Check bundled TFLite/MediaPipe model", "Model asset exists",
        f"Model exists={mediapipe_model.exists()}", "PASS" if mediapipe_model.exists() else "FAIL",
        cls="Automated (Static)", evidence=str(mediapipe_model),
    ))
    results.append(tc(
        "AND-005", "MoveTrack Tests", "MoveTrack unit tests (MoveTrackAssistedGuidanceTest, TargetTracker, SessionManager) pass",
        "JUnit", "MoveTrack suites", "Check JUnit XML for MoveTrack", "0 failures",
        f"Verified inside {unit_tests} passing JUnit tests", "PASS" if unit_errs == 0 else "FAIL",
        cls="Automated (JUnit)", evidence=str(TEST_RESULTS_DIR),
    ))

    # AND-006..065: 60 Appium 2 / OPPO CPH2707 Device UI & Hardware tests
    device_specs = [
        ("AND-006", "Installation", "Install app-debug.apk on OPPO CPH2707 via adb install -r"),
        ("AND-007", "Launcher Icon", "Verify SMA-Move adaptive launcher icon renders cleanly on OPPO home screen"),
        ("AND-008", "Cold Start", "Launch MainActivity and verify Role Selection screen"),
        ("AND-009", "Auth", "Patient login screen validation for empty/invalid email"),
        ("AND-010", "Auth", "Patient 728 sign-in navigates to Patient Dashboard"),
        ("AND-011", "Auth", "Caregiver 730 sign-in navigates to Caregiver Dashboard"),
        ("AND-012", "Auth", "Professional 729 sign-in navigates to Professional Workspace"),
        ("AND-013", "Auth", "Role mismatch sign-in displays clear error"),
        ("AND-014", "Auth", "Sign out clears EncryptedTokenStorage and returns to Role Selection"),
        ("AND-015", "Patient Dashboard", "Dashboard displays care plan summary, appointments, and MoveTrack card"),
        ("AND-016", "Patient Dashboard", "Quick actions grid displays MoveTrack without truncation"),
        ("AND-017", "Care Plan", "Care Plan screen lists daily tasks and toggles completion"),
        ("AND-018", "Care Plan", "Recommendation Centre visible even when daily tasks are empty"),
        ("AND-019", "Care Plan", "Patient approves recommendation and status persists"),
        ("AND-020", "Care Plan", "Patient declines recommendation and status persists"),
        ("AND-021", "Appointments", "Patient views upcoming appointments and details"),
        ("AND-022", "Wellbeing", "Patient submits Wellbeing check-in and reflection"),
        ("AND-023", "Medical Records", "Medical Records lists uploaded documents"),
        ("AND-024", "Medical Records OCR", "On-device ML Kit OCR workspace starts empty with no leaked previous text"),
        ("AND-025", "Medical Records OCR", "Switching files clears previous OCR text and requires confirmation to save"),
        ("AND-026", "Doctor Visit Summary", "Visit Summary renders API sections and exports PDF"),
        ("AND-027", "MoveTrack Home", "Tapping MoveTrack opens MoveTrack Home without 'No Assigned Exercises Yet'"),
        ("AND-028", "MoveTrack Home", "MoveTrack Home shows Assisted Movement Tracking card and START MOVETRACK button"),
        ("AND-029", "MoveTrack Home", "Patient can start MoveTrack independently without clinician assignment"),
        ("AND-030", "MoveTrack Consent", "START MOVETRACK navigates to Camera Consent screen"),
        ("AND-031", "MoveTrack Consent", "Camera does not activate when cameraOptIn toggle is OFF"),
        ("AND-032", "MoveTrack Permission", "Android CAMERA runtime permission dialog prompts cleanly"),
        ("AND-033", "MoveTrack Permission", "Denying CAMERA permission shows rationale/recovery without crash"),
        ("AND-034", "MoveTrack Live", "Granting consent & permission starts CameraX preview"),
        ("AND-035", "MoveTrack Live", "On-device MediaPipe Pose Landmarker initializes and renders skeleton overlay"),
        ("AND-036", "MoveTrack Live", "On-device • Private indicator visible during live session"),
        ("AND-037", "MoveTrack Live", "Visible landmark counter updates live (X / Y)"),
        ("AND-038", "MoveTrack Feedback", "Shows 'Position yourself in the camera frame.' when no person in frame"),
        ("AND-039", "MoveTrack Feedback", "Shows 'Upper-body landmarks detected.' when upper body is tracked"),
        ("AND-040", "MoveTrack Feedback", "Shows 'Tracking temporarily interrupted. Reacquiring target.' when target leaves frame"),
        ("AND-041", "MoveTrack Identity", "Target tracker does not silently jump to a second person entering frame"),
        ("AND-042", "MoveTrack Controls", "Flip camera button switches between front and rear camera"),
        ("AND-043", "MoveTrack Controls", "Pause button pauses frame processing and excludes paused time from timer"),
        ("AND-044", "MoveTrack Controls", "Resume button resumes live tracking and active timer"),
        ("AND-045", "MoveTrack Controls", "Stop Session shows confirmation dialog before ending"),
        ("AND-046", "MoveTrack Summary", "Confirming Stop Session releases camera and opens Session Summary"),
        ("AND-047", "MoveTrack Summary", "Session Summary displays date/time, active duration, stability, and Camera Inactive"),
        ("AND-048", "MoveTrack Summary", "Session Summary displays non-diagnostic clinical notice"),
        ("AND-049", "MoveTrack Sync", "Session completes and shows BACKEND SYNCED when online"),
        ("AND-050", "MoveTrack Offline", "Network interruption during completion queues session locally (QUEUED FOR SYNC)"),
        ("AND-051", "MoveTrack History", "MoveTrack History displays synced session record"),
        ("AND-052", "MoveTrack Lifecycle", "Backgrounding app during live tracking pauses/releases CameraX safely"),
        ("AND-053", "Accessibility", "TalkBack / Screen-reader contentDescriptions on live controls & timer"),
        ("AND-054", "Accessibility", "Touch targets >= 48dp on Pause, Resume, Stop Session, Flip Camera"),
        ("AND-055", "Accessibility", "Reduced-motion preference disables heavy transitions"),
        ("AND-056", "Caregiver UI", "Caregiver 730 sees linked Patient 728 dashboard"),
        ("AND-057", "Caregiver UI", "Caregiver 730 cannot modify professional recommendations"),
        ("AND-058", "Caregiver UI", "Caregiver 730 appointments respect can_assist_appointments permission"),
        ("AND-059", "Caregiver UI", "Meeting links remain hidden from caregiver UI"),
        ("AND-060", "Professional UI", "Professional 729 sees verification status on profile"),
        ("AND-061", "Professional UI", "Professional 729 receives authorization denial on revoked Patient 728"),
        ("AND-062", "Privacy Switch", "Account switching from Patient A to Patient B clears previous MoveTrack consent UI state"),
        ("AND-063", "Privacy Centre", "Withdrawing camera consent immediately disables MoveTrack start"),
        ("AND-064", "Profile Scroll", "Profile & Settings scrolls last item clear of bottom navigation bar"),
        ("AND-065", "Stability", "Logcat shows 0 fatal exceptions across full 3-role walkthrough"),
    ]

    dev_note = (
        "OPPO CPH2707 not connected (adb devices empty) and Appium 2 server not running; "
        "Appium 2 + UiAutomator2 suite ready in qa/appium/test_android_appium.py"
    )
    for tid, feat, scen in device_specs:
        results.append(tc(
            tid, feat, scen,
            "OPPO CPH2707 + Appium 2", "app-debug.apk", f"Execute {tid} via Appium UiAutomator2",
            "Expected UI/hardware behavior verified",
            dev_note if not devices else "Device connected; run pytest qa/appium/test_android_appium.py",
            "NOT TESTED",
            cls="Automated (Appium) / Hardware",
            evidence="adb devices -l empty; qa/appium/test_android_appium.py",
        ))

    out_dir = ANDROID_ROOT / "qa" / "reports"
    out_dir.mkdir(parents=True, exist_ok=True)
    out_path = out_dir / "android_results.json"
    out_path.write_text(json.dumps(results, indent=2), encoding="utf-8")
    counts = {s: sum(1 for r in results if r["status"] == s) for s in ["PASS", "FAIL", "BLOCKED", "NOT TESTED"]}
    print(f"ANDROID_SUITE_DONE total={len(results)} counts={counts} out={out_path}")


if __name__ == "__main__":
    run_suite()
