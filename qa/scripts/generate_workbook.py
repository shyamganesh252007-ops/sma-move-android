import json
from pathlib import Path

import openpyxl
from openpyxl.chart import BarChart, Reference
from openpyxl.formatting.rule import CellIsRule
from openpyxl.styles import Alignment, Font, PatternFill
from openpyxl.utils import get_column_letter
from openpyxl.worksheet.datavalidation import DataValidation

WEB_RESULTS = Path(r"C:\Users\SCAD LAB\Desktop\sma-moveV4-web\qa\reports\web_results.json")
ANDROID_RESULTS = Path(r"C:\Users\SCAD LAB\StudioProjects\sma-move-android\qa\reports\android_results.json")
API_RESULTS = Path(r"C:\xampp\htdocs\sma-move-backend\qa\reports\api_results.json")
SEC_RESULTS = Path(r"C:\xampp\htdocs\sma-move-backend\qa\reports\security_results.json")
LOAD_RESULTS = Path(r"C:\xampp\htdocs\sma-move-backend\qa\reports\load_results.json")
INT_RESULTS = Path(r"C:\Users\SCAD LAB\Desktop\sma-moveV4-web\qa\reports\integration_results.json")
VULN_REG = Path(r"C:\xampp\htdocs\sma-move-backend\qa\reports\vulnerability_register.json")
LOAD_METRICS = Path(r"C:\xampp\htdocs\sma-move-backend\qa\reports\load_metrics.json")

OUT_XLSX = Path(r"C:\Users\SCAD LAB\StudioProjects\sma-move-android\qa\reports\SMA-Move-300-Test-Cases.xlsx")

HEADERS = [
    "Test ID", "Feature", "Scenario", "Preconditions", "Test Data",
    "Steps", "Expected Result", "Actual Result", "Execution Status",
    "Priority", "Severity", "Automation/Manual", "Evidence",
    "Defect Reference", "Remarks",
]

HEADER_FILL = PatternFill("solid", fgColor="0F2942")
HEADER_FONT = Font(name="Calibri", size=11, bold=True, color="FFFFFF")
TITLE_FONT = Font(name="Calibri", size=14, bold=True, color="0F2942")
SUB_FONT = Font(name="Calibri", size=11, bold=True, color="1E4D7B")

PASS_FILL = PatternFill("solid", fgColor="D1FAE5")
FAIL_FILL = PatternFill("solid", fgColor="FEE2E2")
BLOCKED_FILL = PatternFill("solid", fgColor="FEF3C7")
NOT_TESTED_FILL = PatternFill("solid", fgColor="E5E7EB")


def style_test_sheet(ws, rows):
    ws.append(HEADERS)
    for col_idx in range(1, len(HEADERS) + 1):
        c = ws.cell(row=1, column=col_idx)
        c.fill = HEADER_FILL
        c.font = HEADER_FONT
        c.alignment = Alignment(horizontal="center", vertical="center", wrap_text=True)

    for r in rows:
        ws.append([
            r["test_id"], r["feature"], r["scenario"], r["preconditions"], r["test_data"],
            r["steps"], r["expected"], r["actual"], r["status"],
            r["priority"], r["severity"], r["classification"], r["evidence"],
            r["defect_ref"], r["remarks"],
        ])

    max_row = len(rows) + 1
    ws.freeze_panes = "A2"
    ws.auto_filter.ref = f"A1:O{max_row}"

    dv = DataValidation(type="list", formula1='"PASS,FAIL,BLOCKED,NOT TESTED"', allow_blank=False)
    ws.add_data_validation(dv)
    dv.add(f"I2:I{max_row}")

    ws.conditional_formatting.add(f"I2:I{max_row}", CellIsRule(operator="equal", formula=['"PASS"'], fill=PASS_FILL))
    ws.conditional_formatting.add(f"I2:I{max_row}", CellIsRule(operator="equal", formula=['"FAIL"'], fill=FAIL_FILL))
    ws.conditional_formatting.add(f"I2:I{max_row}", CellIsRule(operator="equal", formula=['"BLOCKED"'], fill=BLOCKED_FILL))
    ws.conditional_formatting.add(f"I2:I{max_row}", CellIsRule(operator="equal", formula=['"NOT TESTED"'], fill=NOT_TESTED_FILL))

    widths = [12, 20, 38, 24, 24, 30, 30, 42, 16, 12, 12, 24, 32, 18, 28]
    for idx, w in enumerate(widths, start=1):
        ws.column_dimensions[get_column_letter(idx)].width = w
    for row in ws.iter_rows(min_row=2, max_row=max_row):
        for cell in row:
            cell.alignment = Alignment(vertical="top", wrap_text=True)


