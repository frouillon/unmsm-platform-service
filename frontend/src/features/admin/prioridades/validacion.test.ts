import { describe, expect, it } from 'vitest'
import type { PrioridadAdmin } from './types'
import { filtrarPrioridades, LIMITES_PRIORIDAD, resumenSolicitudes, validarPrioridad } from './validacion'

/*
 * Validaciones y filtros del módulo de administración de prioridades y SLA.
 * Técnicas: PE (campos válidos/inválidos), AVL (0, 1, 365, 366; nombre 50/51; orden 0, 1, 999, 1000), TD (filtros).
 */
describe('validarPrioridad — partición de equivalencia y valores límite', () => {
  it('acepta datos válidos en los límites inferiores y superiores (con orden opcional)', () => {
    expect(validarPrioridad({ nombre: 'Urgente', slaDias: '1', orden: '' })).toEqual({})
    expect(
      validarPrioridad({
        nombre: 'P'.repeat(LIMITES_PRIORIDAD.nombreMax),
        slaDias: String(LIMITES_PRIORIDAD.slaMax),
        orden: String(LIMITES_PRIORIDAD.ordenMax),
      }),
    ).toEqual({})
    expect(validarPrioridad({ nombre: 'Alta', slaDias: '3', orden: '1' })).toEqual({})
  })

  it('rechaza nombre vacío o superior a 50 caracteres', () => {
    expect(validarPrioridad({ nombre: '   ', slaDias: '3', orden: '' }).nombre).toBe(
      'Escribe el nombre de la prioridad.',
    )
    expect(
      validarPrioridad({ nombre: 'P'.repeat(LIMITES_PRIORIDAD.nombreMax + 1), slaDias: '3', orden: '' }).nombre,
    ).toContain('50')
  })

  it('rechaza slaDias vacío, 0, negativo, decimal o mayor a 365', () => {
    expect(validarPrioridad({ nombre: 'Alta', slaDias: '', orden: '' }).slaDias).toBe(
      'Indica el plazo en días (SLA).',
    )
    expect(validarPrioridad({ nombre: 'Alta', slaDias: '0', orden: '' }).slaDias).toContain('al menos 1')
    expect(validarPrioridad({ nombre: 'Alta', slaDias: '-1', orden: '' }).slaDias).toContain('al menos 1')
    expect(validarPrioridad({ nombre: 'Alta', slaDias: '366', orden: '' }).slaDias).toContain('365')
    expect(validarPrioridad({ nombre: 'Alta', slaDias: '2.5', orden: '' }).slaDias).toContain('número entero')
    expect(validarPrioridad({ nombre: 'Alta', slaDias: 'abc', orden: '' }).slaDias).toContain('número entero')
  })

  it('valida orden opcional en rango 1..999 y entero', () => {
    expect(validarPrioridad({ nombre: 'Alta', slaDias: '3', orden: '0' }).orden).toContain('al menos 1')
    expect(validarPrioridad({ nombre: 'Alta', slaDias: '3', orden: '-2' }).orden).toContain('al menos 1')
    expect(validarPrioridad({ nombre: 'Alta', slaDias: '3', orden: '1000' }).orden).toContain('999')
    expect(validarPrioridad({ nombre: 'Alta', slaDias: '3', orden: '1.5' }).orden).toContain('número entero')
  })
})

describe('filtrarPrioridades y resumenSolicitudes', () => {
  const lista: PrioridadAdmin[] = [
    { id: 1, nombre: 'Urgente', slaDias: 1, diasHabiles: false, orden: 1, activo: true, solicitudesCount: 2 },
    { id: 2, nombre: 'Alta', slaDias: 3, diasHabiles: true, orden: 2, activo: true, solicitudesCount: 1 },
    { id: 3, nombre: 'Crítica', slaDias: 2, diasHabiles: false, orden: 5, activo: false, solicitudesCount: 0 },
  ]

  it('filtra por estado y búsqueda sin sensibilidad a tildes (nombre o plazo SLA)', () => {
    expect(filtrarPrioridades(lista, '', 'activas').map((p) => p.nombre)).toEqual(['Urgente', 'Alta'])
    expect(filtrarPrioridades(lista, '', 'inactivas').map((p) => p.nombre)).toEqual(['Crítica'])
    expect(filtrarPrioridades(lista, 'critica', 'todas').map((p) => p.nombre)).toEqual(['Crítica'])
    expect(filtrarPrioridades(lista, 'calendario', 'todas').map((p) => p.nombre)).toEqual(['Urgente', 'Crítica'])
    expect(filtrarPrioridades(lista, 'habiles', 'todas').map((p) => p.nombre)).toEqual(['Alta'])
  })

  it('formatea el resumen de solicitudes asociadas en singular, plural y cero', () => {
    expect(resumenSolicitudes(0)).toBe('Sin solicitudes registradas')
    expect(resumenSolicitudes(1)).toBe('1 solicitud')
    expect(resumenSolicitudes(5)).toBe('5 solicitudes')
  })
})
