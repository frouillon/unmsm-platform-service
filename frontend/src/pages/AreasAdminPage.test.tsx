import { fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import * as areasApi from '../features/admin/areas/areasApi'
import type { AreaAdmin } from '../features/admin/areas/types'
import { CatalogosLayout } from '../features/admin/catalogos/CatalogosLayout'
import { AuthContext, type AuthContextValue } from '../features/auth/authContext'
import { RequireAuth } from '../features/auth/guards'
import { ApiError } from '../lib/api'
import type { Rol } from '../lib/domain'
import { AreasAdminPage } from './AreasAdminPage'

vi.mock('../features/admin/areas/areasApi', () => ({
  fetchAreasAdmin: vi.fn(),
  crearAreaAdmin: vi.fn(),
  actualizarAreaAdmin: vi.fn(),
  cambiarEstadoAreaAdmin: vi.fn(),
  eliminarAreaAdmin: vi.fn(),
}))

const AREAS_MOCK: AreaAdmin[] = [
  {
    id: 1,
    nombre: 'Mantenimiento general',
    descripcion: 'Instalaciones eléctricas y sanitarias',
    activo: true,
    categoriasCount: 1,
    usuariosCount: 2,
    solicitudesCount: 4,
  },
  {
    id: 2,
    nombre: 'Servicios generales',
    descripcion: null,
    activo: false,
    categoriasCount: 0,
    usuariosCount: 0,
    solicitudesCount: 0,
  },
]

function renderAreas(rol: Rol = 'ADMINISTRADOR') {
  const auth: AuthContextValue = {
    status: 'authenticated',
    usuario: {
      id: 10,
      nombres: 'Marcos Vidal',
      correo: 'marcos.vidal@unmsm.edu.pe',
      rol,
      areaId: 1,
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
      <MemoryRouter initialEntries={['/admin/catalogos/areas']}>
        <Routes>
          <Route element={<RequireAuth roles={['ADMINISTRADOR']} />}>
            <Route path="/admin/catalogos" element={<CatalogosLayout />}>
              <Route path="areas" element={<AreasAdminPage />} />
            </Route>
          </Route>
        </Routes>
      </MemoryRouter>
    </AuthContext.Provider>,
  )
}

describe('AreasAdminPage — CRUD de áreas responsables', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    vi.mocked(areasApi.fetchAreasAdmin).mockResolvedValue(AREAS_MOCK)
  })

  it('renderiza pestañas de catálogos, lista de áreas y filtros por nombre y estado', async () => {
    renderAreas()

    expect(screen.getByRole('link', { name: 'Áreas' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Categorías' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Prioridades (SLA)' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Estados' })).toBeInTheDocument()

    const tabla = await screen.findByRole('table')
    expect(within(tabla).getByText('Mantenimiento general')).toBeInTheDocument()
    expect(within(tabla).getByText('Servicios generales')).toBeInTheDocument()
    expect(within(tabla).getByText('Activa')).toBeInTheDocument()
    expect(within(tabla).getByText('Inactiva')).toBeInTheDocument()

    // Filtrar por estado = Inactivas
    fireEvent.change(screen.getByLabelText('Filtrar por estado'), { target: { value: 'inactivas' } })
    expect(within(screen.getByRole('table')).queryByText('Mantenimiento general')).not.toBeInTheDocument()
    expect(within(screen.getByRole('table')).getByText('Servicios generales')).toBeInTheDocument()

    // Volver a Todas y buscar por texto
    fireEvent.change(screen.getByLabelText('Filtrar por estado'), { target: { value: 'todas' } })
    fireEvent.change(screen.getByPlaceholderText('Buscar área por nombre o descripción'), {
      target: { value: 'mantenimiento' },
    })
    expect(within(screen.getByRole('table')).getByText('Mantenimiento general')).toBeInTheDocument()
    expect(within(screen.getByRole('table')).queryByText('Servicios generales')).not.toBeInTheDocument()
  })

  it('valida el formulario de creación y muestra fieldErrors y 409 del backend', async () => {
    vi.mocked(areasApi.crearAreaAdmin)
      .mockRejectedValueOnce(new ApiError(400, 'Hay campos con errores.', { nombre: 'Nombre inválido en servidor.' }))
      .mockResolvedValueOnce({
        id: 3,
        nombre: 'Bienestar universitario',
        descripcion: 'Comedor y tópico',
        activo: true,
        categoriasCount: 0,
        usuariosCount: 0,
        solicitudesCount: 0,
      })

    renderAreas()
    await screen.findByRole('table')

    fireEvent.click(screen.getByRole('button', { name: 'Nueva área' }))
    const dialog = screen.getByRole('dialog')

    // Validación en cliente con nombre vacío
    fireEvent.click(within(dialog).getByRole('button', { name: 'Crear área' }))
    expect(within(dialog).getByText('Escribe el nombre del área.')).toBeInTheDocument()
    expect(areasApi.crearAreaAdmin).not.toHaveBeenCalled()

    // Envío válido -> primero recibe fieldErrors del backend
    fireEvent.change(within(dialog).getByLabelText(/Nombre del área/i), {
      target: { value: 'Bienestar universitario' },
    })
    fireEvent.change(within(dialog).getByLabelText(/Descripción/i), {
      target: { value: 'Comedor y tópico' },
    })
    fireEvent.click(within(dialog).getByRole('button', { name: 'Crear área' }))

    expect(await within(dialog).findByText('Nombre inválido en servidor.')).toBeInTheDocument()

    // Segundo intento exitoso cierra el modal y recarga
    fireEvent.click(within(dialog).getByRole('button', { name: 'Crear área' }))
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(areasApi.crearAreaAdmin).toHaveBeenLastCalledWith({
      nombre: 'Bienestar universitario',
      descripcion: 'Comedor y tópico',
      activo: true,
    })
  })

  it('confirma desactivación y muestra mensaje claro ante 409 Conflict al eliminar', async () => {
    vi.mocked(areasApi.cambiarEstadoAreaAdmin).mockResolvedValue({ ...AREAS_MOCK[0], activo: false })
    vi.mocked(areasApi.eliminarAreaAdmin).mockRejectedValue(
      new ApiError(409, 'No se puede eliminar el área porque tiene 1 categoría asociada. Desactívala en su lugar.'),
    )

    renderAreas()
    const tabla = await screen.findByRole('table')
    const filaMantenimiento = within(tabla).getByText('Mantenimiento general').closest('tr')!

    // Intentar eliminar -> modal de confirmación -> error 409 visible
    fireEvent.click(within(filaMantenimiento).getByRole('button', { name: 'Eliminar' }))
    const dialogEliminar = screen.getByRole('dialog')
    fireEvent.click(within(dialogEliminar).getByRole('button', { name: 'Eliminar área' }))

    expect(
      await within(dialogEliminar).findByText(
        'No se puede eliminar el área porque tiene 1 categoría asociada. Desactívala en su lugar.',
      ),
    ).toBeInTheDocument()

    fireEvent.click(within(dialogEliminar).getByRole('button', { name: 'Cancelar' }))
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()

    // Desactivar área -> confirmación -> PATCH exitoso
    fireEvent.click(within(filaMantenimiento).getByRole('button', { name: 'Desactivar' }))
    const dialogEstado = screen.getByRole('dialog')
    fireEvent.click(within(dialogEstado).getByRole('button', { name: 'Desactivar' }))

    await waitFor(() => expect(areasApi.cambiarEstadoAreaAdmin).toHaveBeenCalledWith(1, false))
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  })

  it('bloquea el acceso a /admin/catalogos/areas para roles no administradores', () => {
    renderAreas('ESTUDIANTE')
    expect(screen.getByText('No tienes acceso a esta sección')).toBeInTheDocument()
    expect(areasApi.fetchAreasAdmin).not.toHaveBeenCalled()
  })
})
