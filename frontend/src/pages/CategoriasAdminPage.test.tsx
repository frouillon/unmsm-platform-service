import { fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import * as areasApi from '../features/admin/areas/areasApi'
import type { AreaAdmin } from '../features/admin/areas/types'
import { CatalogosLayout } from '../features/admin/catalogos/CatalogosLayout'
import * as categoriasApi from '../features/admin/categorias/categoriasApi'
import type { CategoriaAdmin } from '../features/admin/categorias/types'
import { AuthContext, type AuthContextValue } from '../features/auth/authContext'
import { RequireAuth } from '../features/auth/guards'
import { ApiError } from '../lib/api'
import type { Rol } from '../lib/domain'
import { CategoriasAdminPage } from './CategoriasAdminPage'

vi.mock('../features/admin/areas/areasApi', () => ({
  fetchAreasAdmin: vi.fn(),
}))

vi.mock('../features/admin/categorias/categoriasApi', () => ({
  fetchCategoriasAdmin: vi.fn(),
  crearCategoriaAdmin: vi.fn(),
  actualizarCategoriaAdmin: vi.fn(),
  cambiarEstadoCategoriaAdmin: vi.fn(),
  eliminarCategoriaAdmin: vi.fn(),
}))

const AREAS_MOCK: AreaAdmin[] = [
  {
    id: 1,
    nombre: 'Mantenimiento general',
    descripcion: 'Instalaciones eléctricas y sanitarias',
    activo: true,
    categoriasCount: 1,
    usuariosCount: 2,
    solicitudesCount: 3,
  },
  {
    id: 3,
    nombre: 'Tecnologías de la información',
    descripcion: 'Soporte de redes y cómputo',
    activo: true,
    categoriasCount: 1,
    usuariosCount: 3,
    solicitudesCount: 5,
  },
  {
    id: 5,
    nombre: 'Servicios generales',
    descripcion: 'Aulas y auditorios',
    activo: false,
    categoriasCount: 1,
    usuariosCount: 1,
    solicitudesCount: 0,
  },
]

const CATEGORIAS_MOCK: CategoriaAdmin[] = [
  {
    id: 10,
    nombre: 'Soporte informático',
    descripcion: 'Equipos y conectividad',
    areaId: 3,
    areaNombre: 'Tecnologías de la información',
    areaActiva: true,
    requiereUbicacion: false,
    activo: true,
    solicitudesCount: 4,
  },
  {
    id: 11,
    nombre: 'Mantenimiento',
    descripcion: null,
    areaId: 1,
    areaNombre: 'Mantenimiento general',
    areaActiva: true,
    requiereUbicacion: true,
    activo: false,
    solicitudesCount: 0,
  },
  {
    id: 12,
    nombre: 'Reserva de ambientes',
    descripcion: 'Auditorios y salas',
    areaId: 5,
    areaNombre: 'Servicios generales',
    areaActiva: false,
    requiereUbicacion: true,
    activo: true,
    solicitudesCount: 0,
  },
]

function renderCategorias(rol: Rol = 'ADMINISTRADOR') {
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
      <MemoryRouter initialEntries={['/admin/catalogos/categorias']}>
        <Routes>
          <Route element={<RequireAuth roles={['ADMINISTRADOR']} />}>
            <Route path="/admin/catalogos" element={<CatalogosLayout />}>
              <Route path="categorias" element={<CategoriasAdminPage />} />
            </Route>
          </Route>
        </Routes>
      </MemoryRouter>
    </AuthContext.Provider>,
  )
}

