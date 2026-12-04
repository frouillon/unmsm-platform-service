"""Configuración central de la suite de pruebas.

Todo se puede sobrescribir con variables de entorno para poder ejecutar la
misma suite contra local, contra el despliegue de Railway o contra cualquier
otro entorno de demostración.
"""

from __future__ import annotations

import os

BASE_URL = os.getenv("BASE_URL", "http://localhost:8080").rstrip("/")
FRONTEND_URL = os.getenv("FRONTEND_URL", "http://localhost:5173").rstrip("/")
DEPLOYED_URL = os.getenv(
    "DEPLOYED_URL",
    "https://unmsm-platform-service-production.up.railway.app",
).rstrip("/")

DEMO_PASSWORD = os.getenv("DEMO_PASSWORD", "SanMarcos2026")
TEAM_PASSWORD = os.getenv("TEAM_PASSWORD", "unmsm")

# Usuarios del DataSeeder. Si el entorno usa otros usuarios, se pueden cambiar
# por variables de entorno o editando este diccionario.
USERS = {
    "estudiante": {
        "correo": os.getenv("QA_ESTUDIANTE", "andrea.mendoza@unmsm.edu.pe"),
        "password": DEMO_PASSWORD,
    },
    "estudiante2": {
        "correo": os.getenv("QA_ESTUDIANTE2", "luis.paredes@unmsm.edu.pe"),
        "password": DEMO_PASSWORD,
    },
    "tecnico": {
        "correo": os.getenv("QA_TECNICO", "pedro.salas@unmsm.edu.pe"),
        "password": DEMO_PASSWORD,
    },
    "tecnico2": {
        "correo": os.getenv("QA_TECNICO2", "carlos.quispe@unmsm.edu.pe"),
        "password": DEMO_PASSWORD,
    },
    "supervisor": {
        "correo": os.getenv("QA_SUPERVISOR", "lucia.ramos@unmsm.edu.pe"),
        "password": DEMO_PASSWORD,
    },
    "admin": {
        "correo": os.getenv("QA_ADMIN", "marcos.vidal@unmsm.edu.pe"),
        "password": DEMO_PASSWORD,
    },
}

# Nombres de catálogo que usa la suite. Se buscan por nombre para no depender
# de los identificadores autogenerados por la base de datos.
CATEGORIA = os.getenv("QA_CATEGORIA", "Reserva de ambientes")
PRIORIDAD = os.getenv("QA_PRIORIDAD", "Media")
TECNICO_ASIGNADO = os.getenv("QA_TECNICO_NOMBRE", "Pedro Salas")

TIMEOUT = int(os.getenv("QA_TIMEOUT", "30"))
