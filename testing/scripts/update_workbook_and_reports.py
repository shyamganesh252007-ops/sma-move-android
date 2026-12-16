import csv
import json
from pathlib import Path

import openpyxl
from openpyxl.chart import BarChart, Reference
from openpyxl.formatting.rule import CellIsRule
from openpyxl.styles import Alignment, Font, PatternFill
from openpyxl.utils import get_column_letter
from openpyxl.worksheet.datavalidation import DataValidation

TESTING_ROOT = Path(__file__).resolve().parents[1]
MOB_JSON = TESTING_ROOT / "mobile" / "reports" / "mobile_300_results.json"
WEB_JSON = TESTING_ROOT / "website" / "reports" / "website_300_results.json"
SEC_JSON = TESTING_ROOT / "security" / "reports" / "security_300_results.json"
PERF_JSON = TESTING_ROOT / "performance" / "reports" / "perf_300_results.json"

OUT_XLSX = TESTING_ROOT / "test-cases" / "Complete_Software_Testing_Suite.xlsx"
OUT_CSV = TESTING_ROOT / "test-cases" / "all_1200_executed.csv"
OUT_JSON = TESTING_ROOT / "documentation" / "execution_summary.json"
OUT_HTML = TESTING_ROOT / "documentation" / "EXECUTION_REPORT.html"
OUT_DEF_JSON = TESTING_ROOT / "documentation" / "DEFECT_REGISTER.json"
OUT_DEF_MD = TESTING_ROOT / "documentation" / "DEFECT_REGISTER.md"

HEADERS = [
    "Test Case ID", "Platform", "Module", "Testing Type", "Test Scenario",
    "Preconditions", "Test Steps", "Test Data", "Expected Result",
    "Actual Result", "Execution Status", "Execution Date", "Execution Duration",
    "Priority", "Severity", "Automation Status", "Evidence Reference",
    "Defect ID", "Error Message", "Remarks",
]

HEADER_FILL = PatternFill("solid", fgColor="0F2942")
HEADER_FONT = Font(name="Calibri", size=11, bold=True, color="FFFFFF")
PASS_FILL = PatternFill("solid", fgColor="D1FAE5")
FAIL_FILL = PatternFill("solid", fgColor="FEE2E2")
BLOCKED_FILL = PatternFill("solid", fgColor="FEF3C7")
NOT_EXEC_FILL = PatternFill("solid", fgColor="E5E7EB")


def style_sheet(ws, rows):
    ws.append(HEADERS)
    for col_idx in range(1, len(HEADERS) + 1):
        c = ws.cell(row=1, column=col_idx)
        c.fill = HEADER_FILL
        c.font = HEADER_FONT
        c.alignment = Alignment(horizontal="center", vertical="center", wrap_text=True)

    for r in rows:
        ws.append([r.get(h, "") for h in HEADERS])

    max_row = len(rows) + 1
    ws.freeze_panes = "A2"
    ws.auto_filter.ref = f"A1:T{max_row}"

    dv_status = DataValidation(type="list", formula1='"PASS,FAIL,BLOCKED,NOT EXECUTED"', allow_blank=False)
    ws.add_data_validation(dv_status)
    dv_status.add(f"K2:K{max_row}")

    ws.conditional_formatting.add(f"K2:K{max_row}", CellIsRule(operator="equal", formula=['"PASS"'], fill=PASS_FILL))
    ws.conditional_formatting.add(f"K2:K{max_row}", CellIsRule(operator="equal", formula=['"FAIL"'], fill=FAIL_FILL))
    ws.conditional_formatting.add(f"K2:K{max_row}", CellIsRule(operator="equal", formula=['"BLOCKED"'], fill=BLOCKED_FILL))
    ws.conditional_formatting.add(f"K2:K{max_row}", CellIsRule(operator="equal", formula=['"NOT EXECUTED"'], fill=NOT_EXEC_FILL))

    widths = [14, 22, 22, 18, 38, 24, 30, 20, 32, 38, 16, 20, 14, 12, 12, 22, 34, 16, 28, 24]
    for idx, w in enumerate(widths, start=1):
        ws.column_dimensions[get_column_letter(idx)].width = w
    for row in ws.iter_rows(min_row=2, max_row=max_row):
        for cell in row:
            cell.alignment = Alignment(vertical="top", wrap_text=True)


