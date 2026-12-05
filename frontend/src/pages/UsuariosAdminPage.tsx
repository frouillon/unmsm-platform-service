import { useState } from 'react'
import { Button } from '../components/ui/Button'
import { EmptyState } from '../components/ui/EmptyState'
import { Icon } from '../components/ui/Icon'
import { LoadError } from '../components/ui/LoadError'
import { PageHeader } from '../components/ui/PageHeader'
import { fetchAreasAdmin } from '../features/admin/areas/areasApi'
import type { AreaAdmin } from '../features/admin/areas/types'
import { ConfirmarAccionModal } from '../features/admin/catalogos/ConfirmarAccionModal'
import { UsuarioFormModal } from '../features/admin/usuarios/components/UsuarioFormModal'
import type {
  FiltroEstadoUsuario,
  GuardarUsuarioPayload,
  RolAdmin,
  UsuarioAdmin,
} from '../features/admin/usuarios/types'
import {
  actualizarUsuarioAdmin,
  cambiarEstadoUsuarioAdmin,
  crearUsuarioAdmin,
  fetchRolesAdmin,
  fetchUsuariosAdmin,
} from '../features/admin/usuarios/usuariosApi'
import { filtrarUsuarios } from '../features/admin/usuarios/validacion'
import { useAuth } from '../features/auth/useAuth'
import { ROL_LABEL } from '../lib/domain'
import { useApi } from '../lib/useApi'

const selectClass =
  'h-10 rounded border border-line bg-field px-2.5 text-[13px] text-ink focus:border-primary focus:outline-2 focus:outline-offset-1 focus:outline-primary max-sm:min-h-11 max-sm:text-base'

type ModalFormulario = { modo: 'crear' } | { modo: 'editar'; usuario: UsuarioAdmin }
type DatosUsuarios = { usuarios: UsuarioAdmin[]; roles: RolAdmin[]; areas: AreaAdmin[] }

const cargarDatos = async (): Promise<DatosUsuarios> => {
  const [usuarios, roles, areas] = await Promise.all([
    fetchUsuariosAdmin(),
    fetchRolesAdmin(),
    fetchAreasAdmin(),
  ])
  return { usuarios, roles, areas }
}

function EstadoBadge({ activo }: { activo: boolean }) {
  return (
    <span
      className={`inline-flex items-center gap-1.5 rounded-full px-2.5 py-0.5 text-xs font-semibold whitespace-nowrap ${
        activo ? 'bg-ok-soft text-ok' : 'bg-subtle-soft text-subtle'
      }`}
    >
      <span aria-hidden className={`size-1.5 rounded-full ${activo ? 'bg-ok' : 'bg-subtle'}`} />
      {activo ? 'Activo' : 'Inactivo'}
    </span>
  )
}

