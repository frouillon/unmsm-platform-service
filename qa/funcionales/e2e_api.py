"""Pruebas funcionales end-to-end por API.

Cubre el flujo completo: login, catálogos, registro con evidencia, consulta,
asignación, atención, comentario, cierre, dashboard, reportes y notificaciones.

Uso:
    python -m qa.funcionales.e2e_api
    BASE_URL=https://mi-dominio python -m qa.funcionales.e2e_api
"""

from __future__ import annotations

import argparse
import json
import sys
from datetime import date, datetime, timedelta
from pathlib import Path

from qa.common.api_client import ApiClient, ApiError, tiny_png
from qa.common.config import (
    BASE_URL,
    CATEGORIA,
    FRONTEND_URL,
    PRIORIDAD,
    TECNICO_ASIGNADO,
    USERS,
)
from qa.common.reporting import SuiteResult, Timer


def _unique(prefix: str) -> str:
    return f"{prefix} {datetime.now().strftime('%Y%m%d-%H%M%S')}"


def _run_case(suite: SuiteResult, case_id: str, name: str, fn, *args, **kwargs) -> object:
    timer = Timer()
    try:
        detail = fn(*args, **kwargs)
        suite.add(case_id, name, True, str(detail or "OK"), duration_ms=timer.ms)
        return detail
    except Exception as exc:  # noqa: BLE001
        suite.add(case_id, name, False, f"{type(exc).__name__}: {exc}", duration_ms=timer.ms)
        return None