def build_workbook():
    web = json.loads(WEB_RESULTS.read_text(encoding="utf-8"))
    android = json.loads(ANDROID_RESULTS.read_text(encoding="utf-8"))
    api = json.loads(API_RESULTS.read_text(encoding="utf-8"))
    sec = json.loads(SEC_RESULTS.read_text(encoding="utf-8"))
    load = json.loads(LOAD_RESULTS.read_text(encoding="utf-8"))
    integ = json.loads(INT_RESULTS.read_text(encoding="utf-8"))
    vulns = json.loads(VULN_REG.read_text(encoding="utf-8"))
    load_metrics = json.loads(LOAD_METRICS.read_text(encoding="utf-8"))

    all_ids = [r["test_id"] for r in (web + android + api + sec + load + integ)]
    assert len(all_ids) == 300, f"Expected 300 tests, got {len(all_ids)}"
    assert len(set(all_ids)) == 300, "Duplicate test IDs detected!"

    wb = openpyxl.Workbook()
    # 1. Executive Dashboard
    ws_dash = wb.active
    ws_dash.title = "Executive Dashboard"

    # 2..7 Testing sheets
    sheet_map = [
        ("Web Testing", web),
        ("Android Testing", android),
        ("API Testing", api),
        ("Security Testing", sec),
        ("Load Testing", load),
        ("Integration & Privacy", integ),
    ]
    for name, data in sheet_map:
        ws = wb.create_sheet(title=name)
        style_test_sheet(ws, data)

    # 8. Defect Register
    ws_def = wb.create_sheet(title="Defect Register")
    def_headers = ["Defect ID", "Test ID", "Severity", "Component", "Description", "Impact", "Status", "Remediation"]
    ws_def.append(def_headers)
    for col_idx in range(1, len(def_headers) + 1):
        c = ws_def.cell(row=1, column=col_idx)
        c.fill = HEADER_FILL
        c.font = HEADER_FONT
    defects = [
        ("DEF-WEB-001", "WEB-045..052", "Major", "sma-move-web", "Web OCR document upload/extraction UI is not implemented in sma-move-web.", "Web users can list records but cannot run OCR upload from browser.", "Open", "Implement web OCR upload/review flow or document Android-only OCR scope."),
        ("DEF-WEB-002", "WEB-053..056", "Major", "sma-move-web", "Web MoveTrack exercise assignment UI is not implemented in sma-move-web.", "Professionals must use Android app or API to assign exercises.", "Open", "Add professional exercise assignment panel to web workspace if required."),
        ("DEF-SEC-001", "SEC-035", "High", "SMA-Move-Backend", "Existing PHP test_sec03_rate_limiting.php exited non-zero during automated CLI run.", "Rate limiter test harness may be sensitive to existing local rate-limit state.", "Open", "Inspect tests/test_sec03_rate_limiting.php output and isolate test IP/key."),
        ("DEF-SEC-002", "SEC-036", "Medium", "SMA-Move-Backend", "Existing PHP test_phase_5_4_meeting_link_security.php exited non-zero during CLI run.", "Meeting-link security regression test requires inspection against current schema.", "Open", "Re-run php tests/test_phase_5_4_meeting_link_security.php with verbose output."),
        ("DEF-SEC-003", "SEC-038", "Low", "sma-move-android", "network_security_config.xml allows cleartext HTTP for local college lab LAN testing.", "Acceptable for local XAMPP LAN demo; unsafe for public production.", "Mitigated (Dev)", "Restrict cleartextTrafficPermitted to false for release builds."),
    ]
    for d in defects:
        ws_def.append(list(d))
    ws_def.freeze_panes = "A2"
    ws_def.auto_filter.ref = f"A1:H{len(defects) + 1}"
    for idx, w in enumerate([16, 16, 12, 20, 40, 35, 16, 40], start=1):
        ws_def.column_dimensions[get_column_letter(idx)].width = w

    # 9. Environment & Configuration
    ws_env = wb.create_sheet(title="Environment & Configuration")
    ws_env.append(["Component", "Configuration / Value", "Verification Status"])
    for col_idx in range(1, 4):
        ws_env.cell(row=1, column=col_idx).fill = HEADER_FILL
        ws_env.cell(row=1, column=col_idx).font = HEADER_FONT
    env_rows = [
        ("OS", "Windows (College Lab PC)", "Verified"),
        ("Backend", "PHP 8.2.12 + MariaDB (XAMPP) @ http://localhost/sma-move-backend/api", "Operational"),
        ("Frontend", "React 19 + Vite 6 @ C:\\Users\\SCAD LAB\\Desktop\\sma-moveV4-web", "Built & Tested"),
        ("Android", "Kotlin + Jetpack Compose + MediaPipe Pose Landmarker Lite (44 suites, 422 unit tests)", "Built & Unit Tested"),
        ("Physical Device", "OPPO CPH2707 (Wireless ADB)", "Not Connected (60 hardware UI tests marked NOT TESTED)"),
        ("Synthetic Patient", "User ID 728 (clinical_sharing consent intentionally REVOKED)", "Verified Preserved"),
        ("Synthetic Professional", "User ID 729 (active, sandbox-verified)", "Verified"),
        ("Synthetic Caregiver", "User ID 730 (active, linked to 728)", "Verified"),
        ("GitHub Owner", "shyamganesh252007-ops (qa/comprehensive-300-test-validation)", "Branch Created"),
    ]
    for er in env_rows:
        ws_env.append(list(er))
    ws_env.freeze_panes = "A2"
    for idx, w in enumerate([24, 62, 36], start=1):
        ws_env.column_dimensions[get_column_letter(idx)].width = w

    # 10. Test Execution Summary
    ws_sum = wb.create_sheet(title="Test Execution Summary")
    sum_headers = ["Category", "Sheet", "Total", "Executed", "PASS", "FAIL", "BLOCKED", "NOT TESTED", "Pass % (of Executed)", "Automated Count", "Automation %"]
    ws_sum.append(sum_headers)
    for col_idx in range(1, len(sum_headers) + 1):
        ws_sum.cell(row=1, column=col_idx).fill = HEADER_FILL
        ws_sum.cell(row=1, column=col_idx).font = HEADER_FONT

    categories = [
        ("Website Functional", "Web Testing", len(web)),
        ("Android Functional", "Android Testing", len(android)),
        ("Backend API", "API Testing", len(api)),
        ("Security & Vulnerability", "Security Testing", len(sec)),
        ("Performance & Load", "Load Testing", len(load)),
        ("Integration, Privacy & A11y", "Integration & Privacy", len(integ)),
    ]
    for i, (cat, sheet, cnt) in enumerate(categories, start=2):
        last_r = cnt + 1
        ws_sum.append([
            cat,
            sheet,
            f"=COUNTA('{sheet}'!A2:A{last_r})",
            f"=C{i}-H{i}",
            f"=COUNTIF('{sheet}'!I2:I{last_r},\"PASS\")",
            f"=COUNTIF('{sheet}'!I2:I{last_r},\"FAIL\")",
            f"=COUNTIF('{sheet}'!I2:I{last_r},\"BLOCKED\")",
            f"=COUNTIF('{sheet}'!I2:I{last_r},\"NOT TESTED\")",
            f"=IF(D{i}>0,E{i}/D{i},0)",
            f"=COUNTIF('{sheet}'!L2:L{last_r},\"Automated*\")",
            f"=IF(C{i}>0,J{i}/C{i},0)",
        ])
        ws_sum.cell(row=i, column=9).number_format = "0.0%"
        ws_sum.cell(row=i, column=11).number_format = "0.0%"

    ws_sum.append([
        "TOTAL", "All 6 Suites",
        "=SUM(C2:C7)", "=SUM(D2:D7)", "=SUM(E2:E7)", "=SUM(F2:F7)",
        "=SUM(G2:G7)", "=SUM(H2:H7)", "=IF(D8>0,E8/D8,0)", "=SUM(J2:J7)", "=IF(C8>0,J8/C8,0)",
    ])
    for col_idx in range(1, 12):
        ws_sum.cell(row=8, column=col_idx).font = Font(bold=True)
    ws_sum.cell(row=8, column=9).number_format = "0.0%"
    ws_sum.cell(row=8, column=11).number_format = "0.0%"
    ws_sum.freeze_panes = "A2"
    for idx, w in enumerate([26, 22, 10, 12, 10, 10, 10, 12, 18, 16, 14], start=1):
        ws_sum.column_dimensions[get_column_letter(idx)].width = w

    chart = BarChart()
    chart.type = "col"
    chart.grouping = "stacked"
    chart.title = "SMA-Move 300 Test Cases — Execution Breakdown"
    chart.y_axis.title = "Test Cases"
    data_ref = Reference(ws_sum, min_col=5, max_col=8, min_row=1, max_row=7)
    cats_ref = Reference(ws_sum, min_col=1, min_row=2, max_row=7)
    chart.add_data(data_ref, titles_from_data=True)
    chart.set_categories(cats_ref)
    chart.width = 20
    chart.height = 11
    ws_sum.add_chart(chart, "A11")

    # Populate Executive Dashboard (referencing Test Execution Summary & Defect Register)
    ws_dash["A1"] = "SMA-MOVE — ENTERPRISE QA AUTOMATION & SECURITY DASHBOARD"
    ws_dash["A1"].font = TITLE_FONT
    ws_dash["A3"] = "KPI Summary"
    ws_dash["A3"].font = SUB_FONT
    kpis = [
        ("Total Documented Test Cases", "='Test Execution Summary'!C8"),
        ("Total Executed Test Cases", "='Test Execution Summary'!D8"),
        ("Passed", "='Test Execution Summary'!E8"),
        ("Failed", "='Test Execution Summary'!F8"),
        ("Blocked", "='Test Execution Summary'!G8"),
        ("Not Tested (Hardware / Feature Gap)", "='Test Execution Summary'!H8"),
        ("Pass Rate (Executed)", "='Test Execution Summary'!I8"),
        ("Automation Coverage", "='Test Execution Summary'!K8"),
        ("Open Defects / Findings", "=COUNTA('Defect Register'!A2:A6)"),
    ]
    for r_idx, (label, formula) in enumerate(kpis, start=4):
        ws_dash.cell(row=r_idx, column=1, value=label).font = Font(bold=True)
        c = ws_dash.cell(row=r_idx, column=2, value=formula)
        if "Rate" in label or "Coverage" in label:
            c.number_format = "0.0%"

    ws_dash["A15"] = "Load Benchmark Highlights (Local XAMPP)"
    ws_dash["A15"].font = SUB_FONT
    ws_dash.append(["Endpoint", "Concurrency (VU)", "Avg (ms)", "P95 (ms)", "P99 (ms)", "RPS", "Error %"])
    for m in load_metrics[:12]:
        ws_dash.append([m["endpoint"], m["concurrency"], m["avg_ms"], m["p95_ms"], m["p99_ms"], m["rps"], m["error_pct"]])

    for idx, w in enumerate([38, 22, 14, 14, 14, 14, 14], start=1):
        ws_dash.column_dimensions[get_column_letter(idx)].width = w

    OUT_XLSX.parent.mkdir(parents=True, exist_ok=True)
    wb.save(OUT_XLSX)
    print(f"WORKBOOK_GENERATED path={OUT_XLSX} total_tests={len(all_ids)} vulns={len(vulns)}")


if __name__ == "__main__":
    build_workbook()