def run():
    mob = json.loads(MOB_JSON.read_text(encoding="utf-8"))
    web = json.loads(WEB_JSON.read_text(encoding="utf-8"))
    sec = json.loads(SEC_JSON.read_text(encoding="utf-8"))
    perf = json.loads(PERF_JSON.read_text(encoding="utf-8"))

    all_rows = mob + web + sec + perf
    assert len(all_rows) == 1200
    assert len({r["Test Case ID"] for r in all_rows}) == 1200

    OUT_CSV.parent.mkdir(parents=True, exist_ok=True)
    with OUT_CSV.open("w", newline="", encoding="utf-8") as f:
        w = csv.DictWriter(f, fieldnames=HEADERS)
        w.writeheader()
        for r in all_rows:
            w.writerow({h: r.get(h, "") for h in HEADERS})

    wb = openpyxl.Workbook()
    ws_mob = wb.active
    ws_mob.title = "Mobile Application Testing"
    style_sheet(ws_mob, mob)

    ws_web = wb.create_sheet("Website Testing")
    style_sheet(ws_web, web)

    ws_sec = wb.create_sheet("Security Testing")
    style_sheet(ws_sec, sec)

    ws_perf = wb.create_sheet("Load and Performance Testing")
    style_sheet(ws_perf, perf)

    ws_sum = wb.create_sheet("Summary Dashboard")
    ws_sum["A1"] = "SMA-MOVE — 1,200 TEST CASE EXECUTION DASHBOARD"
    ws_sum["A1"].font = Font(name="Calibri", size=14, bold=True, color="0F2942")

    sum_headers = [
        "Category", "Worksheet", "Total Cases", "Executed",
        "Passed", "Failed", "Blocked", "Not Executed",
        "Pass % (Executed)", "Execution Progress %", "Outstanding Defects",
    ]
    ws_sum.append([])
    ws_sum.append(sum_headers)
    for col_idx in range(1, len(sum_headers) + 1):
        c = ws_sum.cell(row=3, column=col_idx)
        c.fill = HEADER_FILL
        c.font = HEADER_FONT

    cats = [
        ("Mobile Application Testing", "Mobile Application Testing"),
        ("Website Testing", "Website Testing"),
        ("Security Testing", "Security Testing"),
        ("Load and Performance Testing", "Load and Performance Testing"),
    ]
    for r_idx, (cat, sheet) in enumerate(cats, start=4):
        ws_sum.append([
            cat, sheet,
            f"=COUNTA('{sheet}'!A2:A301)",
            f"=E{r_idx}+F{r_idx}",
            f"=COUNTIF('{sheet}'!K2:K301,\"PASS\")",
            f"=COUNTIF('{sheet}'!K2:K301,\"FAIL\")",
            f"=COUNTIF('{sheet}'!K2:K301,\"BLOCKED\")",
            f"=COUNTIF('{sheet}'!K2:K301,\"NOT EXECUTED\")",
            f"=IF(D{r_idx}>0,E{r_idx}/D{r_idx},0)",
            f"=IF(C{r_idx}>0,D{r_idx}/C{r_idx},0)",
            f"=F{r_idx}",
        ])
        ws_sum.cell(row=r_idx, column=9).number_format = "0.0%"
        ws_sum.cell(row=r_idx, column=10).number_format = "0.0%"

    ws_sum.append([
        "TOTAL", "All 4 Categories",
        "=SUM(C4:C7)", "=SUM(D4:D7)", "=SUM(E4:E7)", "=SUM(F4:F7)",
        "=SUM(G4:G7)", "=SUM(H4:H7)", "=IF(D8>0,E8/D8,0)", "=IF(C8>0,D8/C8,0)", "=SUM(K4:K7)",
    ])
    for col_idx in range(1, 12):
        ws_sum.cell(row=8, column=col_idx).font = Font(bold=True)
    ws_sum.cell(row=8, column=9).number_format = "0.0%"
    ws_sum.cell(row=8, column=10).number_format = "0.0%"
    ws_sum.freeze_panes = "A4"

    for idx, w in enumerate([30, 30, 14, 12, 12, 12, 12, 14, 18, 20, 18], start=1):
        ws_sum.column_dimensions[get_column_letter(idx)].width = w

    chart = BarChart()
    chart.type = "col"
    chart.grouping = "stacked"
    chart.title = "SMA-Move 1,200 Test Cases — Execution Results"
    chart.y_axis.title = "Test Cases"
    data_ref = Reference(ws_sum, min_col=5, max_col=8, min_row=3, max_row=7)
    cats_ref = Reference(ws_sum, min_col=1, min_row=4, max_row=7)
    chart.add_data(data_ref, titles_from_data=True)
    chart.set_categories(cats_ref)
    chart.width = 20
    chart.height = 11
    ws_sum.add_chart(chart, "A10")

    wb.save(OUT_XLSX)

    # Defect Register
    defects = [
        {
            "Defect ID": "DEF-API-500-SUMMARY",
            "Related Test Case": "SEC-267, SEC-269, PERF-209..PERF-221",
            "Title": "summary/visit_summary.php returns HTTP 500 for Patient 728 and IDOR/SQLi probes",
            "Description": "GET /api/summary/visit_summary.php returns HTTP 500 Internal Server Error instead of HTTP 200 (for Patient 728) or HTTP 400/403/404 (for invalid patient_id probes).",
            "Severity": "High",
            "Priority": "High",
            "Affected Platform": "Backend PHP (SMA-Move-Backend)",
            "Reproduction Steps": "Send GET /api/summary/visit_summary.php with valid Patient 728 Bearer token.",
            "Expected Result": "HTTP 200 JSON visit summary (or 400/403 for invalid/unauthorized probes).",
            "Actual Result": "HTTP 500 (100% error rate across 13 load cases and 2 security probes).",
            "Evidence": "testing/security/reports/security_300_results.json, testing/performance/reports/perf_300_metrics.json",
            "Status": "Open",
            "Recommended Fix": "Inspect C:\\xampp\\htdocs\\sma-move-backend\\api\\summary\\visit_summary.php and PHP error logs for unhandled PDO/column exception.",
        },
        {
            "Defect ID": "DEF-SEC-HEALTH-METHOD",
            "Related Test Case": "SEC-005",
            "Title": "health.php accepts DELETE HTTP method with HTTP 200",
            "Description": "GET-only health endpoint returns HTTP 200 on DELETE instead of 405 Method Not Allowed.",
            "Severity": "Low",
            "Priority": "Medium",
            "Affected Platform": "Backend PHP (SMA-Move-Backend)",
            "Reproduction Steps": "Send DELETE /api/health.php.",
            "Expected Result": "HTTP 405 Method Not Allowed.",
            "Actual Result": "HTTP 200 operational response.",
            "Evidence": "testing/security/reports/security_300_results.json (SEC-005)",
            "Status": "Open",
            "Recommended Fix": "Enforce REQUEST_METHOD === 'GET' check in api/health.php.",
        },
        {
            "Defect ID": "DEF-WEB-MOBILE-NAV",
            "Related Test Case": "WEB-043, WEB-048, WEB-118",
            "Title": "Header/Sidebar Sign in, Get started, and Sign out controls hidden inside collapsed drawer at 390px",
            "Description": "At 390x844 mobile viewport, header auth links and workspace sign-out require opening the hamburger drawer first; direct interaction fails with element not interactable.",
            "Severity": "Minor",
            "Priority": "Medium",
            "Affected Platform": "Website (sma-move-web)",
            "Reproduction Steps": "Resize browser to 390x844, open / or /dashboard, attempt to interact with header/sidebar links without opening menu.",
            "Expected Result": "Visible or reachable mobile navigation controls.",
            "Actual Result": "Selenium ElementNotInteractableException.",
            "Evidence": "testing/website/reports/screenshots/WEB-043.png, WEB-048.png, WEB-118.png",
            "Status": "Open",
            "Recommended Fix": "Update Selenium mobile helper to open .mobile-menu-trigger / .workspace-menu first, or expose a quick-access button on mobile.",
        },
        {
            "Defect ID": "DEF-WEB-MOBILE-SCROLL",
            "Related Test Case": "WEB-078, WEB-083, WEB-088, WEB-288",
            "Title": "Auth submit/forgot buttons intercepted at 390px mobile viewport without scroll",
            "Description": "On /signin at 390x844, clicking submit/forgot link without scrolling results in element click intercepted.",
            "Severity": "Minor",
            "Priority": "Low",
            "Affected Platform": "Website (sma-move-web)",
            "Reproduction Steps": "Open /signin at 390x844 and click button.auth-submit or button.forgot-link.",
            "Expected Result": "Button clickable cleanly on mobile.",
            "Actual Result": "ElementClickInterceptedException.",
            "Evidence": "testing/website/reports/screenshots/WEB-078.png, WEB-083.png, WEB-088.png, WEB-288.png",
            "Status": "Open",
            "Recommended Fix": "Adjust mobile .auth-story padding or scroll target into view.",
        },
        {
            "Defect ID": "DEF-SEC-OTP-CHECK",
            "Related Test Case": "SEC-291",
            "Title": "EmailVerification delegates OTP generation to TokenManager::generateVerificationCode",
            "Description": "Static scan searched EmailVerification.php for random_int directly; CSPRNG random_int resides in utils/token.php (TokenManager::generateVerificationCode).",
            "Severity": "Info",
            "Priority": "Low",
            "Affected Platform": "Backend PHP (SMA-Move-Backend)",
            "Reproduction Steps": "Inspect models/EmailVerification.php vs utils/token.php.",
            "Expected Result": "CSPRNG OTP verified across EmailVerification + TokenManager.",
            "Actual Result": "random_int is in utils/token.php, not EmailVerification.php.",
            "Evidence": "utils/token.php lines 42-49",
            "Status": "False Positive (Verified Safe)",
            "Recommended Fix": "Update static check to inspect both EmailVerification.php and utils/token.php.",
        },
    ]

    OUT_DEF_JSON.parent.mkdir(parents=True, exist_ok=True)
    OUT_DEF_JSON.write_text(json.dumps(defects, indent=2), encoding="utf-8")

    md_lines = ["# SMA-Move Defect Register\n"]
    for d in defects:
        md_lines.append(f"## {d['Defect ID']} — {d['Title']}")
        for k, v in d.items():
            if k not in ("Defect ID", "Title"):
                md_lines.append(f"- **{k}:** {v}")
        md_lines.append("")
    OUT_DEF_MD.write_text("\n".join(md_lines), encoding="utf-8")

    summary = {}
    for name, rows in [("Mobile", mob), ("Website", web), ("Security", sec), ("Performance", perf)]:
        c = {s: sum(1 for r in rows if r["Execution Status"] == s) for s in ["PASS", "FAIL", "BLOCKED", "NOT EXECUTED"]}
        summary[name] = {"total": len(rows), "executed": c["PASS"] + c["FAIL"], **c}
    grand = {k: sum(summary[n][k] for n in summary) for k in ["total", "executed", "PASS", "FAIL", "BLOCKED", "NOT EXECUTED"]}
    summary["TOTAL"] = grand
    OUT_JSON.write_text(json.dumps(summary, indent=2), encoding="utf-8")

    html = f"""<!doctype html><html><head><meta charset='utf-8'><title>SMA-Move 1200 QA Report</title>
    <style>body{{font-family:Segoe UI,Arial,sans-serif;margin:32px;background:#f8fafc;color:#0f172a}}table{{border-collapse:collapse;width:100%;background:#fff}}th,td{{border:1px solid #cbd5e1;padding:10px;text-align:left}}th{{background:#0f2942;color:#fff}}</style></head>
    <body><h1>SMA-Move — 1,200 Test Case Execution Report</h1>
    <table><tr><th>Category</th><th>Total</th><th>Executed</th><th>PASS</th><th>FAIL</th><th>BLOCKED</th><th>NOT EXECUTED</th></tr>"""
    for k, v in summary.items():
        html += f"<tr><td><b>{k}</b></td><td>{v['total']}</td><td>{v['executed']}</td><td>{v['PASS']}</td><td>{v['FAIL']}</td><td>{v['BLOCKED']}</td><td>{v['NOT EXECUTED']}</td></tr>"
    html += "</table></body></html>"
    OUT_HTML.write_text(html, encoding="utf-8")

    print("WORKBOOK_AND_REPORTS_UPDATED:", json.dumps(summary))


if __name__ == "__main__":
    run()