def ejecutar(base_url: str, out_dir: Path) -> SuiteResult:
    suite = SuiteResult("funcionales", "Funcionales", base_url)
    state: dict[str, object] = {}

    # ---------------------------------------------------------------- salud
    def health() -> str:
        client = ApiClient(base_url)
        data = client.health()
        assert data.get("status") == "UP", data
        return "Actuator /health responde UP"

    if _run_case(suite, "F-00", "La API está disponible", health) is None:
        suite.notes.append(
            "No se pudo contactar la API. Verifica BASE_URL y que el backend esté encendido."
        )
        return suite.finish()

    # --------------------------------------------------------------- login
    def login_roles() -> str:
        ok = 0
        for role in ("estudiante", "estudiante2", "tecnico", "supervisor", "admin"):
            creds = USERS[role]
            client = ApiClient(base_url)
            data = client.login(creds["correo"], creds["password"])
            assert data.get("token"), f"{role}: sin token"
            assert data["usuario"]["rol"], f"{role}: sin rol"
            state[role] = client
            state[f"{role}_data"] = data
            ok += 1
        return f"{ok}/5 sesiones autenticadas (4 roles + segundo estudiante)"

    _run_case(suite, "F-01", "Login de estudiante, técnico, supervisor y administrador", login_roles)

    estudiante: ApiClient = state.get("estudiante")  # type: ignore[assignment]
    if estudiante is None:
        suite.notes.append("Sin login de estudiante no se pueden ejecutar los casos de negocio.")
        return suite.finish()

    def me() -> str:
        data = estudiante.me()
        assert data["correo"] == USERS["estudiante"]["correo"], data
        return f"Usuario autenticado: {data['nombres']} ({data['rol']})"

    _run_case(suite, "F-02", "El token identifica al usuario correcto", me)

    # ------------------------------------------------------------- catálogos
    def catalogos() -> str:
        categorias = estudiante.json("GET", "/api/catalogos/categorias", expected={200})
        prioridades = estudiante.json("GET", "/api/catalogos/prioridades", expected={200})
        assert categorias, "Sin categorías"
        assert prioridades, "Sin prioridades"
        categoria = next((c for c in categorias if c["nombre"] == CATEGORIA), None)
        prioridad = next((p for p in prioridades if p["nombre"] == PRIORIDAD), None)
        assert categoria, f"No existe la categoría {CATEGORIA!r}"
        assert prioridad, f"No existe la prioridad {PRIORIDAD!r}"
        state["categoria"] = categoria
        state["prioridad"] = prioridad
        return f"{len(categorias)} categorías y {len(prioridades)} prioridades; uso {CATEGORIA}/{PRIORIDAD}"

    _run_case(suite, "F-03", "Catálogos de categorías y prioridades disponibles", catalogos)

    # -------------------------------------------------------------- registro
    def registrar() -> str:
        categoria = state["categoria"]
        prioridad = state["prioridad"]
        asunto = _unique("QA solicitud funcional")
        payload = {
            "categoriaId": categoria["id"],
            "prioridadId": prioridad["id"],
            "asunto": asunto,
            "descripcion": "Solicitud creada por la suite automatizada de pruebas funcionales. "
            "Verifica el flujo completo de atención.",
            "pabellon": "Pabellón de prueba",
            "nivel": "1",
            "ambiente": "Laboratorio QA",
        }
        response = estudiante.post_multipart(
            "/api/solicitudes",
            payload,
            evidencias=[("evidencia-qa.png", tiny_png(), "image/png")],
            expected={201},
        )
        data = response.json()
        assert data["estado"] == "Pendiente", data
        assert data["evidencias"] == 1, data
        assert data["fechaVencimiento"], data
        state["codigo"] = data["codigo"]
        state["solicitud"] = data
        return f"{data['codigo']} creada con 1 evidencia y vencimiento {data['fechaVencimiento']}"

    _run_case(suite, "F-04", "Estudiante registra solicitud con evidencia", registrar)

    codigo = state.get("codigo")
    if not codigo:
        suite.notes.append("Sin solicitud creada no se pueden ejecutar los casos de flujo.")
        return suite.finish()

    def mias() -> str:
        data = estudiante.json("GET", "/api/solicitudes/mias", expected={200})
        assert any(s["codigo"] == codigo for s in data), "La solicitud no aparece en /mias"
        return f"{len(data)} solicitudes propias; {codigo} presente"

    _run_case(suite, "F-05", "El estudiante ve su solicitud en el listado", mias)

    def acceso_ajeno() -> str:
        otro: ApiClient = state["estudiante2"]  # type: ignore[assignment]
        response = otro.get(f"/api/solicitudes/{codigo}")
        assert response.status_code in (403, 404), f"HTTP {response.status_code}"
        return f"Otro estudiante recibe HTTP {response.status_code}"

    _run_case(suite, "F-06", "Otro estudiante no puede ver una solicitud ajena", acceso_ajeno)

    def evidencia() -> str:
        detalle = estudiante.json("GET", f"/api/solicitudes/{codigo}", expected={200})
        evidencias = detalle.get("evidencias") or []
        assert evidencias, "La solicitud no tiene evidencias"
        evidencia_id = evidencias[0]["id"]
        propia = estudiante.get(
            f"/api/solicitudes/{codigo}/evidencias/{evidencia_id}", expected={200}
        )
        assert propia.content, "La descarga vino vacía"
        otro: ApiClient = state["estudiante2"]  # type: ignore[assignment]
        ajena = otro.get(f"/api/solicitudes/{codigo}/evidencias/{evidencia_id}")
        assert ajena.status_code in (403, 404), f"Otro estudiante obtuvo HTTP {ajena.status_code}"
        state["evidencia_id"] = evidencia_id
        return f"Evidencia {evidencia_id} descargada por el dueño; ajena rechazada ({ajena.status_code})"

    _run_case(suite, "F-07", "Descarga de evidencia con control de acceso", evidencia)

    # ------------------------------------------------------- supervisor/técnico
    def area_supervisor() -> str:
        supervisor: ApiClient = state["supervisor"]  # type: ignore[assignment]
        data = supervisor.json("GET", "/api/solicitudes/area", expected={200})
        assert any(s["codigo"] == codigo for s in data), "La solicitud no está en el área del supervisor"
        tecnicos = supervisor.json("GET", f"/api/solicitudes/{codigo}/tecnicos", expected={200})
        assert tecnicos, "Sin técnicos candidatos"
        tecnico = next((t for t in tecnicos if t["nombres"] == TECNICO_ASIGNADO), None)
        assert tecnico, f"No se encontró al técnico {TECNICO_ASIGNADO!r}"
        state["tecnico_id"] = tecnico["id"]
        return f"Solicitud visible para el supervisor; técnico candidato {tecnico['nombres']} ({tecnico['id']})"

    _run_case(suite, "F-08", "Supervisor ve la solicitud de su área y los técnicos candidatos", area_supervisor)

    def flujo_supervisor() -> str:
        supervisor: ApiClient = state["supervisor"]  # type: ignore[assignment]
        supervisor.post_json(
            f"/api/solicitudes/{codigo}/estado",
            {"estado": "En revisión", "nota": "Revisión inicial de la solicitud."},
            expected={200},
        )
        response = supervisor.post_json(
            f"/api/solicitudes/{codigo}/estado",
            {"estado": "Asignado", "tecnicoId": state["tecnico_id"], "nota": "Asignada al técnico."},
            expected={200},
        )
        data = response.json()
        assert data["estado"] == "Asignado", data
        assert data["tecnico"] == TECNICO_ASIGNADO, data
        return f"{codigo} pasó a {data['estado']} con {data['tecnico']}"

    _run_case(suite, "F-09", "Supervisor avanza Pendiente → En revisión → Asignado", flujo_supervisor)

    def asignadas_tecnico() -> str:
        tecnico: ApiClient = state["tecnico"]  # type: ignore[assignment]
        data = tecnico.json("GET", "/api/solicitudes/asignadas", expected={200})
        assert any(s["codigo"] == codigo for s in data), "La solicitud no aparece en /asignadas"
        return f"{len(data)} solicitudes asignadas; {codigo} presente"

    _run_case(suite, "F-10", "El técnico ve la solicitud asignada", asignadas_tecnico)

    def flujo_tecnico() -> str:
        tecnico: ApiClient = state["tecnico"]  # type: ignore[assignment]
        tecnico.post_json(
            f"/api/solicitudes/{codigo}/estado",
            {"estado": "En proceso", "nota": "Atención iniciada."},
            expected={200},
        )
        response = tecnico.post_json(
            f"/api/solicitudes/{codigo}/estado",
            {"estado": "Resuelto", "nota": "Se revisó y se dejó operativo el ambiente."},
            expected={200},
        )
        data = response.json()
        assert data["estado"] == "Resuelto", data
        return f"{codigo} pasó a {data['estado']}"

    _run_case(suite, "F-11", "Técnico avanza Asignado → En proceso → Resuelto", flujo_tecnico)

    def comentario() -> str:
        response = estudiante.post_json(
            f"/api/solicitudes/{codigo}/comentarios",
            {"contenido": "Gracias, la atención fue rápida."},
            expected={200},
        )
        data = response.json()
        assert any("Gracias" in c["contenido"] for c in data.get("comentarios", [])), data
        return "Comentario del estudiante registrado"

    _run_case(suite, "F-12", "El estudiante comenta una solicitud resuelta", comentario)

    def cerrar() -> str:
        response = estudiante.post_json(
            f"/api/solicitudes/{codigo}/estado",
            {"estado": "Cerrado", "nota": "Conforme."},
            expected={200},
        )
        data = response.json()
        assert data["estado"] == "Cerrado", data
        return f"{codigo} cerrada por el estudiante"

    _run_case(suite, "F-13", "El estudiante cierra la solicitud resuelta", cerrar)

    def historial() -> str:
        admin: ApiClient = state["admin"]  # type: ignore[assignment]
        data = admin.json("GET", f"/api/solicitudes/{codigo}", expected={200})
        historial = data.get("historial") or []
        assert len(historial) >= 5, f"Historial inesperadamente corto: {len(historial)}"
        assert historial[-1]["estadoDestino"] == "Cerrado", historial[-1]
        return f"{len(historial)} movimientos; último estado {historial[-1]['estadoDestino']}"

    _run_case(suite, "F-14", "El historial conserva la trazabilidad completa", historial)

    def dashboard() -> str:
        detalles = []
        for role in ("estudiante", "tecnico", "supervisor", "admin"):
            client: ApiClient = state[role]  # type: ignore[assignment]
            data = client.json("GET", "/api/dashboard", expected={200})
            assert "total" in data and "porEstado" in data, data
            detalles.append(f"{role}={data['total']}")
        return "Indicadores disponibles: " + ", ".join(detalles)

    _run_case(suite, "F-15", "Dashboard disponible para los cuatro roles", dashboard)

    def reportes() -> str:
        admin: ApiClient = state["admin"]  # type: ignore[assignment]
        supervisor: ApiClient = state["supervisor"]  # type: ignore[assignment]
        admin.json("GET", "/api/reportes/solicitudes", expected={200})
        csv_admin = admin.get("/api/reportes/solicitudes/csv", expected={200})
        assert "text/csv" in csv_admin.headers.get("Content-Type", ""), csv_admin.headers
        supervisor.json("GET", "/api/reportes/solicitudes", expected={200})
        areas = admin.json("GET", "/api/reportes/areas", expected={200})
        assert areas, "Sin áreas para el reporte"
        return f"JSON y CSV disponibles; {len(areas)} áreas"

    _run_case(suite, "F-16", "Reportes y exportación CSV para supervisor y administrador", reportes)

    def notificaciones() -> str:
        data = estudiante.json("GET", "/api/notificaciones", expected={200})
        conteo = estudiante.json("GET", "/api/notificaciones/no-leidas", expected={200})
        assert "cantidad" in conteo, conteo
        estudiante.post("/api/notificaciones/leer-todas", expected={200})
        return f"{len(data)} notificaciones; {conteo['cantidad']} no leídas antes de marcar"

    _run_case(suite, "F-17", "Notificaciones in-app y marcado como leídas", notificaciones)

    # ----------------------------------------------------------- validaciones
    def validaciones() -> str:
        base = {
            "categoriaId": state["categoria"]["id"],
            "prioridadId": state["prioridad"]["id"],
            "asunto": "Validación",
            "descripcion": "Descripción suficientemente larga para pasar la validación.",
        }
        sin_categoria = dict(base)
        sin_categoria.pop("categoriaId")
        r1 = estudiante.post_multipart("/api/solicitudes", sin_categoria)
        assert r1.status_code == 400, f"Sin categoría: HTTP {r1.status_code}"
        corta = dict(base, descripcion="corta")
        r2 = estudiante.post_multipart("/api/solicitudes", corta)
        assert r2.status_code == 400, f"Descripción corta: HTTP {r2.status_code}"
        inexistente = dict(base, categoriaId=999999)
        r3 = estudiante.post_multipart("/api/solicitudes", inexistente)
        assert r3.status_code in (400, 404), f"Categoría inexistente: HTTP {r3.status_code}"
        return f"400/404 esperados: {r1.status_code}, {r2.status_code}, {r3.status_code}"

    _run_case(suite, "F-18", "Validación de datos incompletos o inexistentes", validaciones)

    def autorizacion() -> str:
        anonimo = ApiClient(base_url)
        assert anonimo.get("/api/solicitudes/mias").status_code == 401, "Sin token debería ser 401"
        assert estudiante.get("/api/solicitudes/todas").status_code == 403, "Estudiante en /todas"
        assert estudiante.get("/api/solicitudes/area").status_code == 403, "Estudiante en /area"
        assert estudiante.get("/api/solicitudes/asignadas").status_code == 403, "Estudiante en /asignadas"
        return "401 sin token y 403 por rol incorrecto"

    _run_case(suite, "F-19", "Autenticación y autorización por rol", autorizacion)

    def sla() -> str:
        solicitud = state["solicitud"]
        creada = datetime.fromisoformat(solicitud["fechaCreacion"])
        vence = datetime.fromisoformat(solicitud["fechaVencimiento"])
        assert vence > creada, f"Vencimiento {vence} no posterior a creación {creada}"
        prioridad = state["prioridad"]
        assert prioridad["slaDias"] > 0, prioridad
        return f"SLA {prioridad['slaDias']} días; vence {vence.date()}"

    _run_case(suite, "F-20", "El SLA se calcula y queda registrado", sla)

    def comentario_cerrada() -> str:
        response = estudiante.post_json(
            f"/api/solicitudes/{codigo}/comentarios",
            {"contenido": "Comentario posterior al cierre."},
        )
        assert response.status_code == 409, f"HTTP {response.status_code}"
        return "Comentario en solicitud cerrada rechazado con 409"

    _run_case(suite, "F-21", "No se comenta una solicitud cerrada", comentario_cerrada)

    def filtros_fecha() -> str:
        admin: ApiClient = state["admin"]  # type: ignore[assignment]
        hoy = date.today()
        desde = (hoy - timedelta(days=30)).isoformat()
        hasta = hoy.isoformat()
        data = admin.json(
            "GET", f"/api/reportes/solicitudes?desde={desde}&hasta={hasta}", expected={200}
        )
        assert "resumen" in data and "total" in data["resumen"], data
        invalido = admin.get("/api/reportes/solicitudes?desde=no-es-fecha")
        assert invalido.status_code == 400, f"Fecha inválida: HTTP {invalido.status_code}"
        return f"Filtro {desde}..{hasta} OK; fecha inválida 400"

    _run_case(suite, "F-22", "Filtro de reportes por rango de fechas", filtros_fecha)

    def admin_crud_categorias() -> str:
        admin: ApiClient = state["admin"]  # type: ignore[assignment]
        areas = admin.json("GET", "/api/admin/areas", expected={200})
        assert areas, "Sin áreas para crear una categoría"
        area_id = areas[0]["id"]

        nombre = _unique("QA categoría")
        creada = admin.post_json(
            "/api/admin/categorias",
            {"nombre": nombre, "areaId": area_id, "activo": True},
            expected={201},
        ).json()
        categoria_id = creada["id"]
        assert creada["nombre"] == nombre, creada

        actualizada = admin.put_json(
            f"/api/admin/categorias/{categoria_id}",
            {"nombre": nombre + " (editada)", "areaId": area_id, "activo": True},
            expected={200},
        ).json()
        assert "editada" in actualizada["nombre"], actualizada

        admin.delete(f"/api/admin/categorias/{categoria_id}", expected={204})
        assert admin.get(f"/api/admin/categorias/{categoria_id}").status_code == 404
        return f"Categoría {nombre} creada, actualizada y eliminada"

    _run_case(suite, "F-24", "Administrador: CRUD de categorías", admin_crud_categorias)

    def dashboard_indicadores() -> str:
        admin: ApiClient = state["admin"]  # type: ignore[assignment]
        data = admin.json("GET", "/api/dashboard", expected={200})
        for campo in ("total", "pendientes", "enProceso", "resueltas", "vencidas", "porCategoria"):
            assert campo in data, f"Falta el indicador {campo}"
        assert "porcentajeResolucion" in data, data
        return (
            f"RF-39/40: total={data['total']}, pendientes={data['pendientes']}, "
            f"resueltas={data['resueltas']}, %resolución={data['porcentajeResolucion']}"
        )

    _run_case(suite, "F-25", "Dashboard con indicadores RF-39/RF-40", dashboard_indicadores)

    def admin_protegido() -> str:
        assert estudiante.get("/api/admin/categorias").status_code == 403
        tecnico: ApiClient = state["tecnico"]  # type: ignore[assignment]
        assert tecnico.get("/api/admin/categorias").status_code == 403
        admin: ApiClient = state["admin"]  # type: ignore[assignment]
        assert admin.get("/api/admin/categorias", expected={200}).status_code == 200
        return "Solo ADMINISTRADOR accede a /api/admin/**"

    _run_case(suite, "F-26", "Endpoints administrativos restringidos", admin_protegido)

    def frontend() -> str:
        import requests

        response = requests.get(FRONTEND_URL, timeout=20)
        assert response.status_code == 200, f"HTTP {response.status_code}"
        assert "San Marcos" in response.text or "root" in response.text, "HTML inesperado"
        return f"Frontend responde HTTP 200 en {FRONTEND_URL}"

    _run_case(suite, "F-27", "El frontend responde y sirve la aplicación", frontend)

    return suite.finish()


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Pruebas funcionales E2E por API")
    parser.add_argument("--base-url", default=BASE_URL)
    parser.add_argument("--out", default="qa/resultados")
    args = parser.parse_args(argv)

    out_dir = Path(args.out)
    suite = ejecutar(args.base_url, out_dir)
    path = out_dir / "funcionales.json"
    suite.write_json(path)
    summary = suite.summary
    print(f"Funcionales: {summary['passed']}/{summary['total']} PASS, {summary['failed']} FAIL")
    print(f"Resultado: {path}")
    return 0 if summary["failed"] == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
