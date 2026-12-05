# Informe de Pruebas — San Marcos Servicios

**Fase IV · Calidad, performance, observabilidad y entrega**

| Campo | Valor |
|---|---|
| Proyecto | Sistema Web Inteligente para la Gestión Integral de Servicios Universitarios |
| Repositorio | https://github.com/frouillon/unmsm-platform-service |
| Commit evaluado | `926f2d2` (main) |
| Fecha de ejecución | 2026-12-04 |
| Responsable de pruebas | Kenner Tataje |
| Estado | Release Candidate |

---

## 1. Resumen ejecutivo

Se ejecutaron las ocho familias de pruebas exigidas en la Fase IV: **funcionales,
de aceptación, de usuario, de seguridad, SAST, DAST, de carga y de estrés**. El
sistema cubre de extremo a extremo el ciclo de vida de una solicitud (registro,
revisión, asignación, atención, resolución y cierre) con control de acceso por
rol, cálculo de SLA, evidencias, notificaciones, dashboard, reportes CSV/PDF y el
módulo de administración de catálogos.

Las pruebas funcionales, de aceptación y de usabilidad pasan en su totalidad. Las
pruebas de seguridad de negocio (autorización, IDOR/BOLA, JWT, inyección SQL, CORS
y carga de archivos) no revelaron brechas críticas. El SAST/SCA identificó
**vulnerabilidades de dependencias** (Tomcat embebido, Jackson y react-router) y
**credenciales de desarrollo por defecto** que deben corregirse antes de la entrega
final. La prueba de carga confirma que el sistema sostiene la concurrencia
objetivo con latencia y tasa de error aceptables.

---

## 2. Objetivo

Documentar el plan, la ejecución, los resultados y las evidencias de las pruebas
realizadas sobre el sistema, demostrar el cumplimiento de los requisitos
funcionales y no funcionales del proyecto y dejar un procedimiento reproducible
para volver a ejecutar las pruebas tras nuevos cambios en el código.

---

## 3. Alcance

**Incluido**

- API REST: autenticación, solicitudes, catálogos, administración de catálogos, dashboard, notificaciones, reportes y alertas de SLA.
- Frontend React: carga de la aplicación, rutas, formulario de login y de solicitud, navegación por rol.
- Seguridad estática (SAST), dinámica (DAST) y de reglas de negocio.
- Rendimiento bajo carga y bajo estrés.

**No incluido**

- Funcionalidades aún no integradas en `main` (MFA, envío de correo SMTP, triaje con LLM y límite de intentos de inicio de sesión).
- Pruebas de navegador end-to-end (Playwright/Cypress); el flujo se verificó por API.
- Prueba con múltiples usuarios reales (se aplicó una evaluación heurística de un evaluador).

---

## 4. Entorno de ejecución

| Elemento | Valor |
|---|---|
| Backend | Spring Boot 4.1.1 · Java 17 (Temurin) |
| Frontend | React 19 · Vite 8 |
| Base de datos | MySQL 8 (`bd_servicios_unmsm`) |
| Despliegue evaluado | https://unmsm-platform-service-production.up.railway.app |
| Instancia local | http://localhost:8080 (backend) · http://localhost:5173 (frontend) |
| Datos | Seed de demostración (usuarios, áreas, categorías y prioridades) |

Las pruebas funcionales, de aceptación, de seguridad, de usuario, DAST y de carga
se ejecutaron contra el **despliegue**. La prueba de estrés a alta concurrencia se
ejecutó contra la **instancia local** para no saturar el entorno compartido; esta
distinción se indica en cada resultado.

---

## 5. Tipos de prueba y herramientas

