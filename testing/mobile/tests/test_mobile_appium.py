import os
import pytest

try:
    from appium import webdriver
    from appium.options.android import UiAutomator2Options
    from appium.webdriver.common.appiumby import AppiumBy
except ImportError:
    webdriver = None

from testing.mobile.config.appium_config import APPIUM_URL, APP_ACTIVITY, APP_PACKAGE, APK_PATH, DEVICE_UDID


@pytest.fixture(scope="module")
def appium_driver():
    if webdriver is None:
        pytest.skip("Appium-Python-Client not installed")
    if not os.path.exists(APK_PATH):
        pytest.skip(f"APK not found at {APK_PATH}")
    opts = UiAutomator2Options()
    opts.platform_name = "Android"
    opts.automation_name = "UiAutomator2"
    opts.app = APK_PATH
    opts.app_package = APP_PACKAGE
    opts.app_activity = APP_ACTIVITY
    opts.no_reset = True
    if DEVICE_UDID:
        opts.udid = DEVICE_UDID
    try:
        drv = webdriver.Remote(APPIUM_URL, options=opts)
    except Exception as exc:
        pytest.skip(f"Appium server/device unavailable: {exc}")
    yield drv
    drv.quit()


def test_mob_device_launch(appium_driver):
    assert appium_driver.current_package == APP_PACKAGE


def test_mob_movetrack_home_accessible(appium_driver):
    el = appium_driver.find_element(AppiumBy.XPATH, "//*[contains(@text, 'MoveTrack')]")
    el.click()
    start_btn = appium_driver.find_element(AppiumBy.XPATH, "//*[contains(@text, 'START MOVETRACK')]")
    assert start_btn.is_displayed()
