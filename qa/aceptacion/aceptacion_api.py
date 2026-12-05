"""Pruebas de aceptación técnica derivadas de las HU/RF del proyecto.

No sustituyen la firma del product owner: ejecutan los criterios observables
del sistema y dejan la evidencia para que el equipo valide la aceptación.

Uso:
    python -m qa.aceptacion.aceptacion_api
    BASE_URL=https://mi-dominio python -m qa.aceptacion.aceptacion_api
"""

from __future__ import annotations

import argparse
import re
import sys
from datetime import date, datetime, timedelta
from pathlib import Path

from qa.common.api_client import ApiClient, tiny_png
from qa.common.config import BASE_URL, CATEGORIA, PRIORIDAD, TECNICO_ASIGNADO, USERS
from qa.common.reporting import SuiteResult, Timer


def _run(suite: SuiteResult, cid: str, name: str, fn, *args, **kwargs):
    timer = Timer()
    try:
        detail = fn(*args, **kwargs)
        suite.add(cid, name, True, str(detail or "OK"), duration_ms=timer.ms)
        return detail
    except Exception as exc:  # noqa: BLE001
        suite.add(cid, name, False, f"{type(exc).__name__}: {exc}", duration_ms=timer.ms)
        return None


def ejecutar(base_url: str) -> SuiteResult:
    suite = SuiteResult("aceptacion", "Aceptación", base_url)
    state: dict[str, object] = {}

    def salud() -> str:
        data = ApiClient(base_url).health()
        assert data.get("status") == "UP", data
        return "API disponible"

    if _run(suite, "A-00", "Entorno de aceptación disponible", salud) is None:
        return suite.finish()

    def login_valido() -> str:
        for role in ("estudiante", "estudiante2", "tecnico", "supervisor", "admin"):
            creds = USERS[role]
            client = ApiClient(base_url)
            data = client.login(creds["correo"], creds["password"])
            assert data["usuario"]["rol"], data
            state[role] = client
        return "Credenciales válidas para los cinco usuarios de prueba"

    _run(suite, "A-01", "HU-01 · Inicio de sesión con credenciales válidas", login_valido)

    estudiante: ApiClient = state.get("estudiante")  # type: ignore[assignment]
    if estudiante is None:
        return suite.finish()

    def login_invalido() -> str:
        client = ApiClient(base_url)
        r1 = client.post_json("/api/auth/login", {"correo": "nadie@unmsm.edu.pe", "password": "x"})
        assert r1.status_code == 401, f"Credenciales inválidas: HTTP {r1.status_code}"
        r2 = client.post_json(
            "/api/auth/login",
            {"correo": "jorge.vega@unmsm.edu.pe", "password": USERS["estudiante"]["password"]},
        )
        assert r2.status_code == 403, f"Cuenta inactiva: HTTP {r2.status_code}"
        return "401 para credenciales inválidas y 403 para cuenta inactiva"

    _run(suite, "A-02", "HU-01 · Credenciales inválidas y cuenta inactiva", login_invalido)

    def jwt() -> str:
        assert estudiante.me()["correo"] == USERS["estudiante"]["correo"]
        anonimo = ApiClient(base_url)
        assert anonimo.get("/api/auth/me").status_code == 401
        return "JWT válido identifica al usuario; sin token responde 401"

    _run(suite, "A-03", "HU-02 · Autenticación JWT obligatoria", jwt)

    def catalogos() -> str:
        categorias = estudiante.json("GET", "/api/catalogos/categorias", expected={200})
        prioridades = estudiante.json("GET", "/api/catalogos/prioridades", expected={200})
        categoria = next(c for c in categorias if c["nombre"] == CATEGORIA)
        prioridad = next(p for p in prioridades if p["nombre"] == PRIORIDAD)
        state["categoria"] = categoria
        state["prioridad"] = prioridad
        return f"Categoría {categoria['nombre']} y prioridad {prioridad['nombre']} disponibles"

    _run(suite, "A-04", "HU-04 · Catálogos disponibles para registrar", catalogos)

    def registrar() -> str:
        payload = {
            "categoriaId": state["categoria"]["id"],
            "prioridadId": state["prioridad"]["id"],
            "asunto": f"Aceptación {datetime.now().strftime('%Y%m%d-%H%M%S')}",
            "descripcion": "Solicitud de aceptación con descripción válida y evidencia adjunta.",
            "pabellon": "Pabellón de aceptación",
            "nivel": "2",
            "ambiente": "Aula 201",
        }
        response = estudiante.post_multipart(
            "/api/solicitudes",
            payload,
            evidencias=[("aceptacion.png", tiny_png(), "image/png")],
            expected={201},
        )
        data = response.json()
        assert re.fullmatch(r"SOL-\d{4}-\d{4,}", data["codigo"]), data["codigo"]
        assert data["estado"] == "Pendiente", data
        state["codigo"] = data["codigo"]
        state["solicitud"] = data
        return f"{data['codigo']} registrada en estado Pendiente"

    _run(suite, "A-05", "HU-04 · Registro de solicitud con datos válidos", registrar)

    codigo = state.get("codigo")
    if not codigo:
        return suite.finish()

    def evidencia() -> str:
        detalle = estudiante.json("GET", f"/api/solicitudes/{codigo}", expected={200})
        assert detalle["evidencias"], "Sin evidencias"
        ev = detalle["evidencias"][0]
        r = estudiante.get(f"/api/solicitudes/{codigo}/evidencias/{ev['id']}", expected={200})
        assert r.content, "Evidencia vacía"
        state["evidencia_id"] = ev["id"]
        return f"Evidencia {ev['nombre']} descargada ({len(r.content)} bytes)"

    _run(suite, "A-06", "HU-05 · Adjuntar y descargar evidencias", evidencia)

    def acceso() -> str:
        otro: ApiClient = state["estudiante2"]  # type: ignore[assignment]
        assert otro.get(f"/api/solicitudes/{codigo}").status_code in (403, 404)
        assert otro.get(
            f"/api/solicitudes/{codigo}/evidencias/{state['evidencia_id']}"
        ).status_code in (403, 404)
        return "El segundo estudiante no accede al detalle ni a la evidencia"

    _run(suite, "A-07", "HU-08 · Control de acceso por propietario", acceso)

    def asignar() -> str:
        supervisor: ApiClient = state["supervisor"]  # type: ignore[assignment]
        supervisor.post_json(
            f"/api/solicitudes/{codigo}/estado",
            {"estado": "En revisión", "nota": "Aceptación: revisión."},
            expected={200},
        )
        tecnicos = supervisor.json("GET", f"/api/solicitudes/{codigo}/tecnicos", expected={200})
        tecnico = next(t for t in tecnicos if t["nombres"] == TECNICO_ASIGNADO)
        state["tecnico_id"] = tecnico["id"]
        data = supervisor.post_json(
            f"/api/solicitudes/{codigo}/estado",
            {"estado": "Asignado", "tecnicoId": tecnico["id"], "nota": "Aceptación: asignación."},
            expected={200},
        ).json()
        assert data["estado"] == "Asignado" and data["tecnico"] == TECNICO_ASIGNADO, data
        return f"Asignada a {TECNICO_ASIGNADO}"

    _run(suite, "A-08", "HU-09/HU-10 · Supervisor revisa y asigna", asignar)

    def atender() -> str:
        tecnico: ApiClient = state["tecnico"]  # type: ignore[assignment]
        assert any(
            s["codigo"] == codigo
            for s in tecnico.json("GET", "/api/solicitudes/asignadas", expected={200})
        )
        tecnico.post_json(
            f"/api/solicitudes/{codigo}/estado", {"estado": "En proceso"}, expected={200}
        )
        data = tecnico.post_json(
            f"/api/solicitudes/{codigo}/estado",
            {"estado": "Resuelto", "nota": "Aceptación: trabajo terminado."},
            expected={200},
        ).json()
        assert data["estado"] == "Resuelto", data
        return "Técnico inicia y resuelve la solicitud"

    _run(suite, "A-09", "HU-11/HU-12 · Técnico atiende y resuelve", atender)

    def cerrar() -> str:
        data = estudiante.post_json(
            f"/api/solicitudes/{codigo}/estado", {"estado": "Cerrado"}, expected={200}
        ).json()
        assert data["estado"] == "Cerrado", data
        assert len(data["historial"]) >= 5, data["historial"]
        return f"Estudiante cierra; {len(data['historial'])} movimientos en historial"

    _run(suite, "A-10", "HU-13 · Estudiante cierra la solicitud", cerrar)

    def sla() -> str:
        solicitud = state["solicitud"]
        creada = datetime.fromisoformat(solicitud["fechaCreacion"])
        vence = datetime.fromisoformat(solicitud["fechaVencimiento"])
        assert vence > creada
        assert state["prioridad"]["slaDias"] > 0
        return f"Vencimiento {vence.date()} calculado desde {creada.date()}"

    _run(suite, "A-11", "HU-16/RF-28 · Plazo SLA calculado", sla)

    def alertas() -> str:
        admin: ApiClient = state["admin"]  # type: ignore[assignment]
        evaluacion = admin.post("/api/admin/sla/evaluar", expected={200}).json()
        consolidado = admin.post("/api/admin/sla/consolidado", expected={200}).json()
        assert evaluacion is not None and consolidado is not None
        return f"Evaluación SLA y consolidado ejecutados ({evaluacion}, {consolidado})"

    _run(suite, "A-12", "HU-21 · Alertas y consolidado de SLA", alertas)

    def reportes() -> str:
        admin: ApiClient = state["admin"]  # type: ignore[assignment]
        hoy = date.today()
        desde = (hoy - timedelta(days=30)).isoformat()
        hasta = hoy.isoformat()
        reporte = admin.json(
            "GET", f"/api/reportes/solicitudes?desde={desde}&hasta={hasta}", expected={200}
        )
        assert "resumen" in reporte and "filas" in reporte, reporte
        csv = admin.get(f"/api/reportes/solicitudes/csv?desde={desde}&hasta={hasta}", expected={200})
        assert "text/csv" in csv.headers.get("Content-Type", "")
        return f"Reporte JSON con {reporte['resumen']['total']} solicitudes y CSV exportado"

    _run(suite, "A-13", "HU-23/HU-24 · Reportes y exportación CSV", reportes)

    def dashboard() -> str:
        for role in ("estudiante", "tecnico", "supervisor", "admin"):
            client: ApiClient = state[role]  # type: ignore[assignment]
            data = client.json("GET", "/api/dashboard", expected={200})
            assert "total" in data and "porEstado" in data, data
        return "Dashboard disponible para los cuatro roles"

    _run(suite, "A-14", "RF-39/RF-40 · Dashboard por rol", dashboard)

    def autorizacion() -> str:
        assert estudiante.get("/api/solicitudes/todas").status_code == 403
        assert estudiante.get("/api/solicitudes/area").status_code == 403
        assert estudiante.get("/api/solicitudes/asignadas").status_code == 403
        return "Matriz de roles aplicada en endpoints restringidos"

    _run(suite, "A-15", "RNF-14 · Autorización por rol", autorizacion)

    def admin_crud() -> str:
        admin: ApiClient = state["admin"]  # type: ignore[assignment]
        areas = admin.json("GET", "/api/admin/areas", expected={200})
        assert areas, "Sin áreas"
        nombre = f"QA aceptación {datetime.now().strftime('%H%M%S')}"
        creada = admin.post_json(
            "/api/admin/categorias",
            {"nombre": nombre, "areaId": areas[0]["id"], "activo": True},
            expected={201},
        ).json()
        assert creada["nombre"] == nombre
        admin.put_json(
            f"/api/admin/categorias/{creada['id']}",
            {"nombre": nombre + " (actualizada)", "areaId": areas[0]["id"], "activo": True},
            expected={200},
        )
        admin.delete(f"/api/admin/categorias/{creada['id']}", expected={204})
        assert admin.get(f"/api/admin/categorias/{creada['id']}").status_code == 404
        return f"CRUD de categoría {nombre} verificado"

    _run(suite, "A-16", "Módulo administración · CRUD de catálogos", admin_crud)

    def dashboard_rf() -> str:
        admin: ApiClient = state["admin"]  # type: ignore[assignment]
        data = admin.json("GET", "/api/dashboard", expected={200})
        assert all(k in data for k in ("pendientes", "enProceso", "resueltas", "porCategoria")), data
        assert "porcentajeResolucion" in data, data
        return f"Indicadores RF-39/40 presentes (total={data['total']}, resueltas={data['resueltas']})"

    _run(suite, "A-17", "RF-39/RF-40 · Dashboard con indicadores completos", dashboard_rf)

    return suite.finish()


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Pruebas de aceptación técnica")
    parser.add_argument("--base-url", default=BASE_URL)
    parser.add_argument("--out", default="qa/resultados")
    args = parser.parse_args(argv)

    out_dir = Path(args.out)
    suite = ejecutar(args.base_url)
    path = out_dir / "aceptacion.json"
    suite.write_json(path)
    summary = suite.summary
    print(f"Aceptación: {summary['passed']}/{summary['total']} PASS, {summary['failed']} FAIL")
    print(f"Resultado: {path}")
    return 0 if summary["failed"] == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
