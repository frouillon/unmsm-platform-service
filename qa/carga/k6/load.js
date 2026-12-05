import http from "k6/http";
import { check, sleep } from "k6";
import { baseUrl, authHeaders, login } from "./helpers.js";

export const options = {
  scenarios: {
    lectura: {
      executor: "ramping-vus",
      exec: "lectura",
      startVUs: 0,
      stages: [
        { duration: "30s", target: 30 },
        { duration: "2m", target: 30 },
        { duration: "30s", target: 0 },
      ],
    },
    autenticacion: {
      executor: "constant-vus",
      exec: "autenticacion",
      vus: 5,
      duration: "2m",
    },
  },
  thresholds: {
    http_req_failed: ["rate<0.01"],
    "http_req_duration{scenario:lectura}": ["p(95)<1000"],
  },
};

export function setup() {
  const base = baseUrl();
  const correo = __ENV.QA_ESTUDIANTE || "andrea.mendoza@unmsm.edu.pe";
  const password = __ENV.DEMO_PASSWORD || "SanMarcos2026";
  const token = login(base, correo, password);

  const mias = http.get(`${base}/api/solicitudes/mias`, authHeaders(token));
  let codigo = null;
  if (mias.status === 200 && mias.json().length > 0) {
    codigo = mias.json()[0].codigo;
  }
  return { base, token, codigo };
}

export function lectura(data) {
  const { base, token, codigo } = data;
  const h = authHeaders(token);
  const requests = [
    ["GET", `${base}/api/solicitudes/mias`, null, h],
    ["GET", `${base}/api/dashboard`, null, h],
    ["GET", `${base}/api/catalogos/categorias`, null, h],
    ["GET", `${base}/api/notificaciones`, null, h],
  ];
  if (codigo) {
    requests.push(["GET", `${base}/api/solicitudes/${codigo}`, null, h]);
  }
  const res = http.batch(requests);
  check(res, { "respuestas 200": (r) => r.every((x) => x.status === 200) });
  sleep(1);
}

export function autenticacion(data) {
  const { base } = data;
  const correo = __ENV.QA_ESTUDIANTE || "andrea.mendoza@unmsm.edu.pe";
  const password = __ENV.DEMO_PASSWORD || "SanMarcos2026";
  const res = http.post(
    `${base}/api/auth/login`,
    JSON.stringify({ correo, password }),
    { headers: { "Content-Type": "application/json" } }
  );
  check(res, { "login 200": (r) => r.status === 200 });
  sleep(2);
}

export function handleSummary(data) {
  const resumen = {
    base_url: baseUrl(),
    metricas: {
      peticiones: data.metrics.http_reqs?.values?.count ?? 0,
      fallidas: data.metrics.http_req_failed?.values?.rate ?? 0,
      duracion_p95_ms: data.metrics.http_req_duration?.values?.["p(95)"] ?? 0,
      duracion_p99_ms: data.metrics.http_req_duration?.values?.["p(99)"] ?? 0,
      throughput_rps:
        data.metrics.http_reqs?.values?.rate ?? 0,
      vus_max: data.metrics.vus_max?.values?.value ?? 0,
    },
  };
  return {
    "qa/resultados/carga/load-summary.json": JSON.stringify(resumen, null, 2),
    stdout: `load: ${JSON.stringify(resumen.metricas)}\n`,
  };
}
