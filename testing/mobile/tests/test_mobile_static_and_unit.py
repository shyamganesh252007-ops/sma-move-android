import os
from pathlib import Path
import xml.etree.ElementTree as ET
import pytest

ROOT_DIR = Path(__file__).resolve().parents[3]
APK_PATH = ROOT_DIR / "app" / "build" / "outputs" / "apk" / "debug" / "app-debug.apk"
JUNIT_DIR = ROOT_DIR / "app" / "build" / "test-results" / "testDebugUnitTest"
MANIFEST_PATH = ROOT_DIR / "app" / "src" / "main" / "AndroidManifest.xml"
MEDIAPIPE_MODEL = ROOT_DIR / "app" / "src" / "main" / "assets" / "models" / "pose_landmarker_lite.task"


def test_mob_001_debug_apk_exists():
    assert APK_PATH.exists(), f"Debug APK missing at {APK_PATH}"
    assert APK_PATH.stat().st_size > 10_000_000


def test_mob_002_junit_unit_tests_passed():
    xmls = list(JUNIT_DIR.glob("*.xml"))
    assert len(xmls) >= 44
    total_tests = sum(int(ET.parse(f).getroot().attrib.get("tests", 0)) for f in xmls)
    total_failures = sum(int(ET.parse(f).getroot().attrib.get("failures", 0)) for f in xmls)
    total_errors = sum(int(ET.parse(f).getroot().attrib.get("errors", 0)) for f in xmls)
    assert total_tests >= 422
    assert total_failures == 0 and total_errors == 0


def test_mob_003_mediapipe_model_bundled():
    assert MEDIAPIPE_MODEL.exists()


def test_mob_004_manifest_allow_backup_false():
    tree = ET.parse(MANIFEST_PATH)
    ns = "{http://schemas.android.com/apk/res/android}"
    app = tree.getroot().find("application")
    assert app.attrib.get(f"{ns}allowBackup") == "false"


def test_mob_005_adaptive_launcher_icon_assets_present():
    fg = ROOT_DIR / "app" / "src" / "main" / "res" / "drawable-nodpi" / "ic_launcher_foreground.png"
    assert fg.exists()
