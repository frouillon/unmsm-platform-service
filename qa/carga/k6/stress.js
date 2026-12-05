import http from "k6/http";
import { check, sleep } from "k6";
import { baseUrl, authHeaders, login } from "./helpers.js";

export const options = {
  scenarios: {
    estres: {
      executor: "ramping-vus",
      exec: "estres",
      startVUs: 0,
      stages: [
        { duration: "1m", target: 50 },
        { duration: "1m", target: 100 },
        { duration: "1m", target: 200 },
        { duration: "1m", target: 300 },
        { duration: "30s", target: 0 },
      ],
    },
  },
  thresholds: {},
};

export function setup() {
  const base = baseUrl();
  const token = login(
    base,
    __ENV.QA_ESTUDIANTE || "andrea.mendoza@unmsm.edu.pe",
    __ENV.DEMO_PASSWORD || "SanMarcos2026"
  );
  return { base, token };
}

export function estres(data) {
  const { base, token } = data;
  const res = http.batch([
    ["GET", `${base}/api/solicitudes/mias`, null, authHeaders(token)],
    ["GET", `${base}/api/dashboard`, null, authHeaders(token)],
    ["GET", `${base}/api/catalogos/categorias`, null, authHeaders(token)],
  ]);
  check(res, { "respuestas 200": (r) => r.every((x) => x.status === 200) });
  sleep(1);
}

export function handleSummary(data) {
  const resumen = {
    base_url: baseUrl(),
    vus_max: data.metrics.vus_max?.values?.value ?? 0,
    peticiones: data.metrics.http_reqs?.values?.count ?? 0,
    fallidas_rate: data.metrics.http_req_failed?.values?.rate ?? 0,
    duracion_p95_ms: data.metrics.http_req_duration?.values?.["p(95)"] ?? 0,
    duracion_p99_ms: data.metrics.http_req_duration?.values?.["p(99)"] ?? 0,
    throughput_rps: data.metrics.http_reqs?.values?.rate ?? 0,
    iteraciones: data.metrics.iterations?.values?.count ?? 0,
  };
  return {
    "qa/resultados/carga/stress-summary.json": JSON.stringify(resumen, null, 2),
    stdout: `stress: ${JSON.stringify(resumen)}\n`,
  };
}
