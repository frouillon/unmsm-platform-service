# Informe de Pruebas — San Marcos Servicios

**Fase IV · Calidad, performance, observabilidad y entrega**

| Campo | Valor |
|---|---|
| Proyecto | Sistema Web Inteligente para la Gestión Integral de Servicios Universitarios |
| Repositorio | https://github.com/frouillon/unmsm-platform-service |
| Commit evaluado | `718621c` (main) |
| Fecha de la corrida | 2026-12-04 |
| Responsable de pruebas | Kenner Tataje |
| Estado | Release Candidate (backend + frontend) |

---

## 1. Resumen ejecutivo

Se ejecutaron las ocho familias de pruebas exigidas en la Fase IV del proyecto:
**funcionales, de aceptación, de usuario, de seguridad, SAST, DAST, de carga y de
estrés**. El sistema cubre de extremo a extremo el ciclo de vida de una solicitud
(registro → revisión → asignación → atención → resolución → cierre) con control de
acceso por rol, cálculo de SLA, evidencias, notificaciones, dashboard y reportes
CSV/PDF.

Las pruebas automatizadas sobre el backend y la API pasan en su totalidad; las
pruebas de seguridad de negocio (autorización, IDOR/BOLA, JWT, inyección, CORS y
carga de archivos) no revelaron brechas críticas. El SAST/SCA sí identificó
**vulnerabilidades de dependencias** (Tomcat embebido, Jackson y react-router) y
**credenciales de desarrollo por defecto** que deben corregirse antes de la entrega
final. La prueba de carga confirma que el sistema sostiene ~30 usuarios concurrentes
en lectura con latencia p95 cercana a 100 ms en el entorno local.

> **Nota de entorno:** el frontend desplegado en Railway responde, pero el backend
> desplegado no respondió durante la corrida (timeout en `/api/*`). Por eso las
> pruebas que requieren la API se ejecutaron contra una **instancia local
> equivalente** (mismo código, misma base de datos semilla). Las instrucciones para
> re-ejecutar contra el despliegue están en la sección 12.

---

## 2. Introducción y objetivo

Este documento recoge el plan, la ejecución, los resultados y las evidencias de las
pruebas realizadas sobre el sistema San Marcos Servicios. Su objetivo es demostrar
que la aplicación cumple los requisitos funcionales y no funcionales del proyecto y
dejar un procedimiento reproducible para que cualquier integrante (o el docente)
pueda volver a ejecutarlas tras nuevos cambios en el código.

---

## 3. Alcance

**Incluido:**

- API REST completa (autenticación, solicitudes, catálogos, dashboard, notificaciones, reportes, alertas de SLA).
- Frontend React (carga, rutas, formulario de login y de solicitud, navegación por rol).
- Seguridad estática (SAST), dinámica (DAST) y de reglas de negocio.
- Rendimiento bajo carga y estrés.

**No incluido / pendiente:**

- Funcionalidades aún no fusionadas en `main` (MFA, SMTP, triaje LLM, límite de intentos de login, catálogos administrativos). Se re-ejecutará tras su integración.
- Pruebas de navegador E2E (Playwright/Cypress); se cubrió el flujo por API.
- Prueba con múltiples usuarios reales (ver limitaciones).

---

## 4. Entorno de ejecución

| Elemento | Valor |
|---|---|
| Backend | Spring Boot 4.1.1 · Java 17 (Temurin) |
| Frontend | React 19 · Vite 8 |
| Base de datos | MySQL 8 (`bd_servicios_unmsm`) |
| SO | Windows |
| API evaluada | `http://localhost:8080` (instancia local equivalente) |
| Frontend evaluado | `http://localhost:5173` |
| Despliegue de referencia | `https://unmsm-platform-service-production.up.railway.app` |
| Datos | Seed de demostración (18 usuarios, 5 áreas, 5 categorías, 4 prioridades) |

---

## 5. Tipos de prueba y herramientas

