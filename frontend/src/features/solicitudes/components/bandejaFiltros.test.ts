import { describe, expect, it } from 'vitest'
import { diaRegistro, enRangoFecha } from './bandejaFiltros'

describe('bandejaFiltros', () => {
  it('extrae el día de un LocalDateTime', () => {
    expect(diaRegistro('2026-11-14T12:00:00')).toBe('2026-11-14')
  })

  it('filtra por rango inclusivo de fechas', () => {
    const fecha = '2026-11-14T09:30:00'
    expect(enRangoFecha(fecha, '', '')).toBe(true)
    expect(enRangoFecha(fecha, '2026-11-14', '2026-11-14')).toBe(true)
    expect(enRangoFecha(fecha, '2026-11-01', '2026-11-30')).toBe(true)
    expect(enRangoFecha(fecha, '2026-11-15', '')).toBe(false)
    expect(enRangoFecha(fecha, '', '2026-11-13')).toBe(false)
  })
})
