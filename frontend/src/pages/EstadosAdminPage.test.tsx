import { fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { CatalogosLayout } from '../features/admin/catalogos/CatalogosLayout'
import * as estadosApi from '../features/admin/estados/estadosApi'
import type { EstadoAdmin } from '../features/admin/estados/types'
import { AuthContext, type AuthContextValue } from '../features/auth/authContext'
import { RequireAuth } from '../features/auth/guards'
import { ApiError } from '../lib/api'
import type { Rol } from '../lib/domain'
import { EstadosAdminPage } from './EstadosAdminPage'

vi.mock('../features/admin/estados/estadosApi', () => ({
  fetchEstadosAdmin: vi.fn(),
  crearEstadoAdmin: vi.fn(),
  actualizarEstadoAdmin: vi.fn(),
  cambiarEstadoCatalogoAdmin: vi.fn(),
  eliminarEstadoAdmin: vi.fn(),
}))

const ESTADOS_MOCK: EstadoAdmin[] = [
  {
    id: 1,
    codigo: 'PENDIENTE',
    nombre: 'Pendiente',
    descripcion: 'Solicitud registrada a la espera de revisión inicial.',
    orden: 1,
    esFinal: false,
    esSistema: true,
    activo: true,
    solicitudesCount: 3,
    historialCount: 5,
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
    solicitudesCount: 1,
    historialCount: 1,
  },
  {
    id: 7,
    codigo: 'EN_ESPERA_REPUESTO',
    nombre: 'En espera de repuesto',
    descripcion: 'Aguardando llegada de repuestos.',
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
    historialCount: 2,
  },
]

function renderEstados(rol: Rol = 'ADMINISTRADOR') {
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
      <MemoryRouter initialEntries={['/admin/catalogos/estados']}>
        <Routes>
          <Route element={<RequireAuth roles={['ADMINISTRADOR']} />}>
            <Route path="/admin/catalogos" element={<CatalogosLayout />}>
              <Route path="estados" element={<EstadosAdminPage />} />
            </Route>
          </Route>
        </Routes>
      </MemoryRouter>
    </AuthContext.Provider>,
  )
}

describe('EstadosAdminPage — CRUD administrativo de estados', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    vi.mocked(estadosApi.fetchEstadosAdmin).mockResolvedValue(ESTADOS_MOCK)
  })

  it('renderiza las 7 columnas, estados Sistema y Personalizado y StatusChip seguro con clave de Object.prototype', async () => {
    vi.mocked(estadosApi.fetchEstadosAdmin).mockResolvedValueOnce([
      ...ESTADOS_MOCK,
      {
        id: 9,
        codigo: 'CONSTRUCTOR_CUSTOM',
        nombre: 'constructor',
        descripcion: 'Clave reservada de Object.prototype',
        orden: 9,
        esFinal: false,
        esSistema: false,
        activo: true,
        solicitudesCount: 0,
        historialCount: 0,
      },
    ])

    renderEstados()

    expect(screen.getByRole('link', { name: 'Estados' })).toBeInTheDocument()
    const tabla = await screen.findByRole('table')

    // 7 encabezados exactos
    const encabezados = within(tabla).getAllByRole('columnheader').map((th) => th.textContent)
    expect(encabezados).toEqual([
      'Orden',
      'Nombre',
      'Descripción',
      'Tipo',
      '¿Es final?',
      'Estado',
      'Acciones',
    ])

    // Fila Pendiente (Sistema, no final)
    const filaPendiente = within(tabla).getByText('PENDIENTE').closest('tr')!
    expect(within(filaPendiente).getByText('Pendiente')).toBeInTheDocument()
    expect(within(filaPendiente).getByText('Sistema')).toBeInTheDocument()
    expect(within(filaPendiente).getByText('No')).toBeInTheDocument()
    expect(within(filaPendiente).getByText('Activo')).toBeInTheDocument()
    expect(within(filaPendiente).getByText('3 solicitudes · 5 movimientos en historial')).toBeInTheDocument()

    // Fila Cerrado (Sistema, final)
    const filaCerrado = within(tabla).getByText('CERRADO').closest('tr')!
    expect(within(filaCerrado).getByText('Sí')).toBeInTheDocument()

    // Fila personalizada y clave Object.prototype en StatusChip con tono neutro seguro
    const chipPersonalizado = within(tabla).getByText('En espera de repuesto')
    expect(chipPersonalizado).toHaveClass('bg-subtle-soft', 'text-subtle')

    const chipConstructor = within(tabla).getByText('constructor')
    expect(chipConstructor).toHaveClass('bg-subtle-soft', 'text-subtle')
    expect(chipConstructor.className).not.toContain('undefined')
  })

  it('protege los estados Sistema en la tabla y permite editar solo la descripción en el modal', async () => {
    vi.mocked(estadosApi.actualizarEstadoAdmin).mockResolvedValueOnce({
      ...ESTADOS_MOCK[0],
      descripcion: 'Descripción editada para Pendiente.',
    })

    renderEstados()
    const tabla = await screen.findByRole('table')
    const filaPendiente = within(tabla).getByText('PENDIENTE').closest('tr')!

    const btnDesactivar = within(filaPendiente).getByRole('button', { name: 'Desactivar' })
    const btnEliminar = within(filaPendiente).getByRole('button', { name: 'Eliminar' })
    expect(btnDesactivar).toBeDisabled()
    expect(btnEliminar).toBeDisabled()
    expect(btnDesactivar).toHaveAttribute(
      'title',
      'Estado base del ciclo de vida: no se puede desactivar ni eliminar',
    )
    expect(btnEliminar).toHaveAttribute(
      'title',
      'Estado base del ciclo de vida: no se puede desactivar ni eliminar',
    )

    // Abrir modal Editar en estado Sistema
    fireEvent.click(within(filaPendiente).getByRole('button', { name: 'Editar' }))
    const dialog = screen.getByRole('dialog')

    expect(within(dialog).getByLabelText(/^Nombre/i)).toBeDisabled()
    expect(within(dialog).getByLabelText(/^Código/i)).toBeDisabled()
    expect(within(dialog).getByLabelText(/^Orden/i)).toBeDisabled()
    expect(within(dialog).getByLabelText(/¿Es estado final\?/i)).toBeDisabled()
    expect(within(dialog).getByLabelText(/Estado activo/i)).toBeDisabled()

    const campoDescripcion = within(dialog).getByLabelText(/^Descripción/i)
    expect(campoDescripcion).toBeEnabled()
    fireEvent.change(campoDescripcion, { target: { value: '  Descripción editada para Pendiente.  ' } })
    fireEvent.click(within(dialog).getByRole('button', { name: 'Guardar cambios' }))

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(estadosApi.actualizarEstadoAdmin).toHaveBeenCalledWith(1, {
      codigo: 'PENDIENTE',
      nombre: 'Pendiente',
      descripcion: 'Descripción editada para Pendiente.',
      orden: 1,
      esFinal: false,
      activo: true,
    })
    expect(screen.getByRole('status')).toHaveTextContent('Estado "Pendiente" actualizado correctamente.')
  })

  it('valida formulario de creación, sugiere código desde nombre, maneja 409 y crea estado personalizado', async () => {
    vi.mocked(estadosApi.crearEstadoAdmin)
      .mockRejectedValueOnce(new ApiError(409, 'Ya existe un estado con el código "EN_PAUSA".'))
      .mockResolvedValueOnce({
        id: 10,
        codigo: 'EN_PAUSA',
        nombre: 'En pausa',
        descripcion: 'Pausa temporal',
        orden: 9,
        esFinal: false,
        esSistema: false,
        activo: true,
        solicitudesCount: 0,
        historialCount: 0,
      })

    renderEstados()
    await screen.findByRole('table')

    fireEvent.click(screen.getByRole('button', { name: 'Nuevo estado' }))
    const dialog = screen.getByRole('dialog')

    // Enviar vacío -> muestra errores obligatorios sin llamar API
    fireEvent.click(within(dialog).getByRole('button', { name: 'Crear estado' }))
    expect(within(dialog).getByText('Escribe el nombre del estado.')).toBeInTheDocument()
    expect(within(dialog).getByText('Escribe el código del estado.')).toBeInTheDocument()
    expect(estadosApi.crearEstadoAdmin).not.toHaveBeenCalled()

    // Escribir nombre -> autopropone código en UPPER_SNAKE_CASE
    fireEvent.change(within(dialog).getByLabelText(/^Nombre/i), { target: { value: 'En pausa' } })
    expect(within(dialog).getByLabelText(/^Código/i)).toHaveValue('EN_PAUSA')

    // Probar formato inválido de código
    fireEvent.change(within(dialog).getByLabelText(/^Código/i), { target: { value: 'en-pausa!' } })
    fireEvent.click(within(dialog).getByRole('button', { name: 'Crear estado' }))
    expect(
      within(dialog).getByText(/solo letras mayúsculas, números y guiones bajos/i),
    ).toBeInTheDocument()
    expect(estadosApi.crearEstadoAdmin).not.toHaveBeenCalled()

    // Corregir código y llenar descripción (dejar orden vacío -> null)
    fireEvent.change(within(dialog).getByLabelText(/^Código/i), { target: { value: 'en_pausa' } })
    fireEvent.change(within(dialog).getByLabelText(/^Descripción/i), { target: { value: 'Pausa temporal' } })

    // Primer envío -> 409 visible
    fireEvent.click(within(dialog).getByRole('button', { name: 'Crear estado' }))
    expect(
      await within(dialog).findByText('Ya existe un estado con el código "EN_PAUSA".'),
    ).toBeInTheDocument()

    // Segundo envío -> éxito y cierre
    fireEvent.click(within(dialog).getByRole('button', { name: 'Crear estado' }))
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(estadosApi.crearEstadoAdmin).toHaveBeenLastCalledWith({
      codigo: 'EN_PAUSA',
      nombre: 'En pausa',
      descripcion: 'Pausa temporal',
      orden: null,
      esFinal: false,
      activo: true,
    })
  })

  it('permite editar, cambiar disponibilidad y eliminar estados personalizados manejando 409 en confirmación', async () => {
    vi.mocked(estadosApi.actualizarEstadoAdmin).mockResolvedValueOnce({
      ...ESTADOS_MOCK[2],
      nombre: 'Espera de insumos',
      codigo: 'ESPERA_INSUMOS',
      orden: 11,
      esFinal: true,
    })
    vi.mocked(estadosApi.cambiarEstadoCatalogoAdmin).mockResolvedValueOnce({
      ...ESTADOS_MOCK[2],
      activo: false,
    })
    vi.mocked(estadosApi.eliminarEstadoAdmin)
      .mockRejectedValueOnce(
        new ApiError(
          409,
          'No se puede eliminar el estado porque está referenciado por 2 movimientos de historial. Desactívalo en su lugar.',
        ),
      )
      .mockResolvedValueOnce(undefined)

    renderEstados()
    const tabla = await screen.findByRole('table')

    // Editar estado personalizado
    const filaPersonalizado = within(tabla).getByText('EN_ESPERA_REPUESTO').closest('tr')!
    fireEvent.click(within(filaPersonalizado).getByRole('button', { name: 'Editar' }))
    const dialogEditar = screen.getByRole('dialog')
    fireEvent.change(within(dialogEditar).getByLabelText(/^Nombre/i), { target: { value: 'Espera de insumos' } })
    fireEvent.change(within(dialogEditar).getByLabelText(/^Código/i), { target: { value: 'ESPERA_INSUMOS' } })
    fireEvent.change(within(dialogEditar).getByLabelText(/^Orden/i), { target: { value: '11' } })
    fireEvent.click(within(dialogEditar).getByLabelText(/¿Es estado final\?/i))
    fireEvent.click(within(dialogEditar).getByRole('button', { name: 'Guardar cambios' }))

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(estadosApi.actualizarEstadoAdmin).toHaveBeenCalledWith(7, {
      codigo: 'ESPERA_INSUMOS',
      nombre: 'Espera de insumos',
      descripcion: 'Aguardando llegada de repuestos.',
      orden: 11,
      esFinal: true,
      activo: true,
    })

    // Desactivar estado personalizado con confirmación tras recarga
    const tablaTrasEdicion = await screen.findByRole('table')
    const filaParaDesactivar = within(tablaTrasEdicion).getByText('EN_ESPERA_REPUESTO').closest('tr')!
    fireEvent.click(within(filaParaDesactivar).getByRole('button', { name: 'Desactivar' }))
    const dialogEstado = screen.getByRole('dialog')
    fireEvent.click(within(dialogEstado).getByRole('button', { name: 'Desactivar' }))
    await waitFor(() => expect(estadosApi.cambiarEstadoCatalogoAdmin).toHaveBeenCalledWith(7, false))
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())

    // Intentar eliminar estado con historial -> 409 visible dentro del diálogo
    const tablaTrasDesactivar = await screen.findByRole('table')
    const filaAnulado = within(tablaTrasDesactivar).getByText('ANULADO_AREA').closest('tr')!
    fireEvent.click(within(filaAnulado).getByRole('button', { name: 'Eliminar' }))
    const dialogEliminarBloqueado = screen.getByRole('dialog')
    fireEvent.click(within(dialogEliminarBloqueado).getByRole('button', { name: 'Eliminar estado' }))
    expect(
      await within(dialogEliminarBloqueado).findByText(
        'No se puede eliminar el estado porque está referenciado por 2 movimientos de historial. Desactívalo en su lugar.',
      ),
    ).toBeInTheDocument()
    fireEvent.click(within(dialogEliminarBloqueado).getByRole('button', { name: 'Cancelar' }))

    // Eliminar estado personalizado libre -> éxito y recarga
    const filaLibre = within(screen.getByRole('table')).getByText('EN_ESPERA_REPUESTO').closest('tr')!
    fireEvent.click(within(filaLibre).getByRole('button', { name: 'Eliminar' }))
    const dialogEliminarLibre = screen.getByRole('dialog')
    fireEvent.click(within(dialogEliminarLibre).getByRole('button', { name: 'Eliminar estado' }))
    await waitFor(() => expect(estadosApi.eliminarEstadoAdmin).toHaveBeenLastCalledWith(7))
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(screen.getByRole('status')).toHaveTextContent('Estado "En espera de repuesto" eliminado correctamente.')
  })

  it('aplica filtros combinados de búsqueda, tipo y estado y permite limpiarlos', async () => {
    renderEstados()
    await screen.findByRole('table')

    fireEvent.change(screen.getByLabelText('Filtrar por tipo'), { target: { value: 'personalizado' } })
    fireEvent.change(screen.getByLabelText('Filtrar por estado'), { target: { value: 'inactivos' } })
    expect(within(screen.getByRole('table')).getByText('Anulado por área')).toBeInTheDocument()
    expect(within(screen.getByRole('table')).queryByText('Pendiente')).not.toBeInTheDocument()
    expect(within(screen.getByRole('table')).queryByText('En espera de repuesto')).not.toBeInTheDocument()

    // Búsqueda sin coincidencias -> muestra estado vacío con botón Quitar filtros
    fireEvent.change(screen.getByPlaceholderText('Buscar estado por nombre, código o descripción'), {
      target: { value: 'inexistente-xyz' },
    })
    expect(screen.getByText('No hay estados que coincidan')).toBeInTheDocument()

    fireEvent.click(screen.getByRole('button', { name: 'Quitar filtros' }))
    const tablaRestaurada = screen.getByRole('table')
    expect(within(tablaRestaurada).getByText('Pendiente')).toBeInTheDocument()
    expect(within(tablaRestaurada).getByText('En espera de repuesto')).toBeInTheDocument()
    expect(within(tablaRestaurada).getByText('Anulado por área')).toBeInTheDocument()
  })

  it('bloquea el acceso a /admin/catalogos/estados para roles no administradores', () => {
    renderEstados('ESTUDIANTE')
    expect(screen.getByText('No tienes acceso a esta sección')).toBeInTheDocument()
    expect(estadosApi.fetchEstadosAdmin).not.toHaveBeenCalled()
  })
})
