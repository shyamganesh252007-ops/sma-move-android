"""
Appium 2 + UiAutomator2 automated test suite for SMA-Move Android (OPPO CPH2707).
Requires Appium 2 server running on http://127.0.0.1:4723 and OPPO CPH2707 connected via ADB.
"""
import os
import pytest

try:
    from appium import webdriver
    from appium.options.android import UiAutomator2Options
    from appium.webdriver.common.appiumby import AppiumBy
except ImportError:
    webdriver = None


APK_PATH = os.path.abspath(
    os.path.join(os.path.dirname(__file__), "..", "..", "app", "build", "outputs", "apk", "debug", "app-debug.apk")
)
APPIUM_URL = os.environ.get("APPIUM_URL", "http://127.0.0.1:4723")
DEVICE_UDID = os.environ.get("ANDROID_UDID", "")


@pytest.fixture(scope="module")
def driver():
    if webdriver is None:
        pytest.skip("Appium-Python-Client not installed")
    if not os.path.exists(APK_PATH):
        pytest.skip(f"APK not found at {APK_PATH}")

    opts = UiAutomator2Options()
    opts.platform_name = "Android"
    opts.automation_name = "UiAutomator2"
    opts.app = APK_PATH
    opts.app_package = "com.smamove.android"
    opts.app_activity = "com.smamove.android.MainActivity"
    opts.no_reset = True
    if DEVICE_UDID:
        opts.udid = DEVICE_UDID

    drv = webdriver.Remote(APPIUM_URL, options=opts)
    yield drv
    drv.quit()


def test_and_001_app_launches(driver):
    assert driver.current_package == "com.smamove.android"


def test_and_002_role_selection_visible(driver):
    el = driver.find_element(AppiumBy.XPATH, "//*[contains(@text, 'Patient')]")
    assert el.is_displayed()


def test_and_025_movetrack_home_opens_without_assignment(driver):
    btn = driver.find_element(AppiumBy.XPATH, "//*[contains(@text, 'MoveTrack')]")
    btn.click()
    start_btn = driver.find_element(AppiumBy.XPATH, "//*[contains(@text, 'START MOVETRACK')]")
    assert start_btn.is_displayed()
