"""Orquestador de las 8 pruebas y generador del bloque de resultados.

Ejecuta todas las suites en orden, agrega los resultados y actualiza el bloque
de resultados del informe `docs/fase-4/informe-pruebas.md`.

Uso:
    python -m qa.run_all                          # ejecuta todo
    python -m qa.run_all --quick                  # versión corta (smoke + sin estrés)
    python -m qa.run_all --report-only            # solo regenera el bloque del informe
    python -m qa.run_all --skip-dast              # omite ZAP
"""

from __future__ import annotations

import argparse
import json
import subprocess
import sys
from pathlib import Path

from qa.common.config import BASE_URL, FRONTEND_URL

ROOT = Path(__file__).resolve().parents[1]
RESULTADOS = ROOT / "qa" / "resultados"
INFORME = ROOT / "docs" / "fase-4" / "informe-pruebas.md"

SUITES = {
    "Funcionales": RESULTADOS / "funcionales.json",
    "Aceptación": RESULTADOS / "aceptacion.json",
    "Seguridad": RESULTADOS / "seguridad.json",
    "Usuario": RESULTADOS / "usuario.json",
    "SAST": RESULTADOS / "sast" / "sast.json",
    "DAST": RESULTADOS / "dast.json",
}


def _load(path: Path) -> dict | None:
    if not path.exists():
        return None
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except (json.JSONDecodeError, OSError):
        return None


def _k6_metrics(path: Path) -> dict | None:
    return _load(path)


def _run_python(module: str, extra_env: dict | None = None) -> None:
    import os

    env = dict(os.environ)
    env["BASE_URL"] = BASE_URL
    env["FRONTEND_URL"] = FRONTEND_URL
    if extra_env:
        env.update(extra_env)
    subprocess.run(
        [sys.executable, "-m", module],
        cwd=ROOT,
        env=env,
        check=False,
    )


def _run_k6(script: str) -> None:
    import os

    env = dict(os.environ)
    env["BASE_URL"] = BASE_URL
    k6 = Path("C:/Program Files/k6/k6.exe")
    if not k6.exists():
        print("k6 no encontrado; se omite la prueba de carga.")
        return
    subprocess.run(
        [str(k6), "run", f"qa/carga/k6/{script}"],
        cwd=ROOT,
        env=env,
        check=False,
    )


def run_suites(skip_sast: bool, skip_dast: bool, quick: bool) -> None:
    RESULTADOS.mkdir(parents=True, exist_ok=True)
    (RESULTADOS / "carga").mkdir(parents=True, exist_ok=True)
    (RESULTADOS / "sast").mkdir(parents=True, exist_ok=True)
    (RESULTADOS / "dast").mkdir(parents=True, exist_ok=True)

    print("1/6 Funcionales")
    _run_python("qa.funcionales.e2e_api")
    print("2/6 Aceptación")
    _run_python("qa.aceptacion.aceptacion_api")
    print("3/6 Seguridad")
    _run_python("qa.seguridad.seguridad_api")
    print("4/6 Usuario")
    _run_python("qa.usuario.run_usabilidad")

    if skip_sast:
        print("SAST omitido")
    else:
        print("5/6 SAST (Semgrep, Trivy, npm audit, detect-secrets)")
        subprocess.run([sys.executable, "-m", "qa.seguridad.sast.run_sast"], cwd=ROOT, check=False)

    if skip_dast:
        print("DAST omitido")
    else:
        print("6/6 DAST (OWASP ZAP)")
        subprocess.run([sys.executable, "-m", "qa.seguridad.dast.run_dast"], cwd=ROOT, check=False)

    print("Carga y estrés (k6)")
    if quick:
        _run_k6("smoke.js")
    else:
        _run_k6("load.js")
        _run_k6("stress.js")

    generate_report()


# ------------------------------------------------------------------ informe
def _case_table(case: dict) -> list[str]:
    icon = {"PASS": "✅ PASS", "FAIL": "❌ FAIL", "SKIP": "⚠️ SKIP"}.get(case["status"], case["status"])
    detail = (case.get("detail") or "").replace("|", "\\|").replace("\n", " ")
    return [f"| {case['id']} | {case['name']} | {icon} | {detail} |"]


