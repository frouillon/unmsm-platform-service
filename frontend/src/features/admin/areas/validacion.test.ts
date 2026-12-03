import { describe, expect, it } from 'vitest'
import { activeItem, NAVIGATION } from '../../shell/navigation'
import type { AreaAdmin } from './types'
import { filtrarAreas, LIMITES_AREA, resumenDependencias, validarArea } from './validacion'

const AREAS: AreaAdmin[] = [
  {
    id: 1,
    nombre: 'Infraestructura y obras',
    descripcion: 'Aulas y pabellones',
    activo: true,
    categoriasCount: 1,
    usuariosCount: 2,
    solicitudesCount: 3,
  },
  {
    id: 2,
    nombre: 'Tecnologías de la información',
    descripcion: 'Soporte de redes y laboratorios',
    activo: false,
    categoriasCount: 0,
    usuariosCount: 1,
    solicitudesCount: 0,
  },
]

describe('validacion de áreas responsables (PE y AVL)', () => {
  it('rechaza nombre vacío o solo espacios', () => {
    expect(validarArea({ nombre: '   ', descripcion: '' })).toEqual({
      nombre: 'Escribe el nombre del área.',
    })
  })

  it('acepta longitudes exactas en el límite y rechaza +1', () => {
    expect(
      validarArea({
        nombre: 'A'.repeat(LIMITES_AREA.nombreMax),
        descripcion: 'B'.repeat(LIMITES_AREA.descripcionMax),
      }),
    ).toEqual({})

    const excedido = validarArea({
      nombre: 'A'.repeat(LIMITES_AREA.nombreMax + 1),
      descripcion: 'B'.repeat(LIMITES_AREA.descripcionMax + 1),
    })
    expect(excedido.nombre).toContain('100')
    expect(excedido.descripcion).toContain('255')
  })
})

describe('filtrarAreas y resumenDependencias', () => {
  it('filtra por estado y búsqueda sin sensibilidad a tildes o mayúsculas', () => {
    expect(filtrarAreas(AREAS, '', 'activas').map((a) => a.id)).toEqual([1])
    expect(filtrarAreas(AREAS, '', 'inactivas').map((a) => a.id)).toEqual([2])
    expect(filtrarAreas(AREAS, 'tecnologias', 'todas').map((a) => a.id)).toEqual([2])
    expect(filtrarAreas(AREAS, 'pabellones', 'todas').map((a) => a.id)).toEqual([1])
  })

  it('construye resumen legible de dependencias', () => {
    expect(resumenDependencias(AREAS[0])).toBe('1 categoría · 2 usuarios · 3 solicitudes')
    expect(resumenDependencias(AREAS[1])).toBe('1 usuario')
    expect(
      resumenDependencias({ ...AREAS[1], categoriasCount: 0, usuariosCount: 0, solicitudesCount: 0 }),
    ).toBe('Sin registros asociados')
  })

  it('marca el ítem Catálogos del sidebar activo en cualquier subruta de catálogos', () => {
    const item = activeItem(NAVIGATION.ADMINISTRADOR.items, '/admin/catalogos/areas')
    expect(item?.to).toBe('/admin/catalogos')
    expect(item?.label).toBe('Catálogos')
  })
})