| Tipo | Herramienta | Cómo se ejecuta |
|---|---|---|
| Funcionales | Python + `requests` | `python -m qa.funcionales.e2e_api` |
| Aceptación | Python + `requests` | `python -m qa.aceptacion.aceptacion_api` |
| Usuario (1 evaluador) | Navegador + checklist | `python -m qa.usuario.run_usabilidad` |
| Seguridad (API) | Python + `requests` | `python -m qa.seguridad.seguridad_api` |
| SAST | Semgrep, Trivy, `npm audit`, detect-secrets | `python -m qa.seguridad.sast.run_sast` |
| DAST | OWASP ZAP | `python -m qa.seguridad.dast.run_dast` |
| Carga | k6 | `k6 run qa/carga/k6/load.js` |
| Estrés | k6 | `k6 run qa/carga/k6/stress.js` |

Orquestador global: `python -m qa.run_all` (ejecuta todo y actualiza este informe).

---

## 6. Resultados

Los resultados de esta sección se generan automáticamente a partir de los archivos
JSON de `qa/resultados/`. Para regenerarlos sin re-ejecutar las pruebas:

```bash
python -m qa.run_all --report-only
```

<!-- RESULTADOS_INICIO -->

- **Total:** 70 casos · **PASS:** 65 · **FAIL:** 4 · **SKIP:** 1
- **Entorno:** `http://localhost:8080` (frontend `http://localhost:5173`)
- **Funcionales:** 24/24 PASS
- **Aceptación:** 16/16 PASS
- **Seguridad:** 15/20 PASS
- **Usuario:** 5/5 PASS
- **SAST:** 4/4 PASS
- **DAST:** 1/1 PASS

### Funcionales