def _suite_block(title: str, data: dict | None) -> str:
    if not data:
        return f"### {title}\n\n> ⚠️ Sin resultados (no se ejecutó o no se generó el archivo).\n"
    summary = data.get("summary", {})
    lines = [
        f"### {title}",
        "",
        f"**{summary.get('passed', 0)}/{summary.get('total', 0)} PASS · "
        f"{summary.get('failed', 0)} FAIL · {summary.get('skipped', 0)} SKIP** "
        f"({data.get('base_url', '')})",
        "",
        "| ID | Caso | Resultado | Detalle |",
        "|---|---|---|---|",
    ]
    for case in data.get("cases", []):
        lines.extend(_case_table(case))
    return "\n".join(lines) + "\n"


def _carga_block(load: dict | None, stress: dict | None) -> str:
    lines = ["### Carga y estrés (k6)", ""]
    if load:
        m = load.get("metricas", load)
        base = load.get("base_url", "")
        lines.append(
            f"- **Carga** (`{base}`): {m.get('peticiones', 0)} peticiones, "
            f"{round(m.get('fallidas', 0) * 100, 2)}% fallidas, "
            f"p95 {round(m.get('duracion_p95_ms', 0))} ms, "
            f"throughput {round(m.get('throughput_rps', 0), 2)} req/s, "
            f"máx. {m.get('vus_max', 0)} VUs."
        )
    if stress:
        m = stress.get("metricas", stress)
        base = stress.get("base_url", "")
        lines.append(
            f"- **Estrés** (`{base}`): {m.get('peticiones', 0)} peticiones, "
            f"{round(m.get('fallidas_rate', 0) * 100, 2)}% fallidas, "
            f"p95 {round(m.get('duracion_p95_ms', 0))} ms, "
            f"p99 {round(m.get('duracion_p99_ms', 0))} ms, "
            f"máx. {m.get('vus_max', 0)} VUs."
        )
    return "\n".join(lines) + "\n"


def generate_report() -> str:
    suites = {name: _load(path) for name, path in SUITES.items()}
    load = _k6_metrics(RESULTADOS / "carga" / "load-summary.json")
    stress = _k6_metrics(RESULTADOS / "carga" / "stress-summary.json")

    total = sum(s["summary"]["total"] for s in suites.values() if s)
    passed = sum(s["summary"]["passed"] for s in suites.values() if s)
    failed = sum(s["summary"]["failed"] for s in suites.values() if s)
    skipped = sum(s["summary"]["skipped"] for s in suites.values() if s)

    api_env = suites["Funcionales"].get("base_url") if suites["Funcionales"] else BASE_URL
    front_env = suites["Usuario"].get("base_url") if suites["Usuario"] else FRONTEND_URL

    resumen_lines = [
        f"- **Total:** {total} casos · **PASS:** {passed} · **FAIL:** {failed} · **SKIP:** {skipped}",
        f"- **Entorno API:** `{api_env}`",
        f"- **Entorno frontend:** `{front_env}`",
    ]
    for name in SUITES:
        s = suites[name]
        if s:
            resumen_lines.append(
                f"- **{name}:** {s['summary']['passed']}/{s['summary']['total']} PASS"
            )

    block = []
    block.append("\n".join(resumen_lines))
    block.append("")
    for name, data in suites.items():
        block.append(_suite_block(name, data))
    block.append(_carga_block(load, stress))

    content = "\n".join(block)

    if INFORME.exists():
        text = INFORME.read_text(encoding="utf-8")
        if "<!-- RESULTADOS_INICIO -->" in text and "<!-- RESULTADOS_FIN -->" in text:
            before = text.split("<!-- RESULTADOS_INICIO -->", 1)[0]
            after = text.split("<!-- RESULTADOS_FIN -->", 1)[1]
            nuevo = before + "<!-- RESULTADOS_INICIO -->\n\n" + content + "\n\n<!-- RESULTADOS_FIN -->" + after
            INFORME.write_text(nuevo, encoding="utf-8")
            print(f"Informe actualizado: {INFORME}")
    return content


def main(argv: list[str] | None = None) -> int:
    global BASE_URL  # noqa: PLW0603
    parser = argparse.ArgumentParser(description="Orquestador de las 8 pruebas")
    parser.add_argument("--base-url", default=BASE_URL)
    parser.add_argument("--quick", action="store_true")
    parser.add_argument("--skip-sast", action="store_true")
    parser.add_argument("--skip-dast", action="store_true")
    parser.add_argument("--report-only", action="store_true")
    args = parser.parse_args(argv)

    BASE_URL = args.base_url.rstrip("/")

    if args.report_only:
        generate_report()
        return 0

    run_suites(args.skip_sast, args.skip_dast, args.quick)
    return 0


if __name__ == "__main__":
    sys.exit(main())
