# Guion de prueba de usuario (para un evaluador)

Este guion permite ejecutar una **prueba de usuario de un solo evaluador**
(recorrido cognitivo). No sustituye una prueba con varios usuarios reales, pero
sirve para detectar problemas evidentes de usabilidad y dejar evidencia
reproducible. Cada tarea se hace en el navegador, con el backend levantado.

## Preparación

1. Abre `FRONTEND_URL` (local: http://localhost:5173; desplegado: la URL de Railway).
2. Ten a mano estas credenciales de demostración:

| Rol | Correo | Contraseña |
|---|---|---|
| Estudiante | andrea.mendoza@unmsm.edu.pe | SanMarcos2026 |
| Supervisor | lucia.ramos@unmsm.edu.pe | SanMarcos2026 |
| Técnico | pedro.salas@unmsm.edu.pe | SanMarcos2026 |
| Administrador | marcos.vidal@unmsm.edu.pe | SanMarcos2026 |

## Tareas

| # | Tarea | Resultado esperado |
|---|---|---|
| U-01 | Iniciar sesión con un correo sin `@unmsm.edu.pe`. | Mensaje de error claro y el campo queda marcado. |
| U-02 | Iniciar sesión con el estudiante. | Se redirige a su panel y ve el menú de "Nueva solicitud". |
| U-03 | Crear una solicitud sin completar la descripción. | No se envía; el formulario marca los campos con error y enfoca el primero. |
| U-04 | Crear una solicitud válida con una evidencia PNG. | Confirmación con el código `SOL-…` generado. |
| U-05 | Buscar la solicitud creada en el listado. | Aparece con su estado "Pendiente" y el plazo de vencimiento. |
| U-06 | Como supervisor, asignar la solicitud a un técnico. | La solicitud pasa a "Asignado" y muestra el técnico. |
| U-07 | Como técnico, resolver la solicitud con una nota. | Pasa a "Resuelto" y se exige la nota técnica. |
| U-08 | Como estudiante, cerrar la solicitud resuelta. | Pasa a "Cerrado" y deja de admitir comentarios. |
| U-09 | Abrir el dashboard. | Se ven totales y distribuciones según el rol. |
| U-10 | Cerrar sesión (si existe) e intentar entrar a una ruta protegida. | El sistema redirige al inicio de sesión. |

## Cómo registrar el resultado

Para cada tarea anota: **realizada (sí/no)**, **tiempo aproximado**, **dificultad
encontrada** y **una captura de pantalla** (guárdala en `docs/fase-4/evidencias/`).
Vuelca los resultados en `qa/usuario/resultados.csv`.
