import type { CategoriaAdmin, FiltroEstadoCategoria } from './types'

export const LIMITES_CATEGORIA = {
  nombreMax: 100,
  descripcionMax: 255,
} as const

export type FormularioCategoria = {
  nombre: string
  descripcion: string
  areaId: number | null
}

export type ErroresCategoria = Partial<Record<'nombre' | 'descripcion' | 'areaId', string>>

export function validarCategoria(datos: FormularioCategoria, areasActivasIds?: Set<number>): ErroresCategoria {
  const errores: ErroresCategoria = {}
  const nombre = datos.nombre.trim()
  const descripcion = datos.descripcion.trim()

  if (!nombre) {
    errores.nombre = 'Escribe el nombre de la categoría.'
  } else if (nombre.length > LIMITES_CATEGORIA.nombreMax) {
    errores.nombre = `El nombre de la categoría admite hasta ${LIMITES_CATEGORIA.nombreMax} caracteres.`
  }

  if (descripcion.length > LIMITES_CATEGORIA.descripcionMax) {
    errores.descripcion = `La descripción admite hasta ${LIMITES_CATEGORIA.descripcionMax} caracteres.`
  }

  if (datos.areaId == null) {
    errores.areaId = 'Selecciona un área responsable.'
  } else if (areasActivasIds && !areasActivasIds.has(datos.areaId)) {
    errores.areaId = 'El área seleccionada está inactiva. Elige un área activa.'
  }

  return errores
}

const normalizar = (texto: string) =>
  texto
    .normalize('NFD')
    .replace(/\p{Diacritic}/gu, '')
    .toLowerCase()

export function filtrarCategorias(
  categorias: CategoriaAdmin[],
  busqueda: string,
  areaId: number | null,
  estado: FiltroEstadoCategoria,
): CategoriaAdmin[] {
  const termino = normalizar(busqueda.trim())
  return categorias.filter((categoria) => {
    if (areaId != null && categoria.areaId !== areaId) return false
    if (estado === 'activas' && !categoria.activo) return false
    if (estado === 'inactivas' && categoria.activo) return false
    if (!termino) return true
    return (
      normalizar(categoria.nombre).includes(termino) ||
      normalizar(categoria.descripcion ?? '').includes(termino) ||
      normalizar(categoria.areaNombre).includes(termino)
    )
  })
}

export function resumenSolicitudes(cantidad: number): string {
  if (cantidad <= 0) return 'Sin solicitudes registradas'
  return `${cantidad} ${cantidad === 1 ? 'solicitud' : 'solicitudes'}`
}
