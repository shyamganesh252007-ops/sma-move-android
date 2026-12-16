import os
from pathlib import Path

ROOT_DIR = Path(__file__).resolve().parents[3]
DEFAULT_APK = ROOT_DIR / "app" / "build" / "outputs" / "apk" / "debug" / "app-debug.apk"

APPIUM_URL = os.environ.get("APPIUM_URL", "http://127.0.0.1:4723")
DEVICE_UDID = os.environ.get("ANDROID_UDID", "")
APP_PACKAGE = "com.smamove.android"
APP_ACTIVITY = "com.smamove.android.MainActivity"
APK_PATH = os.environ.get("SMA_MOVE_APK_PATH", str(DEFAULT_APK))
