import http from "k6/http";
import { check, sleep } from "k6";
import { baseUrl, authHeaders, login } from "./helpers.js";

export const options = {
  vus: 1,
  iterations: 10,
  thresholds: { http_req_failed: ["rate<0.01"] },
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

export default function (data) {
  const { base, token } = data;
  const res = http.get(`${base}/api/solicitudes/mias`, authHeaders(token));
  check(res, { "200": (r) => r.status === 200 });
  sleep(0.5);
}

export function handleSummary(data) {
  const resumen = {
    peticiones: data.metrics.http_reqs?.values?.count ?? 0,
    fallidas_rate: data.metrics.http_req_failed?.values?.rate ?? 0,
    duracion_p95_ms: data.metrics.http_req_duration?.values?.["p(95)"] ?? 0,
  };
  return {
    "qa/resultados/carga/smoke-summary.json": JSON.stringify(resumen, null, 2),
    stdout: `smoke: ${JSON.stringify(resumen)}\n`,
  };
}
