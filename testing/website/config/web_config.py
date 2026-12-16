import os
from pathlib import Path

WEB_URL = os.environ.get("SMA_MOVE_WEB_URL", "http://127.0.0.1:4173")
WEB_ROOT = Path(os.environ.get("SMA_MOVE_WEB_ROOT", r"C:\Users\SCAD LAB\Desktop\sma-moveV4-web"))
API_BASE = os.environ.get("SMA_MOVE_API_BASE", "http://localhost/sma-move-backend/api")
HEADLESS = os.environ.get("HEADLESS", "1") != "0"
IMPLICIT_WAIT_SEC = int(os.environ.get("WEB_WAIT_SEC", "6"))
