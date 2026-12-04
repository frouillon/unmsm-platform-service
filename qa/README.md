# Suite de pruebas (Fase IV)

Conjunto re-ejecutable de las ocho pruebas exigidas en la Fase IV del proyecto.
Todo vive en esta carpeta y no modifica el código de la aplicación.

## Estructura

```
qa/
├── run_all.py                 # orquestador: ejecuta todo y actualiza el informe
├── common/                    # cliente API, configuración y reporte
├── funcionales/e2e_api.py     # flujo end-to-end por API
├── aceptacion/aceptacion_api.py
├── usuario/                   # guion, heurística y recorrido de un evaluador
├── seguridad/seguridad_api.py # reglas de negocio (IDOR, JWT, CORS, ...)
├── seguridad/sast/run_sast.py # Semgrep, Trivy, npm audit, detect-secrets
├── seguridad/dast/run_dast.py # OWASP ZAP
└── carga/k6/                  # load.js, stress.js, smoke.js
```

## Uso rápido

```bash
python -m qa.run_all                 # ejecuta las 8 pruebas
python -m qa.run_all --quick         # versión corta (smoke, sin estrés ni DAST)
python -m qa.run_all --report-only   # regenera solo el bloque del informe
```

Para cambiar el entorno:

```bash
# PowerShell
$env:BASE_URL="https://unmsm-platform-service-production.up.railway.app"
$env:FRONTEND_URL="https://unmsm-platform-service-production.up.railway.app"
python -m qa.run_all
```

## Resultados

Cada suite escribe un JSON en `qa/resultados/`:

| Archivo | Suite |
|---|---|
| `funcionales.json` | Funcionales |
| `aceptacion.json` | Aceptación |
| `seguridad.json` | Seguridad |
| `usuario.json` | Usuario |
| `sast/sast.json` + reportes | SAST |
| `dast.json` + `dast/zap-alerts.json` | DAST |
| `carga/load-summary.json`, `stress-summary.json` | Carga / estrés |

El informe se encuentra en `docs/fase-4/informe-pruebas.md`.
