"""Ejecuta SAST y genera resultados en JSON/Markdown.

Herramientas:
- Semgrep (Java, TypeScript y reglas de secretos)
- Trivy (vulnerabilidades de dependencias, secretos y misconfiguraciones)
- npm audit (dependencias del frontend)
- detect-secrets (secretos en el repositorio)

Uso:
    python -m qa.seguridad.sast.run_sast
"""

from __future__ import annotations

import json
import shutil
import subprocess
import sys
from pathlib import Path

from qa.common.reporting import SuiteResult, Timer

ROOT = Path(__file__).resolve().parents[3]
OUT = ROOT / "qa" / "resultados" / "sast"
TRIVY_CANDIDATES = [
    Path.home() / "AppData/Local/Microsoft/WinGet/Packages",
]
PY_SCRIPTS = Path.home() / "AppData/Roaming/Python/Python312/Scripts"


def _find_trivy() -> str | None:
    found = shutil.which("trivy")
    if found:
        return found
    for base in TRIVY_CANDIDATES:
        for candidate in base.glob("AquaSecurity.Trivy*/trivy.exe"):
            return str(candidate)
    return None


def _find_semgrep() -> str | None:
    for name in ("pysemgrep.exe", "semgrep.exe"):
        candidate = PY_SCRIPTS / name
        if candidate.exists():
            return str(candidate)
    return shutil.which("semgrep") or shutil.which("pysemgrep")


def _run(cmd: list[str], timeout: int = 600, env: dict | None = None) -> subprocess.CompletedProcess:
    return subprocess.run(
        cmd,
        cwd=ROOT,
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        timeout=timeout,
        env=env,
    )


def _json_load(path: Path):
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError):
        return None


def _semgrep(suite: SuiteResult, out: Path) -> None:
    semgrep = _find_semgrep()
    target = out / "semgrep.json"
    if not semgrep:
        suite.skip("SAST-01", "Semgrep sobre backend y frontend", "semgrep no está instalado")
        return
    import os

    env = dict(os.environ)
    env["PATH"] = str(PY_SCRIPTS) + os.pathsep + env.get("PATH", "")
    cmd = [
        semgrep,
        "--config",
        "p/java",
        "--config",
        "p/typescript",
        "--config",
        "p/secrets",
        "--json",
        "--output",
        str(target),
        "--metrics=off",
        "backend/src",
        "frontend/src",
    ]
    timer = Timer()
    try:
        proc = _run(cmd, timeout=900, env=env)
        data = _json_load(target) or {}
        findings = data.get("results", [])
        errors = data.get("errors", [])
        detail = f"{len(findings)} hallazgos, {len(errors)} errores de reglas"
        suite.add("SAST-01", "Semgrep sobre backend y frontend", len(errors) == 0, detail, str(target), timer.ms)
        if proc.returncode not in (0, 1):
            suite.notes.append(f"Semgrep terminó con código {proc.returncode}: {proc.stderr[-500:]}")
    except Exception as exc:  # noqa: BLE001
        suite.add("SAST-01", "Semgrep sobre backend y frontend", False, f"{type(exc).__name__}: {exc}")


def _trivy(suite: SuiteResult, out: Path) -> None:
    trivy = _find_trivy()
    target = out / "trivy.json"
    if not trivy:
        suite.skip("SAST-02", "Trivy (dependencias, secretos y misconfiguraciones)", "trivy no está instalado")
        return
    cmd = [
        trivy,
        "fs",
        "--scanners",
        "vuln,secret,misconfig",
        "--format",
        "json",
        "--output",
        str(target),
        "--skip-dirs",
        "frontend/node_modules",
        "--skip-dirs",
        "backend/target",
        "--skip-dirs",
        ".git",
        "--skip-dirs",
        "qa/resultados",
        "--quiet",
        ".",
    ]
    timer = Timer()
    try:
        _run(cmd, timeout=900)
        data = _json_load(target) or {}
        vulns = 0
        secrets = 0
        misconfigs = 0
        for result in data.get("Results", []):
            vulns += len(result.get("Vulnerabilities") or [])
            secrets += len(result.get("Secrets") or [])
            misconfigs += len(result.get("Misconfigurations") or [])
        detalle = (
            f"{vulns} vulnerabilidades, {secrets} secretos, "
            f"{misconfigs} misconfiguración{'es' if misconfigs != 1 else ''}"
        )
        suite.add("SAST-02", "Trivy sobre el repositorio", True, detalle, str(target), timer.ms)
    except Exception as exc:  # noqa: BLE001
        suite.add("SAST-02", "Trivy sobre el repositorio", False, f"{type(exc).__name__}: {exc}")


def _npm_audit(suite: SuiteResult, out: Path) -> None:
    npm = shutil.which("npm")
    target = out / "npm-audit.json"
    if not npm:
        suite.skip("SAST-03", "npm audit del frontend", "npm no está instalado")
        return
    timer = Timer()
    try:
        proc = _run([npm, "audit", "--json", "--prefix", "frontend"], timeout=300)
        target.write_text(proc.stdout or "{}", encoding="utf-8")
        data = json.loads(proc.stdout or "{}")
        meta = data.get("metadata", {}).get("vulnerabilities", {})
        total = sum(int(meta.get(k, 0)) for k in ("info", "low", "moderate", "high", "critical"))
        detail = (
            f"{total} vulnerabilidades: "
            f"critical={meta.get('critical', 0)}, high={meta.get('high', 0)}, "
            f"moderate={meta.get('moderate', 0)}, low={meta.get('low', 0)}"
        )
        suite.add("SAST-03", "npm audit del frontend", True, detail, str(target), timer.ms)
    except Exception as exc:  # noqa: BLE001
        suite.add("SAST-03", "npm audit del frontend", False, f"{type(exc).__name__}: {exc}")


def _detect_secrets(suite: SuiteResult, out: Path) -> None:
    target = out / "detect-secrets.json"
    timer = Timer()
    try:
        proc = _run(
            [
                sys.executable,
                "-m",
                "detect_secrets",
                "scan",
                "--all-files",
                "--exclude-files",
                r".*(node_modules|target|\.git|qa.resultados|\.env).*",
            ],
            timeout=300,
        )
        target.write_text(proc.stdout or "{}", encoding="utf-8")
        data = json.loads(proc.stdout or "{}")
        findings = data.get("results", {})
        total = sum(len(v) for v in findings.values())
        detail = f"{total} posibles secretos en {len(findings)} archivos"
        suite.add("SAST-04", "detect-secrets sobre el repositorio", True, detail, str(target), timer.ms)
    except Exception as exc:  # noqa: BLE001
        suite.add("SAST-04", "detect-secrets sobre el repositorio", False, f"{type(exc).__name__}: {exc}")


def ejecutar() -> SuiteResult:
    OUT.mkdir(parents=True, exist_ok=True)
    suite = SuiteResult("sast", "SAST", str(ROOT))
    _semgrep(suite, OUT)
    _trivy(suite, OUT)
    _npm_audit(suite, OUT)
    _detect_secrets(suite, OUT)
    return suite.finish()


def main() -> int:
    suite = ejecutar()
    suite.write_json(OUT / "sast.json")
    summary = suite.summary
    print(f"SAST: {summary['passed']}/{summary['total']} PASS, {summary['failed']} FAIL")
    for case in suite.cases:
        print(f"  {case.id} {case.status}: {case.detail}")
    return 0 if summary["failed"] == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
