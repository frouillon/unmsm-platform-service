import type { AreaAdmin, FiltroEstadoArea } from './types'

export const LIMITES_AREA = {
  nombreMax: 100,
  descripcionMax: 255,
} as const

export type FormularioArea = {
  nombre: string
  descripcion: string
}

export type ErroresArea = Partial<Record<'nombre' | 'descripcion', string>>

export function validarArea(datos: FormularioArea): ErroresArea {
  const errores: ErroresArea = {}
  const nombre = datos.nombre.trim()
  const descripcion = datos.descripcion.trim()

  if (!nombre) {
    errores.nombre = 'Escribe el nombre del área.'
  } else if (nombre.length > LIMITES_AREA.nombreMax) {
    errores.nombre = `El nombre del área admite hasta ${LIMITES_AREA.nombreMax} caracteres.`
  }

  if (descripcion.length > LIMITES_AREA.descripcionMax) {
    errores.descripcion = `La descripción admite hasta ${LIMITES_AREA.descripcionMax} caracteres.`
  }

  return errores
}

const normalizar = (texto: string) =>
  texto
    .normalize('NFD')
    .replace(/\p{Diacritic}/gu, '')
    .toLowerCase()

export function filtrarAreas(areas: AreaAdmin[], busqueda: string, estado: FiltroEstadoArea): AreaAdmin[] {
  const termino = normalizar(busqueda.trim())
  return areas.filter((area) => {
    if (estado === 'activas' && !area.activo) return false
    if (estado === 'inactivas' && area.activo) return false
    if (!termino) return true
    return normalizar(area.nombre).includes(termino) || normalizar(area.descripcion ?? '').includes(termino)
  })
}

export function resumenDependencias(area: AreaAdmin): string {
  const partes: string[] = []
  if (area.categoriasCount > 0) {
    partes.push(`${area.categoriasCount} ${area.categoriasCount === 1 ? 'categoría' : 'categorías'}`)
  }
  if (area.usuariosCount > 0) {
    partes.push(`${area.usuariosCount} ${area.usuariosCount === 1 ? 'usuario' : 'usuarios'}`)
  }
  if (area.solicitudesCount > 0) {
    partes.push(`${area.solicitudesCount} ${area.solicitudesCount === 1 ? 'solicitud' : 'solicitudes'}`)
  }
  return partes.length > 0 ? partes.join(' · ') : 'Sin registros asociados'
}
