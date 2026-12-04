import { plazoTexto } from '../../../lib/format'
import type { FiltroEstadoPrioridad, PrioridadAdmin } from './types'

export const LIMITES_PRIORIDAD = {
  nombreMax: 50,
  slaMin: 1,
  slaMax: 365,
  ordenMin: 1,
  ordenMax: 999,
} as const

export type FormularioPrioridad = {
  nombre: string
  slaDias: string
  orden: string
}

export type ErroresPrioridad = Partial<Record<'nombre' | 'slaDias' | 'diasHabiles' | 'orden', string>>

const ENTERO_ESTRICTO = /^-?\d+$/

export function parseEnteroEstricto(valor: string): number | null {
  const limpio = valor.trim()
  if (!limpio || !ENTERO_ESTRICTO.test(limpio)) return null
  const numero = Number(limpio)
  return Number.isSafeInteger(numero) ? numero : null
}

export function validarPrioridad(datos: FormularioPrioridad): ErroresPrioridad {
  const errores: ErroresPrioridad = {}
  const nombre = datos.nombre.trim()

  if (!nombre) {
    errores.nombre = 'Escribe el nombre de la prioridad.'
  } else if (nombre.length > LIMITES_PRIORIDAD.nombreMax) {
    errores.nombre = `El nombre de la prioridad admite hasta ${LIMITES_PRIORIDAD.nombreMax} caracteres.`
  }

  const slaLimpio = datos.slaDias.trim()
  if (!slaLimpio) {
    errores.slaDias = 'Indica el plazo en días (SLA).'
  } else {
    const sla = parseEnteroEstricto(slaLimpio)
    if (sla == null) {
      errores.slaDias = 'El plazo SLA debe ser un número entero.'
    } else if (sla < LIMITES_PRIORIDAD.slaMin) {
      errores.slaDias = `El plazo SLA debe ser al menos ${LIMITES_PRIORIDAD.slaMin} día.`
    } else if (sla > LIMITES_PRIORIDAD.slaMax) {
      errores.slaDias = `El plazo SLA no puede superar los ${LIMITES_PRIORIDAD.slaMax} días.`
    }
  }

  const ordenLimpio = datos.orden.trim()
  if (ordenLimpio) {
    const orden = parseEnteroEstricto(ordenLimpio)
    if (orden == null) {
      errores.orden = 'El orden debe ser un número entero.'
    } else if (orden < LIMITES_PRIORIDAD.ordenMin) {
      errores.orden = `El orden debe ser al menos ${LIMITES_PRIORIDAD.ordenMin}.`
    } else if (orden > LIMITES_PRIORIDAD.ordenMax) {
      errores.orden = `El orden no puede superar ${LIMITES_PRIORIDAD.ordenMax}.`
    }
  }

  return errores
}

const normalizar = (texto: string) =>
  texto
    .normalize('NFD')
    .replace(/\p{Diacritic}/gu, '')
    .toLowerCase()

export function filtrarPrioridades(
  prioridades: PrioridadAdmin[],
  busqueda: string,
  estado: FiltroEstadoPrioridad,
): PrioridadAdmin[] {
  const termino = normalizar(busqueda.trim())
  return prioridades.filter((prioridad) => {
    if (estado === 'activas' && !prioridad.activo) return false
    if (estado === 'inactivas' && prioridad.activo) return false
    if (!termino) return true
    const plazo = plazoTexto(prioridad.slaDias, prioridad.diasHabiles)
    return normalizar(prioridad.nombre).includes(termino) || normalizar(plazo).includes(termino)
  })
}

export function resumenSolicitudes(cantidad: number): string {
  if (cantidad <= 0) return 'Sin solicitudes registradas'
  return `${cantidad} ${cantidad === 1 ? 'solicitud' : 'solicitudes'}`
}
