# SMA-Move Complete Software Testing, Security & Performance Framework

## 1. Architecture Overview
This `testing/` framework provides isolated, reproducible QA automation across all SMA-Move layers without modifying application source code or business logic:
- **Mobile (`testing/mobile/`)**: Appium 2 + UiAutomator2 UI suite (`test_mobile_appium.py`) and local Android APK/JUnit/Manifest verification (`test_mobile_static_and_unit.py`).
- **Website (`testing/website/`)**: Selenium 4 WebDriver suite (`test_website_selenium.py`) targeting `sma-move-web` (React 19 + Vite 6).
- **Security (`testing/security/`)**: OWASP API Top 10 & ASVS scanner configuration (`scan_config.json`) paired with backend/manifest/secrets checks.
- **Performance (`testing/performance/`)**: Controlled k6 load profile (`k6_suite.js`, `load_profiles.json`) ramping 10 -> 25 -> 50 -> 100 VUs.
- **Test Case Management (`testing/test-cases/`)**: [Complete_Software_Testing_Suite.xlsx](test-cases/Complete_Software_Testing_Suite.xlsx) containing **1,200 unique test cases** (`MOB-001`..`MOB-300`, `WEB-001`..`WEB-300`, `SEC-001`..`SEC-300`, `PERF-001`..`PERF-300`) and a formula-driven **Summary Dashboard**.

## 2. Prerequisites & Setup
- **Python 3.12+**: `pip install openpyxl selenium pytest requests Appium-Python-Client`
- **Android**: JDK 17, Android SDK, `adb`, and Appium 2 (`npm i -g appium && appium driver install uiautomator2`) for physical device (`OPPO CPH2707`) or emulator testing.
- **Web**: Node.js 20+, Microsoft Edge / Chrome.
- **Backend**: Local XAMPP Apache + MariaDB (`http://localhost/sma-move-backend/api/health.php`).
- **Performance**: `k6` CLI for `testing/performance/scripts/k6_suite.js`.

## 3. Running Tests Locally
- **Mobile Static + Unit Verification**:
  ```powershell
  pytest testing/mobile/tests/test_mobile_static_and_unit.py --junitxml=testing/mobile/reports/pytest_results.xml -v
  ```
- **Mobile Appium (requires connected OPPO CPH2707 / emulator & Appium 2)**:
  ```powershell
  pytest testing/mobile/tests/test_mobile_appium.py -v
  ```
- **Website Selenium**:
  ```powershell
  pytest testing/website/tests/test_website_selenium.py -v
  ```
- **Performance (k6)**:
  ```powershell
  k6 run testing/performance/scripts/k6_suite.js
  ```
- **Regenerate 1,200-Case Excel Workbook**:
  ```powershell
  python testing/scripts/generate_1200_suite.py
  ```

## 4. GitHub Actions Workflows
- `mobile-testing.yml`: Runs Android `:app:testDebugUnitTest`, `:app:assembleDebug`, and `test_mobile_static_and_unit.py`.
- `website-testing.yml`: Validates Selenium framework syntax & test discovery (`workflow_dispatch` supported).
- `security-testing.yml`: Runs Semgrep OWASP Top 10 SAST (requires `SEMGREP_APP_TOKEN` secret) and Android manifest security checks.
- `performance-testing.yml`: Manual `workflow_dispatch` controlled k6 load execution against an authorized staging URL.

## 5. Known Limitations & Safety Rules
- Physical-device Appium tests (`MOB-*` hardware cases) require OPPO CPH2707 connected via ADB + Appium 2 server; when unavailable, they remain `Not Executed` / `SKIPPED`.
- Patient `728`'s `clinical_sharing` consent is intentionally revoked and must never be modified or bypassed.
- Never upload raw camera frames or use real patient data in automated tests.
