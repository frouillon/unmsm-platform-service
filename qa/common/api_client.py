"""Cliente HTTP mínimo para la API de San Marcos Servicios."""

from __future__ import annotations

import base64
import json
from typing import Any

import requests

from .config import TIMEOUT


class ApiError(RuntimeError):
    def __init__(self, method: str, url: str, status: int, body: str):
        self.method = method
        self.url = url
        self.status = status
        self.body = body
        super().__init__(f"{method} {url} -> HTTP {status}: {body[:800]}")


class ApiClient:
    def __init__(self, base_url: str, token: str | None = None, timeout: int = TIMEOUT):
        self.base_url = base_url.rstrip("/")
        self.token = token
        self.timeout = timeout
        self.session = requests.Session()

    # ------------------------------------------------------------------ HTTP
    def _headers(self, extra: dict[str, str] | None = None) -> dict[str, str]:
        headers = {"Accept": "application/json"}
        if self.token:
            headers["Authorization"] = f"Bearer {self.token}"
        if extra:
            headers.update(extra)
        return headers

    def request(
        self,
        method: str,
        path: str,
        *,
        expected: set[int] | None = None,
        **kwargs: Any,
    ) -> requests.Response:
        url = path if path.startswith("http") else f"{self.base_url}{path}"
        kwargs.setdefault("timeout", self.timeout)
        headers = self._headers(kwargs.pop("headers", None))
        response = self.session.request(method, url, headers=headers, **kwargs)
        if expected is not None and response.status_code not in expected:
            raise ApiError(method, url, response.status_code, response.text)
        return response

    def get(self, path: str, **kwargs: Any) -> requests.Response:
        return self.request("GET", path, **kwargs)

    def post(self, path: str, **kwargs: Any) -> requests.Response:
        return self.request("POST", path, **kwargs)

    def post_json(self, path: str, payload: Any, **kwargs: Any) -> requests.Response:
        return self.post(path, json=payload, **kwargs)

    def put_json(self, path: str, payload: Any, **kwargs: Any) -> requests.Response:
        return self.request("PUT", path, json=payload, **kwargs)

    def delete(self, path: str, **kwargs: Any) -> requests.Response:
        return self.request("DELETE", path, **kwargs)

    def post_multipart(
        self,
        path: str,
        solicitud: dict[str, Any],
        evidencias: list[tuple[str, bytes, str]] | None = None,
        **kwargs: Any,
    ) -> requests.Response:
        # requests exige una lista de tuplas cuando hay varias partes con el
        # mismo nombre de campo (por ejemplo, varias evidencias).
        files: list[tuple[str, tuple[Any, ...]]] = [
            ("solicitud", (None, json.dumps(solicitud), "application/json")),
        ]
        for evidencia in evidencias or []:
            files.append(("evidencias", evidencia))
        return self.post(path, files=files, **kwargs)

    # --------------------------------------------------------------- helpers
    def json(self, method: str, path: str, **kwargs: Any) -> Any:
        response = self.request(method, path, **kwargs)
        try:
            return response.json()
        except ValueError as exc:  # pragma: no cover - respuesta no JSON
            raise ApiError(method, path, response.status_code, response.text) from exc

    def login(self, correo: str, password: str) -> dict[str, Any]:
        response = self.post_json(
            "/api/auth/login",
            {"correo": correo, "password": password},
            expected={200},
        )
        data = response.json()
        self.token = data["token"]
        return data

    def me(self) -> dict[str, Any]:
        return self.json("GET", "/api/auth/me", expected={200})

    def health(self) -> dict[str, Any]:
        return self.json("GET", "/actuator/health", expected={200})


def login_client(base_url: str, correo: str, password: str) -> tuple[ApiClient, dict[str, Any]]:
    client = ApiClient(base_url)
    data = client.login(correo, password)
    return client, data


def tiny_png() -> bytes:
    """PNG 1x1 válido para probar la carga de evidencias."""
    return base64.b64decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk"
        "+A8AAQUBAScY42YAAAAASUVORK5CYII="
    )
