# SMA-Move Defect Register

## DEF-API-500-SUMMARY — summary/visit_summary.php returns HTTP 500 for Patient 728 and IDOR/SQLi probes
- **Related Test Case:** SEC-267, SEC-269, PERF-209..PERF-221
- **Description:** GET /api/summary/visit_summary.php returns HTTP 500 Internal Server Error instead of HTTP 200 (for Patient 728) or HTTP 400/403/404 (for invalid patient_id probes).
- **Severity:** High
- **Priority:** High
- **Affected Platform:** Backend PHP (SMA-Move-Backend)
- **Reproduction Steps:** Send GET /api/summary/visit_summary.php with valid Patient 728 Bearer token.
- **Expected Result:** HTTP 200 JSON visit summary (or 400/403 for invalid/unauthorized probes).
- **Actual Result:** HTTP 500 (100% error rate across 13 load cases and 2 security probes).
- **Evidence:** testing/security/reports/security_300_results.json, testing/performance/reports/perf_300_metrics.json
- **Status:** Open
- **Recommended Fix:** Inspect C:\xampp\htdocs\sma-move-backend\api\summary\visit_summary.php and PHP error logs for unhandled PDO/column exception.

## DEF-SEC-HEALTH-METHOD — health.php accepts DELETE HTTP method with HTTP 200
- **Related Test Case:** SEC-005
- **Description:** GET-only health endpoint returns HTTP 200 on DELETE instead of 405 Method Not Allowed.
- **Severity:** Low
- **Priority:** Medium
- **Affected Platform:** Backend PHP (SMA-Move-Backend)
- **Reproduction Steps:** Send DELETE /api/health.php.
- **Expected Result:** HTTP 405 Method Not Allowed.
- **Actual Result:** HTTP 200 operational response.
- **Evidence:** testing/security/reports/security_300_results.json (SEC-005)
- **Status:** Open
- **Recommended Fix:** Enforce REQUEST_METHOD === 'GET' check in api/health.php.

## DEF-WEB-MOBILE-NAV — Header/Sidebar Sign in, Get started, and Sign out controls hidden inside collapsed drawer at 390px
- **Related Test Case:** WEB-043, WEB-048, WEB-118
- **Description:** At 390x844 mobile viewport, header auth links and workspace sign-out require opening the hamburger drawer first; direct interaction fails with element not interactable.
- **Severity:** Minor
- **Priority:** Medium
- **Affected Platform:** Website (sma-move-web)
- **Reproduction Steps:** Resize browser to 390x844, open / or /dashboard, attempt to interact with header/sidebar links without opening menu.
- **Expected Result:** Visible or reachable mobile navigation controls.
- **Actual Result:** Selenium ElementNotInteractableException.
- **Evidence:** testing/website/reports/screenshots/WEB-043.png, WEB-048.png, WEB-118.png
- **Status:** Open
- **Recommended Fix:** Update Selenium mobile helper to open .mobile-menu-trigger / .workspace-menu first, or expose a quick-access button on mobile.

## DEF-WEB-MOBILE-SCROLL — Auth submit/forgot buttons intercepted at 390px mobile viewport without scroll
- **Related Test Case:** WEB-078, WEB-083, WEB-088, WEB-288
- **Description:** On /signin at 390x844, clicking submit/forgot link without scrolling results in element click intercepted.
- **Severity:** Minor
- **Priority:** Low
- **Affected Platform:** Website (sma-move-web)
- **Reproduction Steps:** Open /signin at 390x844 and click button.auth-submit or button.forgot-link.
- **Expected Result:** Button clickable cleanly on mobile.
- **Actual Result:** ElementClickInterceptedException.
- **Evidence:** testing/website/reports/screenshots/WEB-078.png, WEB-083.png, WEB-088.png, WEB-288.png
- **Status:** Open
- **Recommended Fix:** Adjust mobile .auth-story padding or scroll target into view.

## DEF-SEC-OTP-CHECK — EmailVerification delegates OTP generation to TokenManager::generateVerificationCode
- **Related Test Case:** SEC-291
- **Description:** Static scan searched EmailVerification.php for random_int directly; CSPRNG random_int resides in utils/token.php (TokenManager::generateVerificationCode).
- **Severity:** Info
- **Priority:** Low
- **Affected Platform:** Backend PHP (SMA-Move-Backend)
- **Reproduction Steps:** Inspect models/EmailVerification.php vs utils/token.php.
- **Expected Result:** CSPRNG OTP verified across EmailVerification + TokenManager.
- **Actual Result:** random_int is in utils/token.php, not EmailVerification.php.
- **Evidence:** utils/token.php lines 42-49
- **Status:** False Positive (Verified Safe)
- **Recommended Fix:** Update static check to inspect both EmailVerification.php and utils/token.php.