| Tipo | Herramienta | Comando |
|---|---|---|
| Funcionales | Python + `requests` | `python -m qa.funcionales.e2e_api` |
| Aceptación | Python + `requests` | `python -m qa.aceptacion.aceptacion_api` |
| Usuario | Navegador + checklist heurístico | `python -m qa.usuario.run_usabilidad` |
| Seguridad (API) | Python + `requests` | `python -m qa.seguridad.seguridad_api` |
| SAST | Semgrep, Trivy, `npm audit`, detect-secrets | `python -m qa.seguridad.sast.run_sast` |
| DAST | OWASP ZAP | `python -m qa.seguridad.dast.run_dast` |
| Carga | k6 | `k6 run qa/carga/k6/load.js` |
| Estrés | k6 | `k6 run qa/carga/k6/stress.js` |

El orquestador `python -m qa.run_all` ejecuta todas las suites y actualiza la
sección de resultados de este informe.

---

## 6. Resultados

Los resultados de esta sección se generan automáticamente a partir de los archivos
JSON de `qa/resultados/`. Para regenerarlos sin re-ejecutar las pruebas:

```bash
python -m qa.run_all --report-only
```

<!-- RESULTADOS_INICIO -->

- **Total:** 76 casos · **PASS:** 71 · **FAIL:** 5 · **SKIP:** 0
- **Entorno API:** `https://unmsm-platform-service-production.up.railway.app`
- **Entorno frontend:** `https://unmsm-platform-service-production.up.railway.app`
- **Funcionales:** 27/27 PASS
- **Aceptación:** 18/18 PASS
- **Seguridad:** 16/21 PASS
- **Usuario:** 5/5 PASS
- **SAST:** 4/4 PASS
- **DAST:** 1/1 PASS

### Funcionales

