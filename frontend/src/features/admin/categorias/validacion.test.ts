import { describe, expect, it } from 'vitest'
import { activeItem, NAVIGATION } from '../../shell/navigation'
import type { CategoriaAdmin } from './types'
import { filtrarCategorias, LIMITES_CATEGORIA, resumenSolicitudes, validarCategoria } from './validacion'

const CATEGORIAS: CategoriaAdmin[] = [
  {
    id: 1,
    nombre: 'Soporte informático',
    descripcion: 'Redes y laboratorios de cómputo',
    areaId: 3,
    areaNombre: 'Tecnologías de la información',
    areaActiva: true,
    requiereUbicacion: false,
    activo: true,
    solicitudesCount: 5,
  },
  {
    id: 2,
    nombre: 'Mantenimiento',
    descripcion: 'Instalaciones eléctricas',
    areaId: 1,
    areaNombre: 'Mantenimiento general',
    areaActiva: true,
    requiereUbicacion: true,
    activo: false,
    solicitudesCount: 1,
  },
  {
    id: 3,
    nombre: 'Reserva de ambientes',
    descripcion: null,
    areaId: 5,
    areaNombre: 'Servicios generales',
    areaActiva: false,
    requiereUbicacion: true,
    activo: true,
    solicitudesCount: 0,
  },
]

describe('validacion de categorías (PE y AVL)', () => {
  it('rechaza nombre vacío, área faltante y área inactiva', () => {
    expect(validarCategoria({ nombre: '   ', descripcion: '', areaId: null })).toEqual({
      nombre: 'Escribe el nombre de la categoría.',
      areaId: 'Selecciona un área responsable.',
    })

    const conAreaInactiva = validarCategoria(
      { nombre: 'Redes', descripcion: '', areaId: 5 },
      new Set([1, 3]),
    )
    expect(conAreaInactiva.areaId).toContain('inactiva')
  })

  it('acepta longitudes exactas en el límite y rechaza +1', () => {
    expect(
      validarCategoria(
        {
          nombre: 'C'.repeat(LIMITES_CATEGORIA.nombreMax),
          descripcion: 'D'.repeat(LIMITES_CATEGORIA.descripcionMax),
          areaId: 3,
        },
        new Set([3]),
      ),
    ).toEqual({})

    const excedido = validarCategoria(
      {
        nombre: 'C'.repeat(LIMITES_CATEGORIA.nombreMax + 1),
        descripcion: 'D'.repeat(LIMITES_CATEGORIA.descripcionMax + 1),
        areaId: 3,
      },
      new Set([3]),
    )
    expect(excedido.nombre).toContain('100')
    expect(excedido.descripcion).toContain('255')
  })
})

describe('filtrarCategorias y resumenSolicitudes', () => {
  it('filtra por estado, área responsable y texto sin tildes', () => {
    expect(filtrarCategorias(CATEGORIAS, '', null, 'activas').map((c) => c.id)).toEqual([1, 3])
    expect(filtrarCategorias(CATEGORIAS, '', null, 'inactivas').map((c) => c.id)).toEqual([2])
    expect(filtrarCategorias(CATEGORIAS, '', 3, 'todas').map((c) => c.id)).toEqual([1])
    expect(filtrarCategorias(CATEGORIAS, 'informatico', null, 'todas').map((c) => c.id)).toEqual([1])
    expect(filtrarCategorias(CATEGORIAS, 'electricas', null, 'todas').map((c) => c.id)).toEqual([2])
    expect(filtrarCategorias(CATEGORIAS, 'servicios', null, 'todas').map((c) => c.id)).toEqual([3])
  })

  it('construye resumen legible de solicitudes asociadas', () => {
    expect(resumenSolicitudes(0)).toBe('Sin solicitudes registradas')
    expect(resumenSolicitudes(1)).toBe('1 solicitud')
    expect(resumenSolicitudes(5)).toBe('5 solicitudes')
  })

  it('marca el ítem Catálogos del sidebar activo en /admin/catalogos/categorias', () => {
    const item = activeItem(NAVIGATION.ADMINISTRADOR.items, '/admin/catalogos/categorias')
    expect(item?.to).toBe('/admin/catalogos')
    expect(item?.label).toBe('Catálogos')
  })
})
