"""DAST con OWASP ZAP sobre la API (importa el contrato OpenAPI).

Levanta ZAP en modo daemon (headless), importa el OpenAPI del backend y ejecuta
un escaneo activo acotado en el tiempo. El resultado se guarda como JSON con
los alerts (riesgo, nombre, URL y descripción).

Uso:
    python -m qa.seguridad.dast.run_dast
    BASE_URL=https://mi-dominio python -m qa.seguridad.dast.run_dast --max-minutes 5
"""

from __future__ import annotations

import argparse
import json
import shutil
import subprocess
import sys
import time
from pathlib import Path

from qa.common.config import BASE_URL
from qa.common.reporting import SuiteResult, Timer

ZAP_HOME_CANDIDATES = [
    Path("C:/Program Files/ZAP/Zed Attack Proxy"),
    Path.home() / "AppData/Local/Microsoft/WinGet/Packages/ZAP.ZAP_Microsoft.Winget.Source_8wekyb3d8bbwe",
]
PORT = 8081
KEY = "qa123"


def find_zap() -> Path | None:
    for base in ZAP_HOME_CANDIDATES:
        for name in ("zap.bat", "ZAP.exe"):
            candidate = base / name
            if candidate.exists():
                return candidate
    which = shutil.which("zap.bat") or shutil.which("zap")
    return Path(which) if which else None


def _zap_up() -> bool:
    try:
        import requests

        requests.get(f"http://localhost:{PORT}/", timeout=2)
        return True
    except Exception:  # noqa: BLE001
        return False


def start_zap(zap: Path) -> None:
    subprocess.Popen(
        [
            str(zap),
            "-daemon",
            "-port",
            str(PORT),
            "-config",
            f"api.key={KEY}",
            "-config",
            "api.addrs.addr.name=.*",
            "-config",
            "api.addrs.addr.regex=true",
        ],
        cwd=zap.parent,
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
    )
    for _ in range(120):
        if _zap_up():
            return
        time.sleep(1)
    raise RuntimeError("ZAP no levantó en el puerto " + str(PORT))


def ejecutar(base_url: str, max_minutes: int) -> SuiteResult:
    suite = SuiteResult("dast", "DAST", base_url)

    zap = find_zap()
    if zap is None:
        suite.skip("DAST-01", "Escaneo activo con OWASP ZAP", "ZAP no está instalado")
        return suite.finish()

    try:
        from zapv2 import ZAPv2
    except ImportError:
        suite.skip("DAST-01", "Escaneo activo con OWASP ZAP", "pip install zaproxy no está instalado")
        return suite.finish()

    timer = Timer()
    try:
        if not _zap_up():
            start_zap(zap)
        z = ZAPv2(apikey=KEY, proxies={"http": f"http://localhost:{PORT}", "https": f"http://localhost:{PORT}"})
        z.core.new_session(name="dast", overwrite=True)

        target = f"{base_url}/v3/api-docs"
        imported = z.openapi.import_url(target)
        suite.notes.append(f"OpenAPI importado: {target}")

        # Escaneo pasivo durante el spider de los endpoints importados.
        scan_id = z.ascan.scan(url=base_url, recurse=True, inscopeonly=False)
        suite.notes.append(f"Active scan iniciado: id={scan_id}")

        deadline = time.time() + max_minutes * 60
        status = "0"
        while int(status) < 100 and time.time() < deadline:
            time.sleep(5)
            status = z.ascan.status(scan_id)
        suite.notes.append(f"Active scan finalizado: {status}%")

        alerts = z.core.alerts(baseurl=base_url)
        # La API devuelve {'alerts': [...]} en versiones recientes.
        if isinstance(alerts, dict) and "alerts" in alerts:
            alerts = alerts["alerts"]

        out = Path("qa/resultados/dast/zap-alerts.json")
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(alerts, ensure_ascii=False, indent=2), encoding="utf-8")

        riesgo = {"High": 0, "Medium": 0, "Low": 0, "Informational": 0}
        for alert in alerts:
            riesgo[alert.get("risk", "Informational")] = riesgo.get(alert.get("risk", "Informational"), 0) + 1
        detalle = (
            f"{len(alerts)} alerts: High={riesgo.get('High', 0)}, Medium={riesgo.get('Medium', 0)}, "
            f"Low={riesgo.get('Low', 0)}, Informational={riesgo.get('Informational', 0)}"
        )
        suite.add("DAST-01", "Escaneo activo con OWASP ZAP", True, detalle, str(out), timer.ms)
    except Exception as exc:  # noqa: BLE001
        suite.add("DAST-01", "Escaneo activo con OWASP ZAP", False, f"{type(exc).__name__}: {exc}", duration_ms=timer.ms)

    return suite.finish()


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="DAST con OWASP ZAP")
    parser.add_argument("--base-url", default=BASE_URL)
    parser.add_argument("--max-minutes", type=int, default=3)
    parser.add_argument("--out", default="qa/resultados")
    args = parser.parse_args(argv)

    suite = ejecutar(args.base_url, args.max_minutes)
    suite.write_json(Path(args.out) / "dast.json")
    summary = suite.summary
    print(f"DAST: {summary['passed']}/{summary['total']} PASS, {summary['failed']} FAIL")
    for case in suite.cases:
        print(f"  {case.id} {case.status}: {case.detail}")
    return 0 if summary["failed"] == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