**27/27 PASS · 0 FAIL · 0 SKIP** (https://unmsm-platform-service-production.up.railway.app)

| ID | Caso | Resultado | Detalle |
|---|---|---|---|
| F-00 | La API está disponible | ✅ PASS | Actuator /health responde UP |
| F-01 | Login de estudiante, técnico, supervisor y administrador | ✅ PASS | 5/5 sesiones autenticadas (4 roles + segundo estudiante) |
| F-02 | El token identifica al usuario correcto | ✅ PASS | Usuario autenticado: Andrea Mendoza (ESTUDIANTE) |
| F-03 | Catálogos de categorías y prioridades disponibles | ✅ PASS | 5 categorías y 4 prioridades; uso Reserva de ambientes/Media |
| F-04 | Estudiante registra solicitud con evidencia | ✅ PASS | SOL-2026-0008 creada con 1 evidencia y vencimiento 2026-12-15T20:30:54 |
| F-05 | El estudiante ve su solicitud en el listado | ✅ PASS | 1 solicitudes propias; SOL-2026-0008 presente |
| F-06 | Otro estudiante no puede ver una solicitud ajena | ✅ PASS | Otro estudiante recibe HTTP 404 |
| F-07 | Descarga de evidencia con control de acceso | ✅ PASS | Evidencia 4 descargada por el dueño; ajena rechazada (404) |
| F-08 | Supervisor ve la solicitud de su área y los técnicos candidatos | ✅ PASS | Solicitud visible para el supervisor; técnico candidato Pedro Salas (10) |
| F-09 | Supervisor avanza Pendiente → En revisión → Asignado | ✅ PASS | SOL-2026-0008 pasó a Asignado con Pedro Salas |
| F-10 | El técnico ve la solicitud asignada | ✅ PASS | 1 solicitudes asignadas; SOL-2026-0008 presente |
| F-11 | Técnico avanza Asignado → En proceso → Resuelto | ✅ PASS | SOL-2026-0008 pasó a Resuelto |
| F-12 | El estudiante comenta una solicitud resuelta | ✅ PASS | Comentario del estudiante registrado |
| F-13 | El estudiante cierra la solicitud resuelta | ✅ PASS | SOL-2026-0008 cerrada por el estudiante |
| F-14 | El historial conserva la trazabilidad completa | ✅ PASS | 6 movimientos; último estado Cerrado |
| F-15 | Dashboard disponible para los cuatro roles | ✅ PASS | Indicadores disponibles: estudiante=1, tecnico=1, supervisor=1, admin=8 |
| F-16 | Reportes y exportación CSV para supervisor y administrador | ✅ PASS | JSON y CSV disponibles; 5 áreas |
| F-17 | Notificaciones in-app y marcado como leídas | ✅ PASS | 4 notificaciones; 4 no leídas antes de marcar |
| F-18 | Validación de datos incompletos o inexistentes | ✅ PASS | 400/404 esperados: 400, 400, 400 |
| F-19 | Autenticación y autorización por rol | ✅ PASS | 401 sin token y 403 por rol incorrecto |
| F-20 | El SLA se calcula y queda registrado | ✅ PASS | SLA 7 días; vence 2026-12-15 |
| F-21 | No se comenta una solicitud cerrada | ✅ PASS | Comentario en solicitud cerrada rechazado con 409 |
| F-22 | Filtro de reportes por rango de fechas | ✅ PASS | Filtro 2026-11-04..2026-12-04 OK; fecha inválida 400 |
| F-24 | Administrador: CRUD de categorías | ✅ PASS | Categoría QA categoría 20261204-203109 creada, actualizada y eliminada |
| F-25 | Dashboard con indicadores RF-39/RF-40 | ✅ PASS | RF-39/40: total=8, pendientes=0, resueltas=4, %resolución=50.0 |
| F-26 | Endpoints administrativos restringidos | ✅ PASS | Solo ADMINISTRADOR accede a /api/admin/** |
| F-27 | El frontend responde y sirve la aplicación | ✅ PASS | Frontend responde HTTP 200 en https://unmsm-platform-service-production.up.railway.app |

### Aceptación

**18/18 PASS · 0 FAIL · 0 SKIP** (https://unmsm-platform-service-production.up.railway.app)

| ID | Caso | Resultado | Detalle |
|---|---|---|---|
| A-00 | Entorno de aceptación disponible | ✅ PASS | API disponible |
| A-01 | HU-01 · Inicio de sesión con credenciales válidas | ✅ PASS | Credenciales válidas para los cinco usuarios de prueba |
| A-02 | HU-01 · Credenciales inválidas y cuenta inactiva | ✅ PASS | 401 para credenciales inválidas y 403 para cuenta inactiva |
| A-03 | HU-02 · Autenticación JWT obligatoria | ✅ PASS | JWT válido identifica al usuario; sin token responde 401 |
| A-04 | HU-04 · Catálogos disponibles para registrar | ✅ PASS | Categoría Reserva de ambientes y prioridad Media disponibles |
| A-05 | HU-04 · Registro de solicitud con datos válidos | ✅ PASS | SOL-2026-0009 registrada en estado Pendiente |
| A-06 | HU-05 · Adjuntar y descargar evidencias | ✅ PASS | Evidencia aceptacion.png descargada (68 bytes) |
| A-07 | HU-08 · Control de acceso por propietario | ✅ PASS | El segundo estudiante no accede al detalle ni a la evidencia |
| A-08 | HU-09/HU-10 · Supervisor revisa y asigna | ✅ PASS | Asignada a Pedro Salas |
| A-09 | HU-11/HU-12 · Técnico atiende y resuelve | ✅ PASS | Técnico inicia y resuelve la solicitud |
| A-10 | HU-13 · Estudiante cierra la solicitud | ✅ PASS | Estudiante cierra; 6 movimientos en historial |
| A-11 | HU-16/RF-28 · Plazo SLA calculado | ✅ PASS | Vencimiento 2026-12-15 calculado desde 2026-12-04 |
| A-12 | HU-21 · Alertas y consolidado de SLA | ✅ PASS | Evaluación SLA y consolidado ejecutados ({'revisadas': 4, 'enRiesgo': 0, 'vencidas': 4, 'alertasEmitidas': 0}, {'enviados': 0}) |
| A-13 | HU-23/HU-24 · Reportes y exportación CSV | ✅ PASS | Reporte JSON con 9 solicitudes y CSV exportado |
| A-14 | RF-39/RF-40 · Dashboard por rol | ✅ PASS | Dashboard disponible para los cuatro roles |
| A-15 | RNF-14 · Autorización por rol | ✅ PASS | Matriz de roles aplicada en endpoints restringidos |
| A-16 | Módulo administración · CRUD de catálogos | ✅ PASS | CRUD de categoría QA aceptación 203136 verificado |
| A-17 | RF-39/RF-40 · Dashboard con indicadores completos | ✅ PASS | Indicadores RF-39/40 presentes (total=9, resueltas=5) |

### Seguridad

**16/21 PASS · 5 FAIL · 0 SKIP** (https://unmsm-platform-service-production.up.railway.app)

| ID | Caso | Resultado | Detalle |
|---|---|---|---|
| S-00 | Entorno de seguridad disponible | ✅ PASS | API disponible para las pruebas de seguridad |
| S-01 | Sesiones de los seis usuarios de prueba | ✅ PASS | Seis sesiones de prueba autenticadas |
| S-02 | TLS y HSTS en el entorno HTTPS | ❌ FAIL | AssertionError: Falta Strict-Transport-Security en HTTPS |
| S-03 | Cabeceras de seguridad HTTP | ❌ FAIL | AssertionError: Faltan cabeceras: content-security-policy, referrer-policy |
| S-04 | Acceso sin token rechazado | ✅ PASS | Endpoints privados responden 401 sin token |
| S-05 | JWT manipulado o inválido rechazado | ✅ PASS | Tokens manipulados, alg=none y basura rechazados con 401 |
| S-06 | No hay enumeración de usuarios en login | ✅ PASS | Mismo código y mensaje para usuario inexistente y contraseña incorrecta |
| S-07 | Límite de intentos de inicio de sesión | ❌ FAIL | AssertionError: Sin límite de intentos; códigos=[401, 401, 401, 401, 401, 401, 401, 401, 401, 401, 401, 401] |
| S-08 | Matriz de autorización por rol | ✅ PASS | 12 combinaciones rol/recurso verificadas |
| S-09 | IDOR/BOLA en solicitud y evidencia | ✅ PASS | SOL-2026-0013: dueño/admin sí; otro estudiante, supervisor de otra área y técnico no asignado no |
| S-10 | Intento de inyección SQL en login, filtros y rutas | ✅ PASS | Payloads SQLi rechazados sin error 500 |
| S-11 | Manejo de payload XSS almacenado | ✅ PASS | El API devuelve JSON; el escape visual debe verificarse en el frontend (React) |
| S-12 | Path traversal en descarga de evidencias | ✅ PASS | Rutas de evidencia con ../ o identificadores inválidos rechazadas |
| S-13 | CORS restringido al origen de la aplicación | ✅ PASS | Origen malicioso rechazado; https://unmsm-platform-service-production.up.railway.app permitido |
| S-14 | Actuator protegido salvo health/info | ✅ PASS | Health público; metrics/prometheus solo con rol ADMINISTRADOR |
| S-14b | Accept no soportado responde 406, no 500 | ❌ FAIL | AssertionError: Accept no soportado devolvió HTTP 500 (esperado 406) |
| S-15 | Exposición de documentación OpenAPI | ✅ PASS | OpenAPI público (documentado como riesgo aceptado en producción) |
| S-16 | Manejo seguro de errores y métodos | ✅ PASS | JSON malformado 400; método no permitido 401; sin stacktrace |
| S-17 | Validación de archivos adjuntos | ❌ FAIL | AssertionError: Archivo vacío: HTTP 201 |
| S-18 | No exposición de contraseñas o hashes | ✅ PASS | La respuesta de login no incluye contraseña ni hash |
| S-19 | Endpoints administrativos protegidos | ✅ PASS | Endpoints /api/admin/** restringidos a ADMINISTRADOR |

### Usuario

**5/5 PASS · 0 FAIL · 0 SKIP** (https://unmsm-platform-service-production.up.railway.app)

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
| SAST-01 | Semgrep sobre backend y frontend | ✅ PASS | 0 hallazgos, 0 errores de reglas |
| SAST-02 | Trivy sobre el repositorio | ✅ PASS | 21 vulnerabilidades (4 críticas, 12 altas), 0 secretos, 1 misconfiguración |
| SAST-03 | npm audit del frontend | ✅ PASS | 11 vulnerabilidades: critical=1, high=1, moderate=9, low=0 |
| SAST-04 | detect-secrets sobre el repositorio | ✅ PASS | 8 posibles secretos en 6 archivos |

### DAST

**1/1 PASS · 0 FAIL · 0 SKIP** (https://unmsm-platform-service-production.up.railway.app)

| ID | Caso | Resultado | Detalle |
|---|---|---|---|
| DAST-01 | Escaneo activo con OWASP ZAP | ✅ PASS | 14 alerts: High=0, Medium=1, Low=1, Informational=12 |

### Carga y estrés (k6)

- **Carga** (`https://unmsm-platform-service-production.up.railway.app`): 17065 peticiones, 0% fallidas, p95 374 ms, throughput 94.04 req/s, máx. 35 VUs.
- **Estrés** (`http://localhost:8080`): 97663 peticiones, 0% fallidas, p95 127 ms, p99 0 ms, máx. 300 VUs.


<!-- RESULTADOS_FIN -->

---

## 7. Hallazgos

### 7.1 Seguridad de la API

| ID | Severidad | Descripción | Recomendación |
|---|---|---|---|
| SEC-01 | Alta | No existe límite de intentos de inicio de sesión: doce intentos fallidos consecutivos responden siempre 401 y nunca 429. | Implementar bloqueo/retardo por intentos fallidos y re-ejecutar el caso S-07. |
| SEC-02 | Media | La API no emite las cabeceras `Content-Security-Policy` ni `Referrer-Policy`. | Configurarlas en el servidor o en el proxy del despliegue. |
| SEC-03 | Media | `GET /actuator/prometheus` con `Accept: application/json` devuelve 500 en lugar de 406. | Mapear `HttpMediaTypeNotAcceptableException` a 406 en el `GlobalExceptionHandler`. |
| SEC-04 | Baja | Se acepta un archivo de evidencia vacío (0 bytes) y queda registrado. | Rechazar archivos vacíos en `SolicitudService`. |
| SEC-05 | Baja | La documentación OpenAPI y Swagger es accesible sin autenticación. | Aceptable en desarrollo; deshabilitar o restringir en producción. |
| SEC-06 | Baja | El despliegue no emite la cabecera `Strict-Transport-Security` (HSTS). | Habilitar HSTS en el proxy de borde del despliegue. |

### 7.2 SAST / SCA

| ID | Severidad | Descripción | Recomendación |
|---|---|---|---|
| SAST-01 | Alta | `application.properties` define un `JWT_SECRET` por defecto (línea 39) y credenciales de desarrollo (`DB_PASSWORD:root`, `DEMO_PASSWORD:SanMarcos2026`). | El perfil `prod` ya exige estas variables; eliminar los valores por defecto o generarlos por entorno. |
| SAST-02 | Crítica | Trivy detecta 4 CVEs críticos en `tomcat-embed-core 11.0.24` (CVE-2026-65182, -65637, -65905, -68525) y CVEs altos en Jackson (`jackson-core`/`jackson-databind`) y en `react-router`. | Actualizar Spring Boot/Jackson a una versión parcheada y `react-router` a 7.18.5 o superior. |
| SAST-03 | Crítica | `npm audit` detecta `cross-spawn` (inyección de comandos en Windows, critical y high) y `react-router` (prototype pollution, high). | Ejecutar `npm audit fix` o actualizar las dependencias a las versiones corregidas. |
| SAST-04 | Media | Las imágenes Docker ejecutan como usuario `root` (regla Trivy DS-0002). | Definir un usuario no privilegiado en `backend/Dockerfile` y `frontend/Dockerfile`. |

Los secretos señalados por `detect-secrets` son, en su mayoría, falsos positivos
(la palabra «Secretaría», la cadena «JWT» en documentación y el nombre de las
variables `JWT_SECRET`/`DB_PASSWORD`). Los únicos secretos reales son los
indicados en SAST-01.

### 7.3 DAST

El escaneo activo con OWASP ZAP sobre el despliegue (importando el contrato
OpenAPI) reportó 14 alertas: 1 de severidad media, 1 baja y 12 informativas. La
alerta media corresponde a «Spring Actuator Information Leak» en
`/actuator/health` (expone el estado de liveness/readiness, necesario para las
probes del despliegue). La alerta baja corresponde a la ausencia de HSTS. El
detalle completo está en `qa/resultados/dast/zap-alerts.json`.

El alcance de ZAP sobre una API JSON es menor que sobre una aplicación con HTML;
la cobertura de las reglas de negocio (autorización, IDOR, JWT, CORS y carga de
archivos) se garantiza con la suite de seguridad de la sección 7.1.

### 7.4 Usabilidad

La evaluación heurística de Nielsen (un evaluador) no encontró defectos
bloqueantes. Los hallazgos son menores:

| ID | Severidad | Descripción | Recomendación |
|---|---|---|---|
| UX-01 | Baja | No hay ayuda contextual en las pantallas complejas (reportes). | Agregar tooltips o enlaces al manual. |
| UX-02 | Baja | No hay atajos de teclado para usuarios frecuentes. | Priorizar el flujo por teclado en los listados. |
| UX-03 | Media | La exigencia de ubicación depende de la categoría y puede confundir al estudiante. | Mostrar la regla junto al selector de categoría. |

---

## 8. Cobertura de requisitos

| HU/RF | Descripción | Evidencia |
|---|---|---|
| HU-01, RF-01..03 | Inicio de sesión, roles y JWT | F-01/F-02, A-01/A-02/A-03 |
| HU-02 | Autenticación y autorización | S-04/S-05/S-08 |
| HU-04, RF-11 | Registro de solicitud y validación | F-04/F-18, A-05 |
| HU-05, RF-12 | Evidencias (adjuntar y descargar) | F-04/F-07, A-06, S-17 |
| HU-08, RNF-14 | Acceso por propietario, área y rol | F-06, A-07, S-09 |
| HU-09..13 | Máquina de estados | F-09/F-11/F-13, A-08/A-09/A-10 |
| HU-16, RF-27/RF-28 | Cálculo de SLA | F-20, A-11 |
| HU-21 | Alertas y consolidado de SLA | A-12 |
| HU-23/HU-24 | Reportes y exportación CSV | F-16/F-22, A-13 |
| RF-39/RF-40 | Dashboard por rol con indicadores | F-25, A-14/A-17 |
| Módulo 5 (Administración) | CRUD de categorías, prioridades, estados y áreas | F-24/F-26, A-16, S-19 |
| RNF | Seguridad (OWASP, JWT, CORS, carga) | S-*, SAST, DAST |

---

## 9. Conclusiones

1. El sistema cumple funcionalmente el flujo completo de gestión de solicitudes con control de acceso por rol.
2. El módulo de administración de catálogos y el dashboard con indicadores RF-39/RF-40 operan correctamente y quedan restringidos al rol ADMINISTRADOR.
3. La seguridad de negocio es sólida; no se encontraron brechas críticas en la lógica de autorización ni en la manipulación de tokens.
4. El SAST/SCA revela deuda de dependencias (Tomcat, Jackson, react-router) y secretos por defecto que deben corregirse antes de la entrega.
5. El rendimiento es adecuado para la escala de demostración; no se observaron errores bajo carga.

---

## 10. Limitaciones

- La prueba de usuario fue realizada por un único evaluador mediante heurística y recorrido, no por usuarios reales.
- La prueba de estrés se ejecutó contra la instancia local; sus valores no representan el despliegue de Railway.
- El escaneo DAST sobre una API JSON tiene menor alcance que sobre una aplicación con HTML.
- Las funcionalidades aún no integradas (MFA, SMTP, LLM y límite de intentos) deberán re-ejecutarse tras su incorporación.

---

## 11. Ejecución manual de las pruebas

### 11.1 Requisitos

- Java 17, Node.js 20+, Python 3.11+ con las dependencias `requests` y `zaproxy`.
- MySQL 8 en `localhost:3306` (o un entorno equivalente).
- Backend y frontend levantados según el README del proyecto.
- Herramientas opcionales según la prueba: k6, Trivy, Semgrep y OWASP ZAP.

### 11.2 Preparación

```bash
cd backend && ./mvnw -DskipTests package && java -jar target/platform-0.0.1-SNAPSHOT.jar
# En otra terminal
cd frontend && npm install && npm run dev
```

### 11.3 Ejecución de cada prueba

```bash
# 1. Funcionales
python -m qa.funcionales.e2e_api

# 2. Aceptación
python -m qa.aceptacion.aceptacion_api

# 3. Usuario
python -m qa.usuario.run_usabilidad

# 4. Seguridad de la API
python -m qa.seguridad.seguridad_api

# 5. SAST
python -m qa.seguridad.sast.run_sast

# 6. DAST
python -m qa.seguridad.dast.run_dast --max-minutes 5

# 7. Carga
k6 run qa/carga/k6/load.js

# 8. Estrés
k6 run qa/carga/k6/stress.js
```

### 11.4 Contra el despliegue

```powershell
$env:BASE_URL="https://unmsm-platform-service-production.up.railway.app"
$env:FRONTEND_URL="https://unmsm-platform-service-production.up.railway.app"
python -m qa.run_all
```

Cada script acepta también los argumentos `--base-url` y `--frontend-url`. Los
resultados quedan en `qa/resultados/*.json`.

### 11.5 Captura de evidencias

1. Ejecutar la prueba y conservar la salida de consola.
2. Conservar los archivos `qa/resultados/*.json` y los reportes generados (ZAP, cobertura).
3. Tomar capturas de pantalla de cada paso del guion de usuario y guardarlas en `docs/fase-4/evidencias/`.
4. Registrar el commit, la fecha y el entorno en la cabecera de este informe.

---

## 12. Re-ejecución tras cambios en el código

1. Obtener la última versión (`git pull`) y compilar el backend (sección 11.2).
2. Re-ejecutar la suite completa o la parte afectada (sección 11.3).
3. Ejecutar `python -m qa.run_all --report-only` para regenerar la sección 6 con los resultados más recientes.
4. Revisar los nuevos resultados con estado FAIL en la sección 6 y documentarlos en la sección 7.
5. Actualizar el commit y la fecha de la cabecera.

Cuando cambie el flujo de autenticación o el contrato de la API, se actualizan los
usuarios en `qa/common/config.py` y los helpers de autenticación en
`qa/common/api_client.py`.

---

## 13. Anexos

| Recurso | Ubicación |
|---|---|
| Suite de pruebas | `qa/` (README en `qa/README.md`) |
| Resultados (JSON) | `qa/resultados/` |
| Guion de prueba de usuario | `qa/usuario/guion_prueba_usuario.md` |
| Evaluación heurística | `qa/usuario/checklist_heuristica.md` |
| Pruebas unitarias e integración de fases previas | `PRUEBAS.md` |
| Registro de uso de IA | `docs/registro-uso-ia.md` |
