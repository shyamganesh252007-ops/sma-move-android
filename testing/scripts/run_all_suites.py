import subprocess
import sys
from pathlib import Path

SCRIPTS = Path(__file__).resolve().parent


def main():
    cat = sys.argv[1] if len(sys.argv) > 1 else "all"
    mapping = {
        "mobile": ["execute_mobile_300.py"],
        "website": ["execute_website_300.py"],
        "security": ["execute_security_300.py"],
        "performance": ["execute_perf_300.py"],
        "all": [
            "execute_mobile_300.py",
            "execute_website_300.py",
            "execute_security_300.py",
            "execute_perf_300.py",
            "update_workbook_and_reports.py",
        ],
    }
    for script in mapping.get(cat, mapping["all"]):
        subprocess.run([sys.executable, str(SCRIPTS / script)], check=True)


if __name__ == "__main__":
    main()