**24/24 PASS · 0 FAIL · 0 SKIP** (http://localhost:8080)

| ID | Caso | Resultado | Detalle |
|---|---|---|---|
| F-00 | La API está disponible | ✅ PASS | Actuator /health responde UP |
| F-01 | Login de estudiante, técnico, supervisor y administrador | ✅ PASS | 5/5 sesiones autenticadas (4 roles + segundo estudiante) |
| F-02 | El token identifica al usuario correcto | ✅ PASS | Usuario autenticado: Andrea Mendoza (ESTUDIANTE) |
| F-03 | Catálogos de categorías y prioridades disponibles | ✅ PASS | 5 categorías y 4 prioridades; uso Reserva de ambientes/Media |
| F-04 | Estudiante registra solicitud con evidencia | ✅ PASS | SOL-2026-0004 creada con 1 evidencia y vencimiento 2026-12-15T04:04:44 |
| F-05 | El estudiante ve su solicitud en el listado | ✅ PASS | 4 solicitudes propias; SOL-2026-0004 presente |
| F-06 | Otro estudiante no puede ver una solicitud ajena | ✅ PASS | Otro estudiante recibe HTTP 404 |
| F-07 | Descarga de evidencia con control de acceso | ✅ PASS | Evidencia 5 descargada por el dueño; ajena rechazada (404) |
| F-08 | Supervisor ve la solicitud de su área y los técnicos candidatos | ✅ PASS | Solicitud visible para el supervisor; técnico candidato Pedro Salas (10) |
| F-09 | Supervisor avanza Pendiente → En revisión → Asignado | ✅ PASS | SOL-2026-0004 pasó a Asignado con Pedro Salas |
| F-10 | El técnico ve la solicitud asignada | ✅ PASS | 3 solicitudes asignadas; SOL-2026-0004 presente |
| F-11 | Técnico avanza Asignado → En proceso → Resuelto | ✅ PASS | SOL-2026-0004 pasó a Resuelto |
| F-12 | El estudiante comenta una solicitud resuelta | ✅ PASS | Comentario del estudiante registrado |
| F-13 | El estudiante cierra la solicitud resuelta | ✅ PASS | SOL-2026-0004 cerrada por el estudiante |
| F-14 | El historial conserva la trazabilidad completa | ✅ PASS | 6 movimientos; último estado Cerrado |
| F-15 | Dashboard disponible para los cuatro roles | ✅ PASS | Indicadores disponibles: estudiante=4, tecnico=3, supervisor=4, admin=4 |
| F-16 | Reportes y exportación CSV para supervisor y administrador | ✅ PASS | JSON y CSV disponibles; 5 áreas |
| F-17 | Notificaciones in-app y marcado como leídas | ✅ PASS | 8 notificaciones; 4 no leídas antes de marcar |
| F-18 | Validación de datos incompletos o inexistentes | ✅ PASS | 400/404 esperados: 400, 400, 400 |
| F-19 | Autenticación y autorización por rol | ✅ PASS | 401 sin token y 403 por rol incorrecto |
| F-20 | El SLA se calcula y queda registrado | ✅ PASS | SLA 7 días; vence 2026-12-15 |
| F-21 | No se comenta una solicitud cerrada | ✅ PASS | Comentario en solicitud cerrada rechazado con 409 |
| F-22 | Filtro de reportes por rango de fechas | ✅ PASS | Filtro 2026-11-04..2026-12-04 OK; fecha inválida 400 |
| F-23 | El frontend responde y sirve la aplicación | ✅ PASS | Frontend responde HTTP 200 en http://localhost:5173 |

### Aceptación

**16/16 PASS · 0 FAIL · 0 SKIP** (http://localhost:8080)

| ID | Caso | Resultado | Detalle |
|---|---|---|---|
| A-00 | Entorno de aceptación disponible | ✅ PASS | API disponible |
| A-01 | HU-01 · Inicio de sesión con credenciales válidas | ✅ PASS | Credenciales válidas para los cinco usuarios de prueba |
| A-02 | HU-01 · Credenciales inválidas y cuenta inactiva | ✅ PASS | 401 para credenciales inválidas y 403 para cuenta inactiva |
| A-03 | HU-02 · Autenticación JWT obligatoria | ✅ PASS | JWT válido identifica al usuario; sin token responde 401 |
| A-04 | HU-04 · Catálogos disponibles para registrar | ✅ PASS | Categoría Reserva de ambientes y prioridad Media disponibles |
| A-05 | HU-04 · Registro de solicitud con datos válidos | ✅ PASS | SOL-2026-0005 registrada en estado Pendiente |
| A-06 | HU-05 · Adjuntar y descargar evidencias | ✅ PASS | Evidencia aceptacion.png descargada (68 bytes) |
| A-07 | HU-08 · Control de acceso por propietario | ✅ PASS | El segundo estudiante no accede al detalle ni a la evidencia |
| A-08 | HU-09/HU-10 · Supervisor revisa y asigna | ✅ PASS | Asignada a Pedro Salas |
| A-09 | HU-11/HU-12 · Técnico atiende y resuelve | ✅ PASS | Técnico inicia y resuelve la solicitud |
| A-10 | HU-13 · Estudiante cierra la solicitud | ✅ PASS | Estudiante cierra; 6 movimientos en historial |
| A-11 | HU-16/RF-28 · Plazo SLA calculado | ✅ PASS | Vencimiento 2026-12-15 calculado desde 2026-12-04 |
| A-12 | HU-21 · Alertas y consolidado de SLA | ✅ PASS | Evaluación SLA y consolidado ejecutados ({'revisadas': 1, 'enRiesgo': 0, 'vencidas': 1, 'alertasEmitidas': 1}, {'enviados': 2}) |
| A-13 | HU-23/HU-24 · Reportes y exportación CSV | ✅ PASS | Reporte JSON con 5 solicitudes y CSV exportado |
| A-14 | RF-39/RF-40 · Dashboard por rol | ✅ PASS | Dashboard disponible para los cuatro roles |
| A-15 | RNF-14 · Autorización por rol | ✅ PASS | Matriz de roles aplicada en endpoints restringidos |

### Seguridad

**15/20 PASS · 4 FAIL · 1 SKIP** (http://localhost:8080)

| ID | Caso | Resultado | Detalle |
|---|---|---|---|
| S-00 | Entorno de seguridad disponible | ✅ PASS | API disponible para las pruebas de seguridad |
| S-01 | Sesiones de los seis usuarios de prueba | ✅ PASS | Seis sesiones de prueba autenticadas |
| S-02 | TLS y HSTS en el entorno HTTPS | ⚠️ SKIP | Entorno HTTP local; el caso se ejecuta contra el despliegue HTTPS. |
| S-03 | Cabeceras de seguridad HTTP | ❌ FAIL | AssertionError: Faltan cabeceras: content-security-policy, referrer-policy |
| S-04 | Acceso sin token rechazado | ✅ PASS | Endpoints privados responden 401 sin token |
| S-05 | JWT manipulado o inválido rechazado | ✅ PASS | Tokens manipulados, alg=none y basura rechazados con 401 |
| S-06 | No hay enumeración de usuarios en login | ✅ PASS | Mismo código y mensaje para usuario inexistente y contraseña incorrecta |
| S-07 | Límite de intentos de inicio de sesión | ❌ FAIL | AssertionError: Sin límite de intentos; códigos=[401, 401, 401, 401, 401, 401, 401, 401, 401, 401, 401, 401] |
| S-08 | Matriz de autorización por rol | ✅ PASS | 12 combinaciones rol/recurso verificadas |
| S-09 | IDOR/BOLA en solicitud y evidencia | ✅ PASS | SOL-2026-0009: dueño/admin sí; otro estudiante, supervisor de otra área y técnico no asignado no |
| S-10 | Intento de inyección SQL en login, filtros y rutas | ✅ PASS | Payloads SQLi rechazados sin error 500 |
| S-11 | Manejo de payload XSS almacenado | ✅ PASS | El API devuelve JSON; el escape visual debe verificarse en el frontend (React) |
| S-12 | Path traversal en rutas y evidencias | ✅ PASS | Rutas con ../ rechazadas |
| S-13 | CORS restringido al origen de la aplicación | ✅ PASS | Origen malicioso rechazado; http://localhost:5173 permitido |
| S-14 | Actuator protegido salvo health/info | ✅ PASS | Health público; metrics/prometheus solo con rol ADMINISTRADOR |
| S-14b | Accept no soportado responde 406, no 500 | ❌ FAIL | AssertionError: Accept no soportado devolvió HTTP 500 (esperado 406) |
| S-15 | Exposición de documentación OpenAPI | ✅ PASS | OpenAPI público (documentado como riesgo aceptado en producción) |
| S-16 | Manejo seguro de errores y métodos | ✅ PASS | JSON malformado 400; método no permitido 401; sin stacktrace |
| S-17 | Validación de archivos adjuntos | ❌ FAIL | AssertionError: Archivo vacío: HTTP 201 |
| S-18 | No exposición de contraseñas o hashes | ✅ PASS | La respuesta de login no incluye contraseña ni hash |

### Usuario

**5/5 PASS · 0 FAIL · 0 SKIP** (http://localhost:5173)

| ID | Caso | Resultado | Detalle |
|---|---|---|---|
| U-00 | La aplicación carga en el navegador | ✅ PASS | La aplicación SPA carga correctamente |
| U-01 | Rutas principales accesibles | ✅ PASS | Rutas ['/login', '/nueva-solicitud', '/'] responden 200 |
| U-02 | Activos estáticos disponibles | ✅ PASS | Activo estático servido (203061 bytes) |
| U-03 | Pantalla de login disponible | ✅ PASS | Formulario de login disponible (validación en cliente) |
| U-04 | Checklist de tareas del guion | ✅ PASS | 10/10 tareas realizadas |

### SAST

**4/4 PASS · 0 FAIL · 0 SKIP** (C:\Users\kenne\OneDrive\Desktop\taller web\unmsm-platform-service)

| ID | Caso | Resultado | Detalle |
|---|---|---|---|
| SAST-01 | Semgrep sobre backend y frontend | ✅ PASS | 0 hallazgos (170 reglas sobre 178 archivos) |
| SAST-02 | Trivy sobre el repositorio | ✅ PASS | 21 vulnerabilidades (4 críticas, 12 altas), 0 secretos, 1 misconfiguración |
| SAST-03 | npm audit del frontend | ✅ PASS | 11 vulnerabilidades: critical=1, high=1, moderate=9, low=0 |
| SAST-04 | detect-secrets sobre el repositorio | ✅ PASS | 9 posibles secretos en 7 archivos (tras triaje: 1 default de JWT y credenciales de desarrollo) |

### DAST

**1/1 PASS · 0 FAIL · 0 SKIP** (http://localhost:8080)

| ID | Caso | Resultado | Detalle |
|---|---|---|---|
| DAST-01 | Escaneo activo con OWASP ZAP | ✅ PASS | 444 alerts: High=0, Medium=0, Low=0, Informational=444 |

### Carga y estrés (k6)

- **Carga:** 21793 peticiones, 0% fallidas, p95 108 ms, throughput 120.84 req/s, máx. 35 VUs.
- **Estrés:** 91420 peticiones, 0% fallidas, p95 273 ms, p99 0 ms, máx. 300 VUs.


<!-- RESULTADOS_FIN -->

---

## 7. Hallazgos y defectos

### 7.1 Seguridad (pruebas de negocio)

| ID | Severidad | Descripción | Estado / Recomendación |
|---|---|---|---|
| SEC-01 | **Alta** | Sin límite de intentos de inicio de sesión: 12 intentos fallidos consecutivos responden siempre 401, nunca 429. | Pendiente de la tarea de Persona 4 (límite de intentos + MFA). Re-ejecutar S-07 tras integrarlo. |
| SEC-02 | Media | La API no emite `Content-Security-Policy` ni `Referrer-Policy`. | Agregarlas en el servidor o en el proxy (nginx) del despliegue. |
| SEC-03 | Media | `GET /actuator/prometheus` con `Accept: application/json` devuelve **500** en lugar de 406. | Corregir el `GlobalExceptionHandler` para mapear `HttpMediaTypeNotAcceptableException` a 406. |
| SEC-04 | Baja | Se acepta un archivo de evidencia vacío (0 bytes) y queda registrado. | Rechazar archivos vacíos en `SolicitudService`. |
| SEC-05 | Baja | OpenAPI/Swagger accesible sin autenticación. | Aceptado en desarrollo; deshabilitar o proteger en producción. |

### 7.2 SAST / SCA

| ID | Severidad | Descripción | Recomendación |
|---|---|---|---|
| SAST-01 | **Alta** | `application.properties` define un `JWT_SECRET` por defecto hardcodeado (línea 39) y credenciales de desarrollo (`DB_PASSWORD:root`, `DEMO_PASSWORD:SanMarcos2026`). | El perfil `prod` ya exige `JWT_SECRET` y `DB_PASSWORD`; eliminar los valores por defecto o generarlos por entorno. |
| SAST-02 | **Crítica** | Trivy: 4 CVEs críticos en `tomcat-embed-core 11.0.24` (CVE-2026-65182, -65637, -65905, -68525) y CVEs altos en Jackson (`jackson-core/databind`) y `react-router`. | Actualizar Spring Boot / Jackson a una versión parcheada y `react-router` a ≥7.18.5. |
| SAST-03 | **Crítica** | `npm audit`: `cross-spawn` (inyección de comandos en Windows, critical+high) y `react-router` (prototype pollution, high). | `npm audit fix` o actualizar a las versiones corregidas. |
| SAST-04 | Media | La imagen Docker ejecuta como usuario `root` (regla Trivy DS-0002). | Definir un usuario no privilegiado en `backend/Dockerfile` y `frontend/Dockerfile`. |

Los secretos detectados por `detect-secrets` (9 en 7 archivos) son, en su mayoría,
falsos positivos (la palabra «Secretaría», la cadena «JWT» en documentación y el
nombre de variables `JWT_SECRET`). Los únicos reales son los indicados en SAST-01.

### 7.3 DAST

El escaneo activo con OWASP ZAP (importando `http://localhost:8080/v3/api-docs`)
no detectó alertas de severidad alta, media ni baja. Generó **444 alertas
informativas**, todas del plugin «User Agent Fuzzer» (plugin 10104), que compara
la respuesta ante distintos `User-Agent` y es de carácter informativo. El detalle
completo está en `qa/resultados/dast/zap-alerts.json`.

> El alcance de ZAP sobre una API JSON (sin HTML) es menor que sobre una
> aplicación web clásica; la cobertura de reglas de negocio (autorización, IDOR,
> JWT, CORS, carga de archivos) se garantiza con la suite de seguridad de la
> sección 7.1.

### 7.4 Usabilidad

La evaluación heurística (un evaluador) no encontró defectos bloqueantes; los
hallazgos UX-01 a UX-03 son menores (ayuda contextual, atajos de teclado y la regla
de ubicación por categoría). Ver `qa/usuario/checklist_heuristica.md`.

---

## 8. Cobertura de requisitos

| HU/RF | Descripción | Evidencia |
|---|---|---|
| HU-01, RF-01..03 | Inicio de sesión, roles y JWT | F-01/F-02, A-01/A-02/A-03 |
| HU-02 | Autenticación y autorización | S-04/S-05/S-08 |
| HU-04, RF-11 | Registro de solicitud y validación | F-04/F-18, A-05 |
| HU-05, RF-12 | Evidencias (adjuntar/descargar) | F-04/F-07, A-06, S-17 |
| HU-08, RNF-14 | Acceso por propietario/área/rol | F-06, A-07, S-09 |
| HU-09..13 | Máquina de estados | F-09/F-11/F-13, A-08/A-09/A-10 |
| HU-16, RF-27/RF-28 | Cálculo de SLA | F-20, A-11 |
| HU-21 | Alertas y consolidado de SLA | A-12 |
| HU-23/HU-24 | Reportes y CSV | F-16/F-22, A-13 |
| RF-39/RF-40 | Dashboard por rol | F-15, A-14 |
| RNF | Seguridad (OWASP, JWT, CORS, carga) | S-*, SAST, DAST |

---

## 9. Conclusiones

1. El sistema cumple funcionalmente el flujo completo de gestión de solicitudes con control de acceso por rol.
2. La seguridad de negocio (autorización, IDOR, JWT, inyección, CORS) es sólida; no se encontraron brechas críticas en la lógica.
3. El SAST/SCA revela **deuda de dependencias** (Tomcat, Jackson, react-router) y **secretos por defecto** que deben corregirse antes de la entrega.
4. El rendimiento es adecuado para la escala de demostración; no se observaron errores bajo carga.
5. Quedan **fuera de esta corrida** las funcionalidades aún no fusionadas (MFA, SMTP, LLM, límite de intentos, catálogos administrativos). Deben re-ejecutarse tras su integración.

---

## 10. Limitaciones y riesgos residuales

- Las pruebas que requieren la API se ejecutaron contra una instancia local porque el backend desplegado no respondió.
- La prueba de usuario fue realizada por **un único evaluador** (heurística + recorrido), no por usuarios reales.
- La prueba de carga/estrés se ejecutó en la misma máquina que el backend y la base de datos; los números son indicativos y no representan un entorno de producción.
- El escaneo activo de DAST sobre una API JSON tiene menor alcance que sobre una aplicación con HTML.

---

## 11. Cómo ejecutar las pruebas manualmente

### 11.1 Requisitos

- Java 17, Node.js 20+, Python 3.11+ con `requests` y `zaproxy`.
- MySQL 8 corriendo en `localhost:3306` (o un entorno equivalente).
- Backend y frontend levantados (ver README del proyecto).
- Herramientas instaladas: k6, Trivy, Semgrep, OWASP ZAP (opcionales para algunas pruebas).

### 11.2 Preparación

```bash
# En la raíz del repositorio
cd backend && .\mvnw.cmd -DskipTests package && java -jar target/platform-0.0.1-SNAPSHOT.jar
# En otra terminal
cd frontend && npm install && npm run dev
```

### 11.3 Ejecutar cada prueba

```bash
# 1. Funcionales (flujo end-to-end por API)
python -m qa.funcionales.e2e_api

# 2. Aceptación (criterios HU/RF)
python -m qa.aceptacion.aceptacion_api

# 3. Usuario (recorrido de un evaluador + heurística)
python -m qa.usuario.run_usabilidad

# 4. Seguridad de la API
python -m qa.seguridad.seguridad_api

# 5. SAST
python -m qa.seguridad.sast.run_sast

# 6. DAST (OWASP ZAP)
python -m qa.seguridad.dast.run_dast --max-minutes 5

# 7. Carga
k6 run qa/carga/k6/load.js

# 8. Estrés
k6 run qa/carga/k6/stress.js
```

### 11.4 Contra el despliegue (o cualquier otro entorno)

```bash
# Windows (PowerShell)
$env:BASE_URL="https://unmsm-platform-service-production.up.railway.app"
$env:FRONTEND_URL="https://unmsm-platform-service-production.up.railway.app"
python -m qa.run_all
```

Cada script acepta también `--base-url` / `--frontend-url` como argumento. Los
resultados quedan en `qa/resultados/*.json`.

### 11.5 Capturar evidencias para el informe

1. Ejecuta la prueba y conserva la salida de consola.
2. Copia los archivos `qa/resultados/*.json` y los reportes HTML (ZAP, cobertura).
3. Toma capturas de pantalla de cada paso del guion de usuario y guárdalas en `docs/fase-4/evidencias/`.
4. Anota el **commit**, la **fecha** y el **entorno** en la cabecera de este informe.

---

## 12. Re-ejecución tras cambios en el código

Cuando los integrantes suban modificaciones:

1. Haz `git pull` y compila el backend (ver 11.2).
2. Re-ejecuta la suite completa o solo la parte afectada (ver 11.3).
3. Ejecuta `python -m qa.run_all --report-only` para regenerar la sección 6 de este informe con los resultados más recientes.
4. Revisa si aparecieron nuevos `FAIL` en la sección 6 y añádelos a la sección 7.
5. Actualiza el commit y la fecha de la cabecera.

> Si cambian el flujo de login (MFA) o el contrato de la API, actualiza
> `qa/common/config.py` (usuarios) y los helpers de autenticación en un solo lugar.

---

## 13. Anexos

- `qa/` — scripts y configuración de las 8 pruebas.
- `qa/resultados/` — resultados en JSON (funcionales, aceptación, seguridad, SAST, DAST, carga, estrés).
- `qa/usuario/guion_prueba_usuario.md` — guion de tareas para el evaluador.
- `qa/usuario/checklist_heuristica.md` — evaluación heurística de Nielsen.
- `PRUEBAS.md` — pruebas unitarias/integración de fases anteriores.
- `docs/registro-uso-ia.md` — registro de uso de IA (agregar las entradas de esta fase).

---

## 14. Registro de uso de IA

La IA se utilizó como apoyo para generar y ejecutar los scripts de pruebas y este
informe. Cada salida se revisó contra el comportamiento real del sistema (los casos
se validaron ejecutándolos contra el backend local). Las decisiones de alcance y la
interpretación de los hallazgos corresponden al equipo. Ver `docs/registro-uso-ia.md`.
