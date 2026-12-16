import subprocess
import time
import urllib.request
import pytest
from selenium import webdriver
from selenium.webdriver.common.by import By
from selenium.webdriver.edge.options import Options as EdgeOptions
from selenium.webdriver.support import expected_conditions as EC
from selenium.webdriver.support.ui import WebDriverWait

from testing.website.config.web_config import HEADLESS, IMPLICIT_WAIT_SEC, WEB_ROOT, WEB_URL


@pytest.fixture(scope="module")
def web_session():
    proc = subprocess.Popen(
        ["cmd", "/c", "npx", "vite", "--port", "4173", "--host", "127.0.0.1"],
        cwd=str(WEB_ROOT),
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
    )
    ready = False
    for _ in range(30):
        try:
            with urllib.request.urlopen(WEB_URL, timeout=1) as resp:
                if resp.status == 200:
                    ready = True
                    break
        except Exception:
            time.sleep(0.5)
    if not ready:
        proc.terminate()
        pytest.skip("Vite dev server failed to start")

    opts = EdgeOptions()
    if HEADLESS:
        opts.add_argument("--headless=new")
    opts.add_argument("--disable-gpu")
    opts.add_argument("--window-size=1366,900")
    drv = webdriver.Edge(options=opts)
    yield drv
    drv.quit()
    proc.terminate()


def test_web_landing_loads(web_session):
    web_session.get(WEB_URL + "/")
    h1 = WebDriverWait(web_session, IMPLICIT_WAIT_SEC).until(
        EC.visibility_of_element_located((By.CSS_SELECTOR, ".hero-copy h1"))
    )
    assert len(h1.text.strip()) > 0


def test_web_signin_role_choices(web_session):
    web_session.get(WEB_URL + "/signin")
    btns = WebDriverWait(web_session, IMPLICIT_WAIT_SEC).until(
        EC.presence_of_all_elements_located((By.CSS_SELECTOR, ".auth-role-choices button"))
    )
    assert len(btns) == 3
