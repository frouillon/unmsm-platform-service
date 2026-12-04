import http from "k6/http";

export function baseUrl() {
  return __ENV.BASE_URL || "http://localhost:8080";
}

export function authHeaders(token) {
  return { headers: { Authorization: `Bearer ${token}` } };
}

export function login(base, correo, password) {
  const res = http.post(
    `${base}/api/auth/login`,
    JSON.stringify({ correo, password }),
    { headers: { "Content-Type": "application/json" } }
  );
  if (res.status !== 200) {
    throw new Error(`login falló para ${correo}: HTTP ${res.status}`);
  }
  return res.json().token;
}