export function UsuariosAdminPage() {
  const { usuario: actual } = useAuth()
  const datosApi = useApi(cargarDatos, 'admin-usuarios')
  const [busqueda, setBusqueda] = useState('')
  const [filtroRolId, setFiltroRolId] = useState<number | null>(null)
  const [filtroEstado, setFiltroEstado] = useState<FiltroEstadoUsuario>('todos')
  const [modalForm, setModalForm] = useState<ModalFormulario | null>(null)
  const [confirmEstado, setConfirmEstado] = useState<UsuarioAdmin | null>(null)
  const [mensajeExito, setMensajeExito] = useState<string | null>(null)

  const todos = datosApi.data?.usuarios ?? []
  const roles = datosApi.data?.roles ?? []
  const areas = datosApi.data?.areas ?? []
  const filtrados = filtrarUsuarios(todos, busqueda, filtroRolId, filtroEstado)
  const hayFiltros = Boolean(busqueda.trim() || filtroRolId != null || filtroEstado !== 'todos')

  const limpiarFiltros = () => {
    setBusqueda('')
    setFiltroRolId(null)
    setFiltroEstado('todos')
  }

  const handleGuardar = async (payload: GuardarUsuarioPayload) => {
    if (modalForm?.modo === 'editar') {
      const actualizado = await actualizarUsuarioAdmin(modalForm.usuario.id, payload)
      setMensajeExito(`Usuario "${actualizado.nombres}" actualizado correctamente.`)
    } else {
      const creado = await crearUsuarioAdmin(payload)
      setMensajeExito(`Usuario "${creado.nombres}" registrado correctamente.`)
    }
    setModalForm(null)
    datosApi.reload()
  }

  const handleConfirmarEstado = async () => {
    if (!confirmEstado) return
    const nuevoEstado = !confirmEstado.activo
    await cambiarEstadoUsuarioAdmin(confirmEstado.id, nuevoEstado)
    setMensajeExito(
      nuevoEstado
        ? `Usuario "${confirmEstado.nombres}" activado correctamente.`
        : `Usuario "${confirmEstado.nombres}" desactivado correctamente.`,
    )
    setConfirmEstado(null)
    datosApi.reload()
  }

  return (
    <>
      <PageHeader
        title="Usuarios"
        subtitle="Gestiona las cuentas institucionales, roles asignados y acceso al sistema."
      />

      {mensajeExito && (
        <div
          role="status"
          className="mb-4 flex items-center justify-between gap-3 rounded-md border border-ok/30 bg-ok-soft px-4 py-2.5 text-[13px] font-medium text-ok"
        >
          <span className="flex items-center gap-2">
            <Icon name="check" className="size-4" />
            {mensajeExito}
          </span>
          <button
            type="button"
            onClick={() => setMensajeExito(null)}
            aria-label="Ocultar aviso"
            className="rounded p-1 hover:bg-ok/10"
          >
            <Icon name="x" className="size-3.5" />
          </button>
        </div>
      )}

      <div className="overflow-hidden rounded-card border border-line bg-surface">
        <div
          role="search"
          className="flex flex-wrap items-center gap-2.5 border-b border-line bg-toolbar px-4 py-3.5"
        >
          <label className="relative min-w-0 flex-[1_1_220px]">
            <span className="sr-only">Buscar usuario</span>
            <Icon name="search" className="pointer-events-none absolute top-[11px] left-3 size-[18px] text-muted" />
            <input
              type="search"
              value={busqueda}
              onChange={(e) => setBusqueda(e.target.value)}
              placeholder="Buscar por nombre, correo o área"
              className={`${selectClass} w-full pl-[38px]`}
            />
          </label>

          <select
            aria-label="Filtrar por rol"
            value={filtroRolId ?? ''}
            onChange={(e) => setFiltroRolId(e.target.value ? Number(e.target.value) : null)}
            className={selectClass}
          >
            <option value="">Todos los roles</option>
            {roles.map((r) => (
              <option key={r.id} value={r.id}>
                {ROL_LABEL[r.nombre] ?? r.nombre}
              </option>
            ))}
          </select>

          <select
            aria-label="Filtrar por estado"
            value={filtroEstado}
            onChange={(e) => setFiltroEstado(e.target.value as FiltroEstadoUsuario)}
            className={selectClass}
          >
            <option value="todos">Todos</option>
            <option value="activos">Activos</option>
            <option value="inactivos">Inactivos</option>
          </select>

          <Button
            variant="primary"
            disabled={datosApi.status !== 'success'}
            onClick={() => {
              setMensajeExito(null)
              setModalForm({ modo: 'crear' })
            }}
          >
            <Icon name="plus" className="size-4" />
            Nuevo usuario
          </Button>
        </div>

        {datosApi.status === 'error' ? (
          <LoadError message={datosApi.error.message} onRetry={datosApi.reload} />
        ) : datosApi.status === 'loading' ? (
          <div aria-label="Cargando usuarios" className="grid gap-3 p-5">
            {[0, 1, 2, 3].map((i) => (
              <span key={i} className="h-10 animate-pulse rounded bg-line-soft" />
            ))}
          </div>
        ) : filtrados.length === 0 ? (
          <EmptyState
            icon="search"
            title="No hay usuarios que coincidan"
            description="Prueba con otro término de búsqueda o cambia los filtros."
          >
            {hayFiltros && (
              <Button size="sm" onClick={limpiarFiltros}>
                Quitar filtros
              </Button>
            )}
          </EmptyState>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full min-w-[780px] border-collapse text-[13px]">
              <thead>
                <tr className="bg-table-head text-left text-[10px] tracking-[.05em] text-table-head-text uppercase">
                  <th scope="col" className="border-b border-line px-5 py-2.5 font-semibold">
                    Usuario
                  </th>
                  <th scope="col" className="border-b border-line px-5 py-2.5 font-semibold">
                    Rol
                  </th>
                  <th scope="col" className="border-b border-line px-5 py-2.5 font-semibold">
                    Área
                  </th>
                  <th scope="col" className="border-b border-line px-5 py-2.5 font-semibold">
                    Estado
                  </th>
                  <th scope="col" className="border-b border-line px-5 py-2.5 text-right font-semibold">
                    Acciones
                  </th>
                </tr>
              </thead>
              <tbody>
                {filtrados.map((u) => {
                  const esPropio = actual?.id === u.id
                  return (
                    <tr key={u.id} className="border-b border-line-soft last:border-b-0 hover:bg-row-hover">
                      <td className="px-5 py-3.5 align-top">
                        <div className="font-semibold text-ink">
                          {u.nombres} {esPropio && <span className="text-xs font-normal text-muted">(tú)</span>}
                        </div>
                        <div className="mt-0.5 text-xs text-muted">{u.correo}</div>
                      </td>
                      <td className="px-5 py-3.5 align-top font-medium text-ink">
                        {ROL_LABEL[u.rolNombre] ?? u.rolNombre}
                      </td>
                      <td className={`px-5 py-3.5 align-top ${u.areaNombre ? 'text-ink' : 'text-muted'}`}>
                        {u.areaNombre ?? 'Sin área'}
                      </td>
                      <td className="px-5 py-3.5 align-top">
                        <EstadoBadge activo={u.activo} />
                      </td>
                      <td className="px-5 py-3.5 text-right align-top whitespace-nowrap">
                        <div className="inline-flex items-center gap-1.5">
                          <Button
                            size="sm"
                            onClick={() => {
                              setMensajeExito(null)
                              setModalForm({ modo: 'editar', usuario: u })
                            }}
                          >
                            Editar
                          </Button>
                          <Button
                            size="sm"
                            disabled={esPropio && u.activo}
                            title={esPropio && u.activo ? 'No puedes desactivar tu propia cuenta' : undefined}
                            onClick={() => {
                              setMensajeExito(null)
                              setConfirmEstado(u)
                            }}
                          >
                            {u.activo ? 'Desactivar' : 'Activar'}
                          </Button>
                        </div>
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        )}

        {datosApi.status === 'success' && todos.length > 0 && (
          <p className="border-t border-line px-5 py-3 text-[13px] text-muted">
            Mostrando {filtrados.length} de {todos.length} {todos.length === 1 ? 'usuario' : 'usuarios'}
            {hayFiltros && filtrados.length > 0 && (
              <>
                {' · '}
                <button
                  type="button"
                  onClick={limpiarFiltros}
                  className="font-semibold text-primary hover:underline"
                >
                  Quitar filtros
                </button>
              </>
            )}
          </p>
        )}
      </div>

      {modalForm && (
        <UsuarioFormModal
          key={modalForm.modo === 'editar' ? `editar-${modalForm.usuario.id}` : 'crear'}
          usuario={modalForm.modo === 'editar' ? modalForm.usuario : null}
          roles={roles}
          areas={areas}
          onClose={() => setModalForm(null)}
          onSave={handleGuardar}
        />
      )}

      {confirmEstado && (
        <ConfirmarAccionModal
          key={`estado-${confirmEstado.id}`}
          titulo={
            confirmEstado.activo
              ? `Desactivar a "${confirmEstado.nombres}"`
              : `Activar a "${confirmEstado.nombres}"`
          }
          descripcion={
            confirmEstado.activo
              ? 'El usuario ya no podrá iniciar sesión en el portal, pero su historial de solicitudes y comentarios se conservará.'
              : 'El usuario podrá volver a iniciar sesión con sus credenciales institucionales.'
          }
          confirmarTexto={confirmEstado.activo ? 'Desactivar' : 'Activar'}
          peligroso={confirmEstado.activo}
          onClose={() => setConfirmEstado(null)}
          onConfirm={handleConfirmarEstado}
        />
      )}
    </>
  )
}