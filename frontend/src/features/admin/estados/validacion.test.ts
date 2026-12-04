import { describe, expect, it } from 'vitest'
import type { EstadoAdmin } from './types'
import {
  filtrarEstados,
  LIMITES_ESTADO,
  PATRON_CODIGO_ESTADO,
  resumenUsoEstado,
  sugerirCodigoEstado,
  validarEstado,
} from './validacion'

const ESTADOS_MUESTRA: EstadoAdmin[] = [
  {
    id: 1,
    codigo: 'PENDIENTE',
    nombre: 'Pendiente',
    descripcion: 'Solicitud registrada a la espera de revisión inicial.',
    orden: 1,
    esFinal: false,
    esSistema: true,
    activo: true,
    solicitudesCount: 4,
    historialCount: 6,
  },
  {
    id: 6,
    codigo: 'CERRADO',
    nombre: 'Cerrado',
    descripcion: 'Solicitud cerrada definitivamente.',
    orden: 6,
    esFinal: true,
    esSistema: true,
    activo: true,
    solicitudesCount: 2,
    historialCount: 2,
  },
  {
    id: 7,
    codigo: 'EN_ESPERA_REPUESTO',
    nombre: 'En espera de repuesto',
    descripcion: 'Aguardando llegada de insumos externos.',
    orden: 7,
    esFinal: false,
    esSistema: false,
    activo: true,
    solicitudesCount: 0,
    historialCount: 0,
  },
  {
    id: 8,
    codigo: 'ANULADO_AREA',
    nombre: 'Anulado por área',
    descripcion: null,
    orden: 8,
    esFinal: true,
    esSistema: false,
    activo: false,
    solicitudesCount: 0,
    historialCount: 1,
  },
]

describe('validacion de estados (PE, AVL, CE)', () => {
  describe('sugerirCodigoEstado', () => {
    it('elimina tildes, colapsa espacios y símbolos en UPPER_SNAKE_CASE', () => {
      expect(sugerirCodigoEstado('En revisión técnica')).toBe('EN_REVISION_TECNICA')
      expect(sugerirCodigoEstado('  ¡Espera   de  repuesto #2!  ')).toBe('ESPERA_DE_REPUESTO_2')
      expect(sugerirCodigoEstado('---')).toBe('')
    })

    it('trunca a 50 caracteres y recorta guiones bajos finales tras el truncado', () => {
      // 49 'a' + espacio + 'bc' -> antes del truncado sería 'A'*49 + '_BC'; truncado a 50 queda 'A'*49 + '_' -> recorta '_'
      const nombreConGuionEn50 = `${'a'.repeat(49)} bc`
      const sugerido = sugerirCodigoEstado(nombreConGuionEn50)
      expect(sugerido.length).toBeLessThanOrEqual(LIMITES_ESTADO.codigoMax)
      expect(sugerido).toBe('A'.repeat(49))
      expect(PATRON_CODIGO_ESTADO.test(sugerido)).toBe(true)
    })
  })

  describe('validarEstado', () => {
    it('exige nombre y código obligatorios y normaliza código a mayúsculas', () => {
      const vacios = validarEstado({ codigo: '   ', nombre: '   ', descripcion: '', orden: '' })
      expect(vacios.nombre).toBe('Escribe el nombre del estado.')
      expect(vacios.codigo).toBe('Escribe el código del estado.')
      expect(vacios.descripcion).toBeUndefined()
      expect(vacios.orden).toBeUndefined()

      // Código en minúsculas válidas se normaliza antes de evaluar el patrón
      const validos = validarEstado({
        codigo: '  en_espera_2  ',
        nombre: 'En espera',
        descripcion: 'Opcional',
        orden: '',
      })
      expect(validos).toEqual({})
    })

    it('rechaza formato inválido de código y límites fuera de rango (50, 255, 1..999)', () => {
      expect(
        validarEstado({ codigo: 'EN-ESPERA', nombre: 'Valido', descripcion: '', orden: '' }).codigo,
      ).toContain('UPPER_SNAKE_CASE'.replace('UPPER_SNAKE_CASE', 'letras mayúsculas'))

      expect(
        validarEstado({ codigo: '_INICIO', nombre: 'Valido', descripcion: '', orden: '' }).codigo,
      ).toBeDefined()

      expect(
        validarEstado({ codigo: 'DOS__GUIONES', nombre: 'Valido', descripcion: '', orden: '' }).codigo,
      ).toBeDefined()

      const excedidos = validarEstado({
        codigo: 'A'.repeat(51),
        nombre: 'N'.repeat(51),
        descripcion: 'D'.repeat(256),
        orden: '1000',
      })
      expect(excedidos.codigo).toContain('50')
      expect(excedidos.nombre).toContain('50')
      expect(excedidos.descripcion).toContain('255')
      expect(excedidos.orden).toContain('999')

      expect(
        validarEstado({ codigo: 'OK', nombre: 'Ok', descripcion: '', orden: '0' }).orden,
      ).toContain('al menos 1')
      expect(
        validarEstado({ codigo: 'OK', nombre: 'Ok', descripcion: '', orden: '3.5' }).orden,
      ).toContain('entero')

      // Límites válidos exactos: 50, 255, 1 y 999
      expect(
        validarEstado({
          codigo: 'A'.repeat(50),
          nombre: 'N'.repeat(50),
          descripcion: 'D'.repeat(255),
          orden: '1',
        }),
      ).toEqual({})
      expect(
        validarEstado({ codigo: 'OK', nombre: 'Ok', descripcion: '', orden: '999' }),
      ).toEqual({})
    })

    it('en modo esSistema=true valida únicamente la descripción', () => {
      const ok = validarEstado(
        { codigo: 'invalido-!', nombre: '', descripcion: 'Descripción válida.', orden: '0' },
        { esSistema: true },
      )
      expect(ok).toEqual({})

      const excedida = validarEstado(
        { codigo: 'PENDIENTE', nombre: 'Pendiente', descripcion: 'X'.repeat(256), orden: '1' },
        { esSistema: true },
      )
      expect(excedida.descripcion).toContain('255')
      expect(excedida.codigo).toBeUndefined()
      expect(excedida.nombre).toBeUndefined()
    })
  })

  describe('filtrarEstados', () => {
    it('filtra por búsqueda insensible a tildes y mayúsculas en nombre, código y descripción', () => {
      expect(filtrarEstados(ESTADOS_MUESTRA, 'revision', 'todos', 'todos').map((e) => e.id)).toEqual([1])
      expect(filtrarEstados(ESTADOS_MUESTRA, 'ANULADO_AREA', 'todos', 'todos').map((e) => e.id)).toEqual([8])
      expect(filtrarEstados(ESTADOS_MUESTRA, 'INSUMOS', 'todos', 'todos').map((e) => e.id)).toEqual([7])
    })

    it('combina filtros por tipo y disponibilidad', () => {
      expect(filtrarEstados(ESTADOS_MUESTRA, '', 'sistema', 'todos').map((e) => e.id)).toEqual([1, 6])
      expect(filtrarEstados(ESTADOS_MUESTRA, '', 'personalizado', 'todos').map((e) => e.id)).toEqual([7, 8])
      expect(filtrarEstados(ESTADOS_MUESTRA, '', 'personalizado', 'activos').map((e) => e.id)).toEqual([7])
      expect(filtrarEstados(ESTADOS_MUESTRA, '', 'personalizado', 'inactivos').map((e) => e.id)).toEqual([8])
    })
  })

  describe('resumenUsoEstado', () => {
    it('formatea correctamente las combinaciones (0,0), (1,0), (0,1) y (2,3)', () => {
      expect(resumenUsoEstado(0, 0)).toBe('Sin uso registrado')
      expect(resumenUsoEstado(1, 0)).toBe('1 solicitud')
      expect(resumenUsoEstado(0, 1)).toBe('1 movimiento en historial')
      expect(resumenUsoEstado(2, 3)).toBe('2 solicitudes · 3 movimientos en historial')
    })
  })
})
