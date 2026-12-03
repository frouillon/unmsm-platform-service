import type { EstadoAdmin, FiltroEstadoCatalogo, FiltroTipoEstado } from './types'

export const LIMITES_ESTADO = {
  codigoMax: 50,
  nombreMax: 50,
  descripcionMax: 255,
  ordenMin: 1,
  ordenMax: 999,
} as const

export const PATRON_CODIGO_ESTADO = /^[A-Z0-9]+(?:_[A-Z0-9]+)*$/

export type FormularioEstado = {
  codigo: string
  nombre: string
  descripcion: string
  orden: string
}

export type ErroresEstado = Partial<Record<'codigo' | 'nombre' | 'descripcion' | 'orden', string>>

const ENTERO_ESTRICTO = /^-?\d+$/

export function parseEnteroEstricto(valor: string): number | null {
  const limpio = valor.trim()
  if (!limpio || !ENTERO_ESTRICTO.test(limpio)) return null
  const numero = Number(limpio)
  return Number.isSafeInteger(numero) ? numero : null
}

const normalizar = (texto: string) =>
  texto
    .normalize('NFD')
    .replace(/\p{Diacritic}/gu, '')
    .toLowerCase()

export function sugerirCodigoEstado(nombre: string): string {
  const limpio = nombre
    .normalize('NFD')
    .replace(/\p{Diacritic}/gu, '')
    .toUpperCase()
    .replace(/[^A-Z0-9]+/g, '_')
    .replace(/^_+|_+$/g, '')

  return limpio.slice(0, LIMITES_ESTADO.codigoMax).replace(/_+$/g, '')
}

export function validarEstado(
  datos: FormularioEstado,
  opciones?: { esSistema?: boolean },
): ErroresEstado {
  const errores: ErroresEstado = {}
  const descripcion = datos.descripcion.trim()

  if (descripcion.length > LIMITES_ESTADO.descripcionMax) {
    errores.descripcion = `La descripción admite hasta ${LIMITES_ESTADO.descripcionMax} caracteres.`
  }

  if (opciones?.esSistema) {
    return errores
  }

  const nombre = datos.nombre.trim()
  if (!nombre) {
    errores.nombre = 'Escribe el nombre del estado.'
  } else if (nombre.length > LIMITES_ESTADO.nombreMax) {
    errores.nombre = `El nombre del estado admite hasta ${LIMITES_ESTADO.nombreMax} caracteres.`
  }

  const codigo = datos.codigo.trim().toUpperCase()
  if (!codigo) {
    errores.codigo = 'Escribe el código del estado.'
  } else if (codigo.length > LIMITES_ESTADO.codigoMax) {
    errores.codigo = `El código del estado admite hasta ${LIMITES_ESTADO.codigoMax} caracteres.`
  } else if (!PATRON_CODIGO_ESTADO.test(codigo)) {
    errores.codigo = 'El código debe usar solo letras mayúsculas, números y guiones bajos (ej. EN_ESPERA).'
  }

  const ordenLimpio = datos.orden.trim()
  if (ordenLimpio) {
    const orden = parseEnteroEstricto(ordenLimpio)
    if (orden == null) {
      errores.orden = 'El orden debe ser un número entero.'
    } else if (orden < LIMITES_ESTADO.ordenMin) {
      errores.orden = `El orden debe ser al menos ${LIMITES_ESTADO.ordenMin}.`
    } else if (orden > LIMITES_ESTADO.ordenMax) {
      errores.orden = `El orden no puede superar ${LIMITES_ESTADO.ordenMax}.`
    }
  }

  return errores
}

export function filtrarEstados(
  estados: EstadoAdmin[],
  busqueda: string,
  tipo: FiltroTipoEstado,
  filtroEstado: FiltroEstadoCatalogo,
): EstadoAdmin[] {
  const termino = normalizar(busqueda.trim())
  return estados.filter((estado) => {
    if (tipo === 'sistema' && !estado.esSistema) return false
    if (tipo === 'personalizado' && estado.esSistema) return false
    if (filtroEstado === 'activos' && !estado.activo) return false
    if (filtroEstado === 'inactivos' && estado.activo) return false
    if (!termino) return true
    return (
      normalizar(estado.nombre).includes(termino) ||
      normalizar(estado.codigo).includes(termino) ||
      normalizar(estado.descripcion ?? '').includes(termino)
    )
  })
}

export function resumenUsoEstado(solicitudesCount: number, historialCount: number): string {
  const partes: string[] = []
  if (solicitudesCount > 0) {
    partes.push(`${solicitudesCount} ${solicitudesCount === 1 ? 'solicitud' : 'solicitudes'}`)
  }
  if (historialCount > 0) {
    partes.push(`${historialCount} ${historialCount === 1 ? 'movimiento' : 'movimientos'} en historial`)
  }
  return partes.length > 0 ? partes.join(' · ') : 'Sin uso registrado'
}
