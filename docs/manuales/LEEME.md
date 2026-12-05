# Manuales del proyecto

> [!IMPORTANT]
> **Si tu cambio agrega o modifica una pantalla, estos manuales se actualizan en el mismo pull request.**
> Un PR que cambia la interfaz y no toca `docs/manuales/` está incompleto.

| Archivo | Qué contiene | Quién lo lee |
|---|---|---|
| [`Manual_de_Usuario.docx`](./Manual_de_Usuario.docx) | Uso de cada pantalla, paso a paso y por rol, con capturas. | Estudiantes, supervisores, técnicos y administradores. |
| [`Manual_Tecnico.docx`](./Manual_Tecnico.docx) | Arquitectura, instalación, configuración, API, procesos programados, observabilidad, despliegue. | Equipo de desarrollo y quien opera la plataforma. |

## Cuándo hay que actualizarlos

| Si tu cambio… | Actualiza |
|---|---|
| Agrega una pantalla o ruta nueva (`frontend/src/app/router.tsx`) | Manual de Usuario: sección nueva dentro del rol que la usa, con pasos numerados **y captura**. |
| Cambia una pantalla existente (campos, filtros, botones, indicadores, mensajes) | Manual de Usuario: corrige los pasos y **reemplaza la captura**. |
| Cambia el menú lateral (`frontend/src/features/shell/navigation.ts`) | Manual de Usuario: la frase «Desde tu menú lateral…» del rol y, si aplica, la tabla de roles. |
| Cambia permisos de un rol o una regla de negocio visible | Manual de Usuario: tabla «Roles y permisos» y la sección afectada. |
| Agrega o cambia endpoints, módulos, variables de entorno, procesos programados o despliegue | Manual Técnico: secciones 2.1, 4.2, 5 y la que corresponda. |
| Mueve secciones o cambia mucho el largo | El índice de ambos manuales (los números de página se escriben a mano). |

Y en **todos** los casos en que se haya trabajado con un asistente de IA: agregar una fila en
[`docs/registro-uso-ia.md`](../registro-uso-ia.md) (ver más abajo).

## Cómo tomar las capturas

Las capturas tienen que verse igual que las que ya están en el manual:

1. Levanta la aplicación con datos de demostración: `docker compose up --build` (o backend + frontend en local) con `SEED_ENABLED=true`.
2. Inicia sesión con el usuario de demostración del rol (ver `backend/.../common/seed/DataSeeder.java`; el correo es
   `nombre.apellido@unmsm.edu.pe` sin tildes). Ejemplos: Supervisor `ronald.munayco@unmsm.edu.pe`, Administrador
   `diego.guzman@unmsm.edu.pe`, Estudiante `max.astuhuaman@unmsm.edu.pe`, Técnico `kenner.tataje@unmsm.edu.pe`.
   **Nunca** uses datos personales reales.
3. Captura la ventana a **1920 × 920 px**: ventana de 1536 × 736 con zoom de 125 % (o `deviceScaleFactor: 1.25` en Playwright).
   Con Playwright, abre Chromium con `--lang=es-PE` para que los campos de fecha salgan en formato `dd/mm/aaaa`.
4. Si la pantalla tiene ventanas modales o estados importantes (formulario vacío, confirmación, estado vacío), captura también esos.

## Cómo editar los .docx

Lo más simple es abrirlos en Word o Google Docs y respetar el formato existente:

- Títulos: «Título 3» para la sección del rol (`Para el Supervisor`), «Título 4» para cada tarea (`6. Consultar la carga…`).
- Pasos: lista numerada, una acción por paso, nombres de botones en **negrita** y entre comillas (**"Ver detalle"**).
- Captura: dentro del recuadro de borde punteado (tabla de una celda), **6,25 pulgadas** de ancho, después de los pasos que muestra.
- Avisos: el bloque con borde izquierdo granate (título en negrita + una o dos frases).
- Al final, revisa el **Índice** y corrige los números de página.
- No escribas en los manuales nada sobre herramientas de IA.

Si lo editas por código (por ejemplo, un agente sin Word), descomprime el `.docx`, edita `word/document.xml` copiando
los bloques XML que ya existen (la tabla de la captura, los títulos, los párrafos de lista con su `numId`), agrega la
imagen en `word/media/` y su relación en `word/_rels/document.xml.rels`, vuelve a comprimir y **verifica** abriéndolo
o convirtiéndolo a PDF (`soffice --headless --convert-to pdf`) y mirando las páginas. Para una lista numerada nueva,
crea un `<w:num>` nuevo en `word/numbering.xml` que reinicie en 1; si reutilizas el `numId` de otra lista, la numeración
continúa desde la anterior.

## Registro de uso de IA

Si el cambio se hizo con ayuda de un asistente de IA (Claude, Gemini/Antigravity, Cursor, Copilot, ChatGPT, etc.),
agrega una fila al final de la tabla de [`docs/registro-uso-ia.md`](../registro-uso-ia.md) con:
fecha, herramienta, integrante responsable, tarea, resultado y **verificación humana** (qué se revisó y cómo).
Si la herramienta no pudo verificar algo por sí misma (por ejemplo, no pudo compilar o no pudo tomar capturas reales),
dilo en la fila.

## Checklist antes de abrir el PR

- [ ] ¿Cambió alguna pantalla, menú o regla visible? → Manual de Usuario actualizado, con capturas nuevas.
- [ ] ¿Cambió API, configuración, módulos o despliegue? → Manual Técnico actualizado.
- [ ] Índice revisado si se movieron secciones.
- [ ] Fila nueva en `docs/registro-uso-ia.md` si se usó IA.
- [ ] El `.docx` abre sin errores y las capturas se ven en su lugar.
