# SMA-Move Enterprise QA Automation & Security Suite

## Structure
- **Web (Selenium + Integration/Privacy/A11y):** `sma-move-web/qa/selenium/`, `sma-move-web/qa/integration/`
- **Backend (API + Security + Load):** `SMA-Move-Backend/qa/api/`, `SMA-Move-Backend/qa/security/`, `SMA-Move-Backend/qa/load/`
- **Android (Appium 2 + Workbook Generator):** `sma-move-android/qa/appium/`, `sma-move-android/qa/scripts/`
- **Master Workbook:** `sma-move-android/qa/reports/SMA-Move-300-Test-Cases.xlsx`

## Running Locally
1. Ensure XAMPP Apache & MariaDB are running (`http://localhost/sma-move-backend/api/health.php`).
2. Run Backend API suite: `python qa/api/run_api_suite.py`
3. Run Security Audit: `python qa/security/run_security_audit.py`
4. Run Controlled Load Tests: `python qa/load/run_load_tests.py` (or `k6 run qa/load/k6_load_test.js`)
5. Run Web Selenium suite: `python qa/selenium/run_web_suite.py`
6. Run Integration/Privacy/A11y suite: `python qa/integration/run_integration_suite.py`
7. Run Android Appium suite (requires OPPO CPH2707 / emulator + Appium 2): `pytest qa/appium/test_android_appium.py`
8. Generate Excel Workbook: `python qa/scripts/generate_workbook.py`
