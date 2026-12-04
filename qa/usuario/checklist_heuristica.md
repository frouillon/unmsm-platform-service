# Evaluación heurística de usabilidad (Nielsen)

Evaluación de un solo evaluador realizada sobre el frontend de San Marcos
Servicios. Es un sustituto de una prueba con usuarios reales (limitación que se
documenta en el informe). Se revisan las 10 heurísticas de Jakob Nielsen.

| # | Heurística | Resultado | Evidencia / observación |
|---|---|---|---|
| 1 | Visibilidad del estado del sistema | ✅ Cumple | Carga con `role="status"` y avisos `role="alert"`; estados de solicitud visibles. |
| 2 | Coincidencia sistema–mundo real | ✅ Cumple | Mensajes en español y con dominio universitario (`@unmsm.edu.pe`, SLA, áreas). |
| 3 | Control y libertad del usuario | ✅ Cumple | Navegación por rol; rutas protegidas redirigen al login. |
| 4 | Consistencia y estándares | ✅ Cumple | Componente `Field` reutilizado; tonos y textos consistentes. |
| 5 | Prevención de errores | ✅ Cumple | Validación de correo institucional y de datos de la solicitud antes de enviar. |
| 6 | Reconocer antes que recordar | ✅ Cumple | `placeholder`, etiquetas y pistas (`inputClass`, `hint`). |
| 7 | Flexibilidad y eficiencia | ⚠️ Parcial | No hay atajos de teclado; se compensa con listados recientes primero. |
| 8 | Diseño estético y minimalista | ✅ Cumple | Formularios simples; sin sobrecarga visual. |
| 9 | Recuperación de errores | ✅ Cumple | Errores por campo (`aria-describedby`) y mensaje general; enfoca el primer error. |
| 10 | Ayuda y documentación | ⚠️ Parcial | Sin ayuda contextual; existe documentación API y manuales del proyecto. |

## Hallazgos de usabilidad

| ID | Severidad | Descripción | Recomendación |
|---|---|---|---|
| UX-01 | Baja | No hay ayuda contextual en pantallas complejas (reportes). | Agregar tooltips o enlaces al manual. |
| UX-02 | Baja | Sin atajos de teclado para usuarios frecuentes. | Priorizar flujo por teclado en listados. |
| UX-03 | Media | La exigencia de ubicación depende de la categoría y puede confundir al estudiante. | Mostrar la regla junto al selector de categoría. |

## Conclusión

El frontend cumple las heurísticas principales (estado, prevención y
recuperación de errores, consistencia). Los hallazgos son menores y no bloquean
la entrega. Queda como riesgo que esta evaluación es de un solo evaluador y no
mide satisfacción real; se recomienda ejecutar `guion_prueba_usuario.md` con 3–5
personas cuando sea posible.
