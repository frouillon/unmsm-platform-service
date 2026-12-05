"""Pruebas de seguridad sobre la API (OWASP API Top 10 y controles básicos).

Complementa el SAST y el DAST: aquí se prueban reglas de negocio que un
escáner genérico no entiende (IDOR/BOLA, escalamiento de roles, JWT, CORS,
carga de archivos y límites de autenticación).

Uso:
    python -m qa.seguridad.seguridad_api
    BASE_URL=https://mi-dominio python -m qa.seguridad.seguridad_api
"""

from __future__ import annotations

import argparse
import base64
import json
import sys
from pathlib import Path

import requests

from qa.common.api_client import ApiClient, tiny_png
from qa.common.config import BASE_URL, FRONTEND_URL, USERS
from qa.common.reporting import SuiteResult, Timer


def _b64url(data: dict) -> str:
    raw = json.dumps(data, separators=(",", ":")).encode()
    return base64.urlsafe_b64encode(raw).decode().rstrip("=")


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
    suite = SuiteResult("seguridad", "Seguridad", base_url)
    state: dict[str, object] = {}

    def salud() -> str:
        data = ApiClient(base_url).health()
        assert data.get("status") == "UP", data
        return "API disponible para las pruebas de seguridad"

    if _run(suite, "S-00", "Entorno de seguridad disponible", salud) is None:
        return suite.finish()

    def sesiones() -> str:
        for role in ("estudiante", "estudiante2", "tecnico", "tecnico2", "supervisor", "admin"):
            creds = USERS[role]
            client = ApiClient(base_url)
            client.login(creds["correo"], creds["password"])
            state[role] = client
        return "Seis sesiones de prueba autenticadas"

    _run(suite, "S-01", "Sesiones de los seis usuarios de prueba", sesiones)

    estudiante: ApiClient = state.get("estudiante")  # type: ignore[assignment]
    if estudiante is None:
        return suite.finish()

    # ----------------------------------------------------------- TLS/headers
    def tls() -> str:
        response = requests.get(base_url + "/actuator/health", timeout=20)
        assert response.status_code == 200
        hsts = response.headers.get("Strict-Transport-Security")
        assert hsts, "Falta Strict-Transport-Security en HTTPS"
        return f"TLS válido; HSTS={hsts}"

    if base_url.startswith("https://"):
        _run(suite, "S-02", "TLS y HSTS en el entorno HTTPS", tls)
    else:
        suite.skip(
            "S-02",
            "TLS y HSTS en el entorno HTTPS",
            "Entorno HTTP local; el caso se ejecuta contra el despliegue HTTPS.",
        )

    def cabeceras() -> str:
        response = requests.get(base_url + "/actuator/health", timeout=20)
        headers = {k.lower(): v for k, v in response.headers.items()}
        requeridas = {
            "x-content-type-options": "nosniff",
            "x-frame-options": None,
            "content-security-policy": None,
            "referrer-policy": None,
        }
        faltantes = [name for name in requeridas if name not in headers]
        assert not faltantes, f"Faltan cabeceras: {', '.join(faltantes)}"
        return "Cabeceras de seguridad básicas presentes"

    _run(suite, "S-03", "Cabeceras de seguridad HTTP", cabeceras)

    # --------------------------------------------------------- autenticación
    def sin_token() -> str:
        anonimo = ApiClient(base_url)
        for path in ("/api/solicitudes/mias", "/api/dashboard", "/api/notificaciones"):
            r = anonimo.get(path)
            assert r.status_code == 401, f"{path}: HTTP {r.status_code}"
        return "Endpoints privados responden 401 sin token"

    _run(suite, "S-04", "Acceso sin token rechazado", sin_token)

    def jwt_manipulado() -> str:
        original = estudiante.token or ""
        header, payload, signature = original.split(".")
        decoded = json.loads(base64.urlsafe_b64decode(payload + "=" * (-len(payload) % 4)))
        decoded["rol"] = "ADMINISTRADOR"
        manipulado = f"{header}.{_b64url(decoded)}.{signature}"
        r = ApiClient(base_url, token=manipulado).get("/api/solicitudes/todas")
        assert r.status_code == 401, f"Token manipulado: HTTP {r.status_code}"

        none_token = f"{_b64url({'alg': 'none', 'typ': 'JWT'})}.{_b64url(decoded)}."
        r2 = ApiClient(base_url, token=none_token).get("/api/solicitudes/todas")
        assert r2.status_code == 401, f"Token alg=none: HTTP {r2.status_code}"

        r3 = ApiClient(base_url, token="no-es-un-jwt").get("/api/solicitudes/todas")
        assert r3.status_code == 401, f"Token basura: HTTP {r3.status_code}"
        return "Tokens manipulados, alg=none y basura rechazados con 401"

    _run(suite, "S-05", "JWT manipulado o inválido rechazado", jwt_manipulado)

    def enumeracion() -> str:
        a = ApiClient(base_url).post_json(
            "/api/auth/login", {"correo": "no.existe@unmsm.edu.pe", "password": "x"}
        )
        b = ApiClient(base_url).post_json(
            "/api/auth/login",
            {"correo": USERS["estudiante"]["correo"], "password": "incorrecta"},
        )
        assert a.status_code == b.status_code == 401, (a.status_code, b.status_code)
        assert a.json().get("message") == b.json().get("message"), (a.text, b.text)
        return "Mismo código y mensaje para usuario inexistente y contraseña incorrecta"

    _run(suite, "S-06", "No hay enumeración de usuarios en login", enumeracion)

    def limite_intentos() -> str:
        client = ApiClient(base_url)
        codigos = []
        for _ in range(12):
            r = client.post_json(
                "/api/auth/login", {"correo": "no.existe@unmsm.edu.pe", "password": "x"}
            )
            codigos.append(r.status_code)
        assert 429 in codigos, f"Sin límite de intentos; códigos={codigos}"
        return f"Se observó 429 tras varios intentos: {codigos}"

    _run(suite, "S-07", "Límite de intentos de inicio de sesión", limite_intentos)

    # -------------------------------------------------------------- roles
    def matriz_roles() -> str:
        casos = [
            ("estudiante", "/api/solicitudes/todas", 403),
            ("estudiante", "/api/solicitudes/area", 403),
            ("estudiante", "/api/solicitudes/asignadas", 403),
            ("estudiante", "/api/reportes/solicitudes", 403),
            ("tecnico", "/api/solicitudes/todas", 403),
            ("tecnico", "/api/solicitudes/area", 403),
            ("tecnico", "/api/reportes/solicitudes", 403),
            ("supervisor", "/api/solicitudes/todas", 403),
            ("supervisor", "/api/solicitudes/area", 200),
            ("supervisor", "/api/reportes/solicitudes", 200),
            ("admin", "/api/solicitudes/todas", 200),
            ("admin", "/api/reportes/solicitudes", 200),
        ]
        fallos = []
        for role, path, esperado in casos:
            client: ApiClient = state[role]  # type: ignore[assignment]
            r = client.get(path)
            if r.status_code != esperado:
                fallos.append(f"{role} {path}: {r.status_code} (esperado {esperado})")
        assert not fallos, "; ".join(fallos)
        return f"{len(casos)} combinaciones rol/recurso verificadas"

    _run(suite, "S-08", "Matriz de autorización por rol", matriz_roles)

    # ---------------------------------------------------------------- IDOR
    def idor() -> str:
        categorias = estudiante.json("GET", "/api/catalogos/categorias", expected={200})
        categoria = next(c for c in categorias if c["nombre"] == "Soporte informático")
        prioridades = estudiante.json("GET", "/api/catalogos/prioridades", expected={200})
        prioridad = prioridades[0]
        data = estudiante.post_multipart(
            "/api/solicitudes",
            {
                "categoriaId": categoria["id"],
                "prioridadId": prioridad["id"],
                "asunto": "Prueba IDOR de seguridad",
                "descripcion": "Solicitud creada para verificar el control de acceso por propietario y área.",
            },
            evidencias=[("idor.png", tiny_png(), "image/png")],
            expected={201},
        ).json()
        codigo = data["codigo"]
        state["idor_codigo"] = codigo

        otro: ApiClient = state["estudiante2"]  # type: ignore[assignment]
        supervisor: ApiClient = state["supervisor"]  # type: ignore[assignment]
        tecnico: ApiClient = state["tecnico2"]  # type: ignore[assignment]  # Carlos, TI
        admin: ApiClient = state["admin"]  # type: ignore[assignment]

        assert otro.get(f"/api/solicitudes/{codigo}").status_code in (403, 404)
        assert supervisor.get(f"/api/solicitudes/{codigo}").status_code in (403, 404)
        assert tecnico.get(f"/api/solicitudes/{codigo}").status_code in (403, 404)
        assert admin.get(f"/api/solicitudes/{codigo}").status_code == 200

        detalle = admin.json("GET", f"/api/solicitudes/{codigo}", expected={200})
        ev = detalle["evidencias"][0]["id"]
        assert otro.get(f"/api/solicitudes/{codigo}/evidencias/{ev}").status_code in (403, 404)
        return f"{codigo}: dueño/admin sí; otro estudiante, supervisor de otra área y técnico no asignado no"

    _run(suite, "S-09", "IDOR/BOLA en solicitud y evidencia", idor)

    # ----------------------------------------------------------- inyección
    def inyeccion() -> str:
        r1 = ApiClient(base_url).post_json(
            "/api/auth/login",
            {"correo": "' OR 1=1--@unmsm.edu.pe", "password": "' OR '1'='1"},
        )
        assert r1.status_code in (400, 401), f"SQLi login: HTTP {r1.status_code}"
        admin: ApiClient = state["admin"]  # type: ignore[assignment]
        r2 = admin.get("/api/reportes/solicitudes?desde=2026-01-01%27%20OR%20%271%27=%271")
        assert r2.status_code == 400, f"SQLi fecha: HTTP {r2.status_code}"
        r3 = admin.get("/api/solicitudes/SOL-2026-0001%27%20OR%20%271%27=%271")
        assert r3.status_code in (400, 404), f"SQLi código: HTTP {r3.status_code}"
        return "Payloads SQLi rechazados sin error 500"

    _run(suite, "S-10", "Intento de inyección SQL en login, filtros y rutas", inyeccion)

    def xss() -> str:
        categorias = estudiante.json("GET", "/api/catalogos/categorias", expected={200})
        prioridades = estudiante.json("GET", "/api/catalogos/prioridades", expected={200})
        categoria = next(c for c in categorias if c["nombre"] == "Soporte informático")
        data = estudiante.post_multipart(
            "/api/solicitudes",
            {
                "categoriaId": categoria["id"],
                "prioridadId": prioridades[0]["id"],
                "asunto": "<script>alert('xss')</script>",
                "descripcion": "Descripción con <img src=x onerror=alert(1)> para probar el escape.",
            },
            expected={201},
        ).json()
        detalle = estudiante.json("GET", f"/api/solicitudes/{data['codigo']}", expected={200})
        assert "<script>" in detalle["asunto"], "El API no conserva el texto recibido"
        response = estudiante.get(f"/api/solicitudes/{data['codigo']}", expected={200})
        assert "application/json" in response.headers.get("Content-Type", "")
        return "El API devuelve JSON; el escape visual debe verificarse en el frontend (React)"

    _run(suite, "S-11", "Manejo de payload XSS almacenado", xss)

    def path_traversal() -> str:
        # La descarga de evidencias resuelve rutas de archivo; el backend debe
        # rechazar cualquier intento de subir en el árbol de directorios.
        r1 = estudiante.get("/api/solicitudes/SOL-2026-0001/evidencias/..%2F..%2Fetc%2Fpasswd")
        assert r1.status_code in (400, 404), f"Path traversal evidencia: HTTP {r1.status_code}"
        # Un identificador de evidencia no numérico se rechaza igualmente.
        r2 = estudiante.get("/api/solicitudes/SOL-2026-0001/evidencias/abc")
        assert r2.status_code in (400, 404), f"Evidencia no numérica: HTTP {r2.status_code}"
        return "Rutas de evidencia con ../ o identificadores inválidos rechazadas"

    _run(suite, "S-12", "Path traversal en descarga de evidencias", path_traversal)

    # ---------------------------------------------------------------- CORS
    def cors() -> str:
        headers = {
            "Origin": "https://evil.example",
            "Access-Control-Request-Method": "GET",
        }
        r = requests.options(base_url + "/api/solicitudes/mias", headers=headers, timeout=20)
        allow = r.headers.get("Access-Control-Allow-Origin")
        assert not allow or allow != "https://evil.example", f"CORS abierto a evil.example: {allow}"

        permitido = requests.options(
            base_url + "/api/solicitudes/mias",
            headers={"Origin": FRONTEND_URL, "Access-Control-Request-Method": "GET"},
            timeout=20,
        )
        allow_ok = permitido.headers.get("Access-Control-Allow-Origin")
        assert allow_ok in (FRONTEND_URL, "*"), f"Origen propio no permitido: {allow_ok}"
        return f"Origen malicioso rechazado; {FRONTEND_URL} permitido"

    _run(suite, "S-13", "CORS restringido al origen de la aplicación", cors)

    # ------------------------------------------------------------- actuator
    def actuator() -> str:
        anonimo = ApiClient(base_url)
        assert anonimo.get("/actuator/health").status_code == 200
        assert anonimo.get("/actuator/metrics").status_code in (401, 403)
        admin: ApiClient = state["admin"]  # type: ignore[assignment]
        assert admin.get("/actuator/metrics", expected={200}).status_code == 200
        prom = admin.get(
            "/actuator/prometheus",
            headers={"Accept": "text/plain"},
            expected={200},
        )
        assert prom.text, "Prometheus respondió vacío"
        return "Health público; metrics/prometheus solo con rol ADMINISTRADOR"

    _run(suite, "S-14", "Actuator protegido salvo health/info", actuator)

    def accept_no_soportado() -> str:
        admin: ApiClient = state["admin"]  # type: ignore[assignment]
        r = admin.get("/actuator/prometheus")  # el cliente pide application/json
        assert r.status_code == 406, f"Accept no soportado devolvió HTTP {r.status_code} (esperado 406)"
        return "Accept no soportado responde 406"

    _run(suite, "S-14b", "Accept no soportado responde 406, no 500", accept_no_soportado)

    def swagger() -> str:
        r = requests.get(base_url + "/v3/api-docs", timeout=20)
        assert r.status_code == 200, f"OpenAPI: HTTP {r.status_code}"
        return "OpenAPI público (documentado como riesgo aceptado en producción)"

    _run(suite, "S-15", "Exposición de documentación OpenAPI", swagger)

    # ------------------------------------------------------------- errores
    def errores() -> str:
        r1 = estudiante.post(
            "/api/solicitudes",
            data="{no-json",
            headers={"Content-Type": "application/json"},
        )
        assert r1.status_code in (400, 415), f"JSON malformado: HTTP {r1.status_code}"
        assert "Exception" not in r1.text and "at gs.unmsm" not in r1.text, "Stacktrace expuesto"
        r2 = requests.patch(base_url + "/api/auth/me", timeout=20)
        assert r2.status_code in (401, 403, 405), f"Método no permitido: HTTP {r2.status_code}"
        return f"JSON malformado {r1.status_code}; método no permitido {r2.status_code}; sin stacktrace"

    _run(suite, "S-16", "Manejo seguro de errores y métodos", errores)

    # ---------------------------------------------------------- uploads
    def uploads() -> str:
        categorias = estudiante.json("GET", "/api/catalogos/categorias", expected={200})
        prioridades = estudiante.json("GET", "/api/catalogos/prioridades", expected={200})
        categoria = next(c for c in categorias if c["nombre"] == "Soporte informático")
        base = {
            "categoriaId": categoria["id"],
            "prioridadId": prioridades[0]["id"],
            "asunto": "Prueba de carga",
            "descripcion": "Solicitud para probar límites y extensiones de archivos adjuntos.",
        }
        r1 = estudiante.post_multipart(
            "/api/solicitudes",
            base,
            evidencias=[("malware.exe", b"MZ", "application/octet-stream")],
        )
        assert r1.status_code == 400, f"Extensión no permitida: HTTP {r1.status_code}"
        r2 = estudiante.post_multipart(
            "/api/solicitudes", base, evidencias=[("vacio.png", b"", "image/png")]
        )
        assert r2.status_code == 400, f"Archivo vacío: HTTP {r2.status_code}"
        grande = b"x" * (6 * 1024 * 1024)
        r3 = estudiante.post_multipart(
            "/api/solicitudes", base, evidencias=[("grande.png", grande, "image/png")]
        )
        assert r3.status_code in (400, 413), f"Archivo grande: HTTP {r3.status_code}"
        return f"Extensión {r1.status_code}, vacío {r2.status_code}, 6 MB {r3.status_code}"

    _run(suite, "S-17", "Validación de archivos adjuntos", uploads)

    def datos_sensibles() -> str:
        login = estudiante.post_json(
            "/api/auth/login",
            {"correo": USERS["estudiante"]["correo"], "password": USERS["estudiante"]["password"]},
            expected={200},
        ).text.lower()
        assert "password" not in login and "hash" not in login, "La respuesta de login expone contraseña/hash"
        return "La respuesta de login no incluye contraseña ni hash"

    _run(suite, "S-18", "No exposición de contraseñas o hashes", datos_sensibles)

    def admin_protegido() -> str:
        tecnico: ApiClient = state["tecnico"]  # type: ignore[assignment]
        admin: ApiClient = state["admin"]  # type: ignore[assignment]
        for path in ("/api/admin/categorias", "/api/admin/prioridades", "/api/admin/estados", "/api/admin/areas"):
            assert estudiante.get(path).status_code == 403, f"Estudiante en {path}"
            assert tecnico.get(path).status_code == 403, f"Técnico en {path}"
            assert admin.get(path, expected={200}).status_code == 200, f"Admin en {path}"
        return "Endpoints /api/admin/** restringidos a ADMINISTRADOR"

    _run(suite, "S-19", "Endpoints administrativos protegidos", admin_protegido)

    return suite.finish()


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Pruebas de seguridad de la API")
    parser.add_argument("--base-url", default=BASE_URL)
    parser.add_argument("--out", default="qa/resultados")
    args = parser.parse_args(argv)

    out_dir = Path(args.out)
    suite = ejecutar(args.base_url)
    path = out_dir / "seguridad.json"
    suite.write_json(path)
    summary = suite.summary
    print(f"Seguridad: {summary['passed']}/{summary['total']} PASS, {summary['failed']} FAIL")
    print(f"Resultado: {path}")
    return 0 if summary["failed"] == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
