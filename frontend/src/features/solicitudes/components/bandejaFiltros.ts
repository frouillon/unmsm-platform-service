/** Fecha de registro de la solicitud en AAAA-MM-DD (LocalDateTime del backend). */
export function diaRegistro(fechaCreacion: string): string {
  return fechaCreacion.slice(0, 10)
}

/** Incluye la solicitud si cae dentro del rango [desde, hasta] (ambos opcionales e inclusivos). */
export function enRangoFecha(fechaCreacion: string, desde: string, hasta: string): boolean {
  const dia = diaRegistro(fechaCreacion)
  return (!desde || dia >= desde) && (!hasta || dia <= hasta)
}
