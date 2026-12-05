import { fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { CatalogosLayout } from '../features/admin/catalogos/CatalogosLayout'
import * as prioridadesApi from '../features/admin/prioridades/prioridadesApi'
import type { PrioridadAdmin } from '../features/admin/prioridades/types'
import { AuthContext, type AuthContextValue } from '../features/auth/authContext'
import { RequireAuth } from '../features/auth/guards'
import { ApiError } from '../lib/api'
import type { Rol } from '../lib/domain'
import { PrioridadesAdminPage } from './PrioridadesAdminPage'

vi.mock('../features/admin/prioridades/prioridadesApi', () => ({
  fetchPrioridadesAdmin: vi.fn(),
  crearPrioridadAdmin: vi.fn(),
  actualizarPrioridadAdmin: vi.fn(),
  cambiarEstadoPrioridadAdmin: vi.fn(),
  eliminarPrioridadAdmin: vi.fn(),
}))

const PRIORIDADES_MOCK: PrioridadAdmin[] = [
  {
    id: 1,
    nombre: 'Urgente',
    slaDias: 1,
    diasHabiles: false,
    orden: 1,
    activo: true,
    solicitudesCount: 3,
  },
  {
    id: 2,
    nombre: 'Alta',
    slaDias: 3,
    diasHabiles: true,
    orden: 2,
    activo: true,
    solicitudesCount: 1,
  },
  {
    id: 5,
    nombre: 'Crítica',
    slaDias: 2,
    diasHabiles: false,
    orden: 5,
    activo: false,
    solicitudesCount: 0,
  },
]

function renderPrioridades(rol: Rol = 'ADMINISTRADOR') {
  const auth: AuthContextValue = {
    status: 'authenticated',
    usuario: {
      id: 10,
      nombres: 'Marcos Vidal',
      correo: 'marcos.vidal@unmsm.edu.pe',
      rol,
      areaId: 3,
      areaNombre: 'Tecnologías de la información',
    },
    sessionExpired: false,
    login: vi.fn(),
    completarMfa: vi.fn(),
    reenviarMfa: vi.fn(),
    logout: vi.fn(),
  }

  return render(
    <AuthContext.Provider value={auth}>
      <MemoryRouter initialEntries={['/admin/catalogos/prioridades']}>
        <Routes>
          <Route element={<RequireAuth roles={['ADMINISTRADOR']} />}>
            <Route path="/admin/catalogos" element={<CatalogosLayout />}>
              <Route path="prioridades" element={<PrioridadesAdminPage />} />
            </Route>
          </Route>
        </Routes>
      </MemoryRouter>
    </AuthContext.Provider>,
  )
}

describe('PrioridadesAdminPage — CRUD de prioridades y SLA', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    vi.mocked(prioridadesApi.fetchPrioridadesAdmin).mockResolvedValue(PRIORIDADES_MOCK)
  })

  it('muestra la nota informativa SLA, plazos formateados, prioridades personalizadas y filtros', async () => {
    renderPrioridades()

    expect(screen.getByRole('link', { name: 'Prioridades (SLA)' })).toBeInTheDocument()
    expect(
      screen.getByText('Los cambios en los plazos SLA aplican únicamente a las nuevas solicitudes.'),
    ).toBeInTheDocument()

    const tabla = await screen.findByRole('table')
    expect(within(tabla).getByText('Urgente')).toBeInTheDocument()
    expect(within(tabla).getByText('1 día calendario')).toBeInTheDocument()
    expect(within(tabla).getByText('Alta')).toBeInTheDocument()
    expect(within(tabla).getByText('3 días hábiles')).toBeInTheDocument()
    // Prioridad personalizada con fallback neutro en PriorityTag
    expect(within(tabla).getByText('Crítica')).toBeInTheDocument()
    expect(within(tabla).getByText('2 días calendario')).toBeInTheDocument()

    // Filtrar por estado Inactivas
    fireEvent.change(screen.getByLabelText('Filtrar por estado'), { target: { value: 'inactivas' } })
    expect(within(screen.getByRole('table')).getByText('Crítica')).toBeInTheDocument()
    expect(within(screen.getByRole('table')).queryByText('Urgente')).not.toBeInTheDocument()

    // Volver a Todas y buscar por texto SLA
    fireEvent.change(screen.getByLabelText('Filtrar por estado'), { target: { value: 'todas' } })
    fireEvent.change(screen.getByPlaceholderText('Buscar prioridad por nombre o plazo SLA'), {
      target: { value: 'hábiles' },
    })
    expect(within(screen.getByRole('table')).getByText('Alta')).toBeInTheDocument()
    expect(within(screen.getByRole('table')).queryByText('Urgente')).not.toBeInTheDocument()
  })

  it('valida límites de días (0 vs 1) en modal Crear y maneja errores 409 y éxito', async () => {
    vi.mocked(prioridadesApi.crearPrioridadAdmin)
      .mockRejectedValueOnce(new ApiError(409, 'Ya existe una prioridad con el nombre "Express".'))
      .mockResolvedValueOnce({
        id: 6,
        nombre: 'Express',
        slaDias: 1,
        diasHabiles: false,
        orden: 1,
        activo: true,
        solicitudesCount: 0,
      })

    renderPrioridades()
    await screen.findByRole('table')

    fireEvent.click(screen.getByRole('button', { name: 'Nueva prioridad' }))
    const dialog = screen.getByRole('dialog')

    // Probar límite inválido: slaDias = 0 y nombre vacío
    fireEvent.change(within(dialog).getByLabelText(/Plazo en días/i), { target: { value: '0' } })
    fireEvent.click(within(dialog).getByRole('button', { name: 'Crear prioridad' }))

    expect(within(dialog).getByText('Escribe el nombre de la prioridad.')).toBeInTheDocument()
    expect(within(dialog).getByText('El plazo SLA debe ser al menos 1 día.')).toBeInTheDocument()
    expect(prioridadesApi.crearPrioridadAdmin).not.toHaveBeenCalled()

    // Corregir al límite válido: slaDias = 1 y días calendario
    fireEvent.change(within(dialog).getByLabelText(/^Nombre/i), { target: { value: 'Express' } })
    fireEvent.change(within(dialog).getByLabelText(/Plazo en días/i), { target: { value: '1' } })
    fireEvent.click(within(dialog).getByLabelText(/Días calendario/i))
    fireEvent.change(within(dialog).getByLabelText(/^Orden/i), { target: { value: '1' } })

    expect(within(dialog).getByText('Plazo resultante: 1 día calendario.')).toBeInTheDocument()

    // Primer envío -> 409 visible
    fireEvent.click(within(dialog).getByRole('button', { name: 'Crear prioridad' }))
    expect(
      await within(dialog).findByText('Ya existe una prioridad con el nombre "Express".'),
    ).toBeInTheDocument()

    // Segundo envío -> éxito y cierre
    fireEvent.click(within(dialog).getByRole('button', { name: 'Crear prioridad' }))
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(prioridadesApi.crearPrioridadAdmin).toHaveBeenLastCalledWith({
      nombre: 'Express',
      slaDias: 1,
      diasHabiles: false,
      orden: 1,
      activo: true,
    })
  })

  it('precarga datos en modal Editar, permite guardar cambios y muestra fieldErrors 400', async () => {
    vi.mocked(prioridadesApi.actualizarPrioridadAdmin)
      .mockRejectedValueOnce(new ApiError(400, 'Hay campos con errores.', { slaDias: 'SLA inválido en servidor.' }))
      .mockResolvedValueOnce({
        ...PRIORIDADES_MOCK[1],
        slaDias: 5,
        diasHabiles: false,
        orden: 3,
      })

    renderPrioridades()
    const tabla = await screen.findByRole('table')
    const filaAlta = within(tabla).getByText('Alta').closest('tr')!

    fireEvent.click(within(filaAlta).getByRole('button', { name: 'Editar' }))
    const dialog = screen.getByRole('dialog')

    expect(within(dialog).getByLabelText(/^Nombre/i)).toHaveValue('Alta')
    expect(within(dialog).getByLabelText(/Plazo en días/i)).toHaveValue(3)
    expect(within(dialog).getByLabelText(/Días hábiles/i)).toBeChecked()

    fireEvent.change(within(dialog).getByLabelText(/Plazo en días/i), { target: { value: '5' } })
    fireEvent.click(within(dialog).getByLabelText(/Días calendario/i))
    fireEvent.change(within(dialog).getByLabelText(/^Orden/i), { target: { value: '3' } })

    fireEvent.click(within(dialog).getByRole('button', { name: 'Guardar cambios' }))
    expect(await within(dialog).findByText('SLA inválido en servidor.')).toBeInTheDocument()

    fireEvent.click(within(dialog).getByRole('button', { name: 'Guardar cambios' }))
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(prioridadesApi.actualizarPrioridadAdmin).toHaveBeenLastCalledWith(2, {
      nombre: 'Alta',
      slaDias: 5,
      diasHabiles: false,
      orden: 3,
      activo: true,
    })
  })

  it('maneja 409 al desactivar última activa o eliminar con solicitudes, y elimina una prioridad libre', async () => {
    vi.mocked(prioridadesApi.cambiarEstadoPrioridadAdmin).mockRejectedValueOnce(
      new ApiError(409, 'No se puede desactivar la última prioridad activa del sistema.'),
    )
    vi.mocked(prioridadesApi.eliminarPrioridadAdmin)
      .mockRejectedValueOnce(
        new ApiError(409, 'No se puede eliminar la prioridad porque tiene 3 solicitudes asociadas. Desactívala en su lugar.'),
      )
      .mockResolvedValueOnce(undefined)

    renderPrioridades()
    const tabla = await screen.findByRole('table')
    const filaUrgente = within(tabla).getByText('Urgente').closest('tr')!

    // Intentar desactivar última activa -> 409 visible
    fireEvent.click(within(filaUrgente).getByRole('button', { name: 'Desactivar' }))
    const dialogEstado = screen.getByRole('dialog')
    fireEvent.click(within(dialogEstado).getByRole('button', { name: 'Desactivar' }))
    expect(
      await within(dialogEstado).findByText('No se puede desactivar la última prioridad activa del sistema.'),
    ).toBeInTheDocument()
    fireEvent.click(within(dialogEstado).getByRole('button', { name: 'Cancelar' }))

    // Intentar eliminar Urgente con solicitudes -> 409 visible
    fireEvent.click(within(filaUrgente).getByRole('button', { name: 'Eliminar' }))
    const dialogEliminarBloqueado = screen.getByRole('dialog')
    fireEvent.click(within(dialogEliminarBloqueado).getByRole('button', { name: 'Eliminar prioridad' }))
    expect(
      await within(dialogEliminarBloqueado).findByText(
        'No se puede eliminar la prioridad porque tiene 3 solicitudes asociadas. Desactívala en su lugar.',
      ),
    ).toBeInTheDocument()
    fireEvent.click(within(dialogEliminarBloqueado).getByRole('button', { name: 'Cancelar' }))

    // Eliminar prioridad inactiva sin solicitudes (Crítica) -> éxito y recarga
    const filaCritica = within(screen.getByRole('table')).getByText('Crítica').closest('tr')!
    fireEvent.click(within(filaCritica).getByRole('button', { name: 'Eliminar' }))
    const dialogEliminarLibre = screen.getByRole('dialog')
    fireEvent.click(within(dialogEliminarLibre).getByRole('button', { name: 'Eliminar prioridad' }))

    await waitFor(() => expect(prioridadesApi.eliminarPrioridadAdmin).toHaveBeenLastCalledWith(5))
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(screen.getByRole('status')).toHaveTextContent('Prioridad "Crítica" eliminada correctamente.')
    expect(prioridadesApi.fetchPrioridadesAdmin).toHaveBeenCalledTimes(2)
  })

  it('bloquea el acceso a /admin/catalogos/prioridades para roles no administradores', () => {
    renderPrioridades('ESTUDIANTE')
    expect(screen.getByText('No tienes acceso a esta sección')).toBeInTheDocument()
    expect(prioridadesApi.fetchPrioridadesAdmin).not.toHaveBeenCalled()
  })

  it('renderiza con tono neutro seguro si una prioridad usa una clave de Object.prototype', async () => {
    vi.mocked(prioridadesApi.fetchPrioridadesAdmin).mockResolvedValueOnce([
      {
        id: 9,
        nombre: 'constructor',
        slaDias: 4,
        diasHabiles: true,
        orden: 9,
        activo: true,
        solicitudesCount: 0,
      },
    ])

    renderPrioridades()
    const tabla = await screen.findByRole('table')
    const etiqueta = within(tabla).getByText('constructor')
    expect(etiqueta).toHaveClass('text-subtle')
    expect(etiqueta).not.toHaveClass('text-undefined')
  })
})
