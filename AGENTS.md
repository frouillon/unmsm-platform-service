# Instrucciones para agentes de IA

> [!CAUTION]
> ## ⚠️ ANTES DE TERMINAR CUALQUIER TAREA, LEE ESTO ⚠️
>
> Este repositorio es un trabajo universitario. Los **manuales en `docs/manuales/` son parte del entregable** y el
> equipo no tiene tiempo de actualizarlos a mano después de cada cambio. **Tú lo haces, en la misma tarea.**
>
> **REGLA 1 — Pantallas → manuales con capturas.** Si agregaste o cambiaste una pantalla, una ruta, el menú lateral,
> un formulario, un filtro, un indicador o un mensaje que ve el usuario, **actualiza
> `docs/manuales/Manual_de_Usuario.docx` con los pasos y con capturas nuevas** de esas pantallas.
> Si cambiaste endpoints, módulos, variables de entorno o despliegue, actualiza también
> `docs/manuales/Manual_Tecnico.docx`.
>
> **REGLA 2 — Registro de uso de IA.** Agrega **siempre** una fila nueva al final de la tabla de
> `docs/registro-uso-ia.md` describiendo lo que hiciste (fecha, herramienta, integrante responsable, tarea, resultado
> y cómo se verificó). Pregúntale al integrante su nombre si no lo sabes.
>
> **No des la tarea por terminada sin cumplir ambas reglas.** Si no puedes tomar capturas (no tienes navegador o
> no puedes levantar la app), **no lo omitas en silencio**: díselo al integrante con claridad al final de tu respuesta,
> indica qué pantallas quedaron sin captura y anótalo en la fila del registro de IA y en la descripción del PR.

Cómo hacerlo (convenciones de capturas, cómo editar los `.docx` sin romper el formato, checklist):
**[`docs/manuales/LEEME.md`](docs/manuales/LEEME.md)**. Léelo antes de tocar los manuales.

## Datos del proyecto

- **San Marcos Servicios** (UNMSM): registro y seguimiento de solicitudes de servicios universitarios.
- `backend/`: Java 17 + Spring Boot (`./mvnw test`). `frontend/`: React + Vite + Tailwind (`npm run lint`, `npm test`, `npm run build`).
- Rutas de pantallas: `frontend/src/app/router.tsx`. Menú por rol: `frontend/src/features/shell/navigation.ts`.
- Usuarios y catálogos de demostración: `backend/src/main/java/gs/unmsm/platform/common/seed/DataSeeder.java`.
- Documentación de la API: `docs/fase-3/api/` (mantener sincronizada si cambian endpoints).
- Todo el texto de la aplicación y de la documentación está en español.

## Al terminar

Revisa este checklist y menciónalo en tu resumen final:

- [ ] Manual de Usuario actualizado con capturas (si cambió alguna pantalla).
- [ ] Manual Técnico actualizado (si cambió API, configuración, módulos o despliegue).
- [ ] Fila nueva en `docs/registro-uso-ia.md`.
- [ ] Pruebas y lint del backend/frontend pasan.