describe('CategoriasAdminPage — CRUD de categorías', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    vi.mocked(areasApi.fetchAreasAdmin).mockResolvedValue(AREAS_MOCK)
    vi.mocked(categoriasApi.fetchCategoriasAdmin).mockResolvedValue(CATEGORIAS_MOCK)
  })

  it('renderiza tabla con columnas requeridas y filtra por área, estado y búsqueda', async () => {
    renderCategorias()

    expect(screen.getByRole('link', { name: 'Categorías' })).toBeInTheDocument()

    const tabla = await screen.findByRole('table')
    expect(within(tabla).getByText('Soporte informático')).toBeInTheDocument()
    expect(within(tabla).getByText('Mantenimiento')).toBeInTheDocument()
    expect(within(tabla).getByText('Reserva de ambientes')).toBeInTheDocument()
    expect(within(tabla).getByText('Área inactiva (oculta en formulario)')).toBeInTheDocument()
    expect(within(tabla).getAllByText('Sí').length).toBeGreaterThanOrEqual(2)
    expect(within(tabla).getByText('No')).toBeInTheDocument()

    // Filtrar por área responsable
    fireEvent.change(screen.getByLabelText('Filtrar por área responsable'), { target: { value: '3' } })
    expect(within(screen.getByRole('table')).getByText('Soporte informático')).toBeInTheDocument()
    expect(within(screen.getByRole('table')).queryByText('Mantenimiento')).not.toBeInTheDocument()

    // Volver a todas las áreas y filtrar por estado Inactivas
    fireEvent.change(screen.getByLabelText('Filtrar por área responsable'), { target: { value: '' } })
    fireEvent.change(screen.getByLabelText('Filtrar por estado'), { target: { value: 'inactivas' } })
    expect(within(screen.getByRole('table')).getByText('Mantenimiento')).toBeInTheDocument()
    expect(within(screen.getByRole('table')).queryByText('Soporte informático')).not.toBeInTheDocument()

    // Volver a Todas y buscar por texto
    fireEvent.change(screen.getByLabelText('Filtrar por estado'), { target: { value: 'todas' } })
    fireEvent.change(screen.getByPlaceholderText('Buscar categoría por nombre, descripción o área'), {
      target: { value: 'auditorios' },
    })
    expect(within(screen.getByRole('table')).getByText('Reserva de ambientes')).toBeInTheDocument()
    expect(within(screen.getByRole('table')).queryByText('Soporte informático')).not.toBeInTheDocument()
  })

  it('valida el modal Crear categoría, lista solo áreas activas y maneja errores 409', async () => {
    vi.mocked(categoriasApi.crearCategoriaAdmin)
      .mockRejectedValueOnce(new ApiError(409, 'Ya existe una categoría con el nombre "Conectividad y redes".'))
      .mockResolvedValueOnce({
        id: 20,
        nombre: 'Conectividad y redes',
        descripcion: 'Wi-Fi y cableado',
        areaId: 3,
        areaNombre: 'Tecnologías de la información',
        areaActiva: true,
        requiereUbicacion: true,
        activo: true,
        solicitudesCount: 0,
      })

    renderCategorias()
    await screen.findByRole('table')

    fireEvent.click(screen.getByRole('button', { name: 'Nueva categoría' }))
    const dialog = screen.getByRole('dialog')

    // El selector de área en creación solo muestra áreas activas (excluye Servicios generales inactiva)
    const selectArea = within(dialog).getByLabelText(/Área responsable/i)
    const opciones = within(selectArea).getAllByRole('option').map((o) => o.textContent)
    expect(opciones).toContain('Mantenimiento general')
    expect(opciones).toContain('Tecnologías de la información')
    expect(opciones.join(' ')).not.toContain('Servicios generales')

    // Validación cliente con campos obligatorios vacíos
    fireEvent.click(within(dialog).getByRole('button', { name: 'Crear categoría' }))
    expect(within(dialog).getByText('Escribe el nombre de la categoría.')).toBeInTheDocument()
    expect(within(dialog).getByText('Selecciona un área responsable.')).toBeInTheDocument()
    expect(categoriasApi.crearCategoriaAdmin).not.toHaveBeenCalled()

    // Completar formulario y marcar Requiere ubicación
    fireEvent.change(within(dialog).getByLabelText(/^Nombre/i), {
      target: { value: 'Conectividad y redes' },
    })
    fireEvent.change(within(dialog).getByLabelText(/Descripción/i), {
      target: { value: 'Wi-Fi y cableado' },
    })
    fireEvent.change(selectArea, { target: { value: '3' } })
    fireEvent.click(within(dialog).getByLabelText(/Requiere ubicación/i))

    // Primer envío -> 409 visible
    fireEvent.click(within(dialog).getByRole('button', { name: 'Crear categoría' }))
    expect(
      await within(dialog).findByText('Ya existe una categoría con el nombre "Conectividad y redes".'),
    ).toBeInTheDocument()

    // Segundo envío -> éxito y cierre del modal
    fireEvent.click(within(dialog).getByRole('button', { name: 'Crear categoría' }))
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(categoriasApi.crearCategoriaAdmin).toHaveBeenLastCalledWith({
      nombre: 'Conectividad y redes',
      descripcion: 'Wi-Fi y cableado',
      areaId: 3,
      requiereUbicacion: true,
      activo: true,
    })
  })

  it('en edición exige elegir área activa cuando el área actual está inactiva', async () => {
    vi.mocked(categoriasApi.actualizarCategoriaAdmin).mockResolvedValue({
      ...CATEGORIAS_MOCK[2],
      areaId: 1,
      areaNombre: 'Mantenimiento general',
      areaActiva: true,
    })

    renderCategorias()
    const tabla = await screen.findByRole('table')
    const filaReserva = within(tabla).getByText('Reserva de ambientes').closest('tr')!

    fireEvent.click(within(filaReserva).getByRole('button', { name: 'Editar' }))
    const dialog = screen.getByRole('dialog')

    // Muestra el área actual inactiva deshabilitada y bloquea guardado hasta elegir una activa
    expect(within(dialog).getByRole('option', { name: 'Servicios generales (inactiva)' })).toBeDisabled()
    fireEvent.click(within(dialog).getByRole('button', { name: 'Guardar cambios' }))
    expect(within(dialog).getByText(/El área seleccionada está inactiva/i)).toBeInTheDocument()
    expect(categoriasApi.actualizarCategoriaAdmin).not.toHaveBeenCalled()

    // Reasignar a un área activa y guardar
    fireEvent.change(within(dialog).getByLabelText(/Área responsable/i), { target: { value: '1' } })
    fireEvent.click(within(dialog).getByRole('button', { name: 'Guardar cambios' }))

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(categoriasApi.actualizarCategoriaAdmin).toHaveBeenCalledWith(12, {
      nombre: 'Reserva de ambientes',
      descripcion: 'Auditorios y salas',
      areaId: 1,
      requiereUbicacion: true,
      activo: true,
    })
  })

  it('confirma desactivación y muestra mensaje claro ante 409 Conflict al eliminar', async () => {
    vi.mocked(categoriasApi.cambiarEstadoCategoriaAdmin).mockResolvedValue({
      ...CATEGORIAS_MOCK[0],
      activo: false,
    })
    vi.mocked(categoriasApi.eliminarCategoriaAdmin).mockRejectedValue(
      new ApiError(409, 'No se puede eliminar la categoría porque tiene 4 solicitudes asociadas. Desactívala en su lugar.'),
    )

    renderCategorias()
    const tabla = await screen.findByRole('table')
    const filaSoporte = within(tabla).getByText('Soporte informático').closest('tr')!

    // Intentar eliminar -> 409 visible
    fireEvent.click(within(filaSoporte).getByRole('button', { name: 'Eliminar' }))
    const dialogEliminar = screen.getByRole('dialog')
    fireEvent.click(within(dialogEliminar).getByRole('button', { name: 'Eliminar categoría' }))

    expect(
      await within(dialogEliminar).findByText(
        'No se puede eliminar la categoría porque tiene 4 solicitudes asociadas. Desactívala en su lugar.',
      ),
    ).toBeInTheDocument()

    fireEvent.click(within(dialogEliminar).getByRole('button', { name: 'Cancelar' }))
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()

    // Desactivar -> PATCH exitoso
    fireEvent.click(within(filaSoporte).getByRole('button', { name: 'Desactivar' }))
    const dialogEstado = screen.getByRole('dialog')
    fireEvent.click(within(dialogEstado).getByRole('button', { name: 'Desactivar' }))

    await waitFor(() => expect(categoriasApi.cambiarEstadoCategoriaAdmin).toHaveBeenCalledWith(10, false))
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  })

  it('elimina una categoría sin solicitudes, muestra confirmación y recarga la lista', async () => {
    vi.mocked(categoriasApi.eliminarCategoriaAdmin).mockResolvedValue(undefined)

    renderCategorias()
    const tabla = await screen.findByRole('table')
    const filaMantenimiento = within(tabla).getByText('Mantenimiento').closest('tr')!

    fireEvent.click(within(filaMantenimiento).getByRole('button', { name: 'Eliminar' }))
    const dialogEliminar = screen.getByRole('dialog')
    fireEvent.click(within(dialogEliminar).getByRole('button', { name: 'Eliminar categoría' }))

    await waitFor(() => expect(categoriasApi.eliminarCategoriaAdmin).toHaveBeenCalledWith(11))
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(screen.getByRole('status')).toHaveTextContent('Categoría "Mantenimiento" eliminada correctamente.')
    expect(categoriasApi.fetchCategoriasAdmin).toHaveBeenCalledTimes(2)
  })

  it('bloquea el acceso a /admin/catalogos/categorias para roles no administradores', () => {
    renderCategorias('ESTUDIANTE')
    expect(screen.getByText('No tienes acceso a esta sección')).toBeInTheDocument()
    expect(categoriasApi.fetchCategoriasAdmin).not.toHaveBeenCalled()
    expect(areasApi.fetchAreasAdmin).not.toHaveBeenCalled()
  })
})
