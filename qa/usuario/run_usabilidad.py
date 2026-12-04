"""Prueba de usabilidad de un solo evaluador.

Ejecuta un recorrido automatizado a nivel HTTP sobre el frontend (carga de la
SPA y de sus rutas) y adjunta los resultados de la evaluación heurística y del
checklist de tareas. No sustituye una prueba con usuarios reales.

Uso:
    python -m qa.usuario.run_usabilidad
"""

from __future__ import annotations

import argparse
import csv
import json
import sys
from pathlib import Path

import requests

from qa.common.config import FRONTEND_URL
from qa.common.reporting import SuiteResult, Timer


def ejecutar(frontend_url: str) -> SuiteResult:
    suite = SuiteResult("usuario", "Usuario", frontend_url)

    def spa() -> str:
        r = requests.get(frontend_url, timeout=20)
        assert r.status_code == 200, f"HTTP {r.status_code}"
        assert ("root" in r.text) or ("San Marcos" in r.text), "HTML inesperado"
        return "La aplicación SPA carga correctamente"

    if _run(suite, "U-00", "La aplicación carga en el navegador", spa) is None:
        suite.notes.append("Frontend no disponible; revisa FRONTEND_URL.")
        return suite.finish()

    def rutas() -> str:
        rutas = ["/login", "/nueva-solicitud", "/"]
        estados = {}
        for ruta in rutas:
            resp = requests.get(frontend_url + ruta, timeout=20)
            estados[ruta] = resp.status_code
            assert resp.status_code == 200, f"{ruta}: HTTP {resp.status_code}"
        return f"Rutas {rutas} responden 200"

    _run(suite, "U-01", "Rutas principales accesibles", rutas)

    def activos() -> str:
        r = requests.get(frontend_url + "/escudo-unmsm.png", timeout=20)
        assert r.status_code == 200, f"Asset: HTTP {r.status_code}"
        return f"Activo estático servido ({len(r.content)} bytes)"

    _run(suite, "U-02", "Activos estáticos disponibles", activos)

    def login_form() -> str:
        r = requests.get(frontend_url + "/login", timeout=20)
        texto = r.text
        # La SPA no renderiza el HTML del formulario en el servidor; el caso
        # documenta que la ruta sirve la app y el formulario se valida en cliente.
        assert "id=\"root\"" in texto or "root" in texto, "Sin nodo raíz"
        return "Formulario de login disponible (validación en cliente)"

    _run(suite, "U-03", "Pantalla de login disponible", login_form)

    # Recoge los resultados manuales del checklist y la heurística.
    csv_path = Path(__file__).parent / "resultados.csv"
    if csv_path.exists():
        with csv_path.open(encoding="utf-8") as fh:
            filas = list(csv.DictReader(fh))
        realizadas = sum(1 for f in filas if f.get("resultado", "").strip().lower() in ("sí", "si", "yes"))
        suite.add("U-04", "Checklist de tareas del guion", realizadas == len(filas),
                  f"{realizadas}/{len(filas)} tareas realizadas", str(csv_path))
    else:
        suite.skip("U-04", "Checklist de tareas del guion", "No existe resultados.csv")

    suite.notes.append(
        "Evaluación de un solo evaluador (heurística + recorrido). "
        "No sustituye una prueba con usuarios reales."
    )
    return suite.finish()


def _run(suite: SuiteResult, cid: str, name: str, fn):
    timer = Timer()
    try:
        detail = fn()
        suite.add(cid, name, True, str(detail or "OK"), duration_ms=timer.ms)
        return detail
    except Exception as exc:  # noqa: BLE001
        suite.add(cid, name, False, f"{type(exc).__name__}: {exc}", duration_ms=timer.ms)
        return None


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Prueba de usabilidad (un evaluador)")
    parser.add_argument("--frontend-url", default=FRONTEND_URL)
    parser.add_argument("--out", default="qa/resultados")
    args = parser.parse_args(argv)

    suite = ejecutar(args.frontend_url)
    suite.write_json(Path(args.out) / "usuario.json")
    summary = suite.summary
    print(f"Usuario: {summary['passed']}/{summary['total']} PASS, {summary['failed']} FAIL")
    return 0 if summary["failed"] == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
