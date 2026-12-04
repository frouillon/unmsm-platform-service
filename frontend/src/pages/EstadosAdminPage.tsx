import { useState } from 'react'
import { Button } from '../components/ui/Button'
import { EmptyState } from '../components/ui/EmptyState'
import { Icon } from '../components/ui/Icon'
import { LoadError } from '../components/ui/LoadError'
import { StatusChip } from '../components/ui/StatusChip'
import { ConfirmarAccionModal } from '../features/admin/catalogos/ConfirmarAccionModal'
import { EstadoFormModal } from '../features/admin/estados/components/EstadoFormModal'
import {
  actualizarEstadoAdmin,
  cambiarEstadoCatalogoAdmin,
  crearEstadoAdmin,
  eliminarEstadoAdmin,
  fetchEstadosAdmin,
} from '../features/admin/estados/estadosApi'
import type {
  EstadoAdmin,
  FiltroEstadoCatalogo,
  FiltroTipoEstado,
  GuardarEstadoPayload,
} from '../features/admin/estados/types'
import { filtrarEstados, resumenUsoEstado } from '../features/admin/estados/validacion'
import { useApi } from '../lib/useApi'

const selectClass =
  'h-10 rounded border border-line bg-field px-2.5 text-[13px] text-ink focus:border-primary focus:outline-2 focus:outline-offset-1 focus:outline-primary max-sm:min-h-11 max-sm:text-base'

const TOOLTIP_SISTEMA = 'Estado base del ciclo de vida: no se puede desactivar ni eliminar'
const AVISO_SISTEMA_ID = 'aviso-proteccion-estados-sistema'

type ModalFormulario = { modo: 'crear' } | { modo: 'editar'; estado: EstadoAdmin }
type ModalConfirmacion =
  | { tipo: 'estado'; estado: EstadoAdmin }
  | { tipo: 'eliminar'; estado: EstadoAdmin }

function TipoBadge({ esSistema }: { esSistema: boolean }) {
  return (
    <span
      className={`inline-flex items-center gap-1 rounded-full px-2.5 py-0.5 text-xs font-semibold whitespace-nowrap ${
        esSistema ? 'bg-primary-soft text-primary' : 'bg-line-soft text-muted'
      }`}
    >
      {esSistema && <Icon name="lock" className="size-3" />}
      {esSistema ? 'Sistema' : 'Personalizado'}
    </span>
  )
}

function DisponibilidadBadge({ activo }: { activo: boolean }) {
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

export function EstadosAdminPage() {
  const estadosApi = useApi(fetchEstadosAdmin, 'admin-estados')
  const [busqueda, setBusqueda] = useState('')
  const [filtroTipo, setFiltroTipo] = useState<FiltroTipoEstado>('todos')
  const [filtroEstado, setFiltroEstado] = useState<FiltroEstadoCatalogo>('todos')
  const [modalForm, setModalForm] = useState<ModalFormulario | null>(null)
  const [modalConfirm, setModalConfirm] = useState<ModalConfirmacion | null>(null)
  const [mensajeExito, setMensajeExito] = useState<string | null>(null)

  const todos = estadosApi.data ?? []
  const filtrados = filtrarEstados(todos, busqueda, filtroTipo, filtroEstado)
  const hayFiltros = Boolean(busqueda.trim() || filtroTipo !== 'todos' || filtroEstado !== 'todos')

  const limpiarFiltros = () => {
    setBusqueda('')
    setFiltroTipo('todos')
    setFiltroEstado('todos')
  }

  const handleGuardar = async (payload: GuardarEstadoPayload) => {
    if (modalForm?.modo === 'editar') {
      const actualizado = await actualizarEstadoAdmin(modalForm.estado.id, payload)
      setMensajeExito(`Estado "${actualizado.nombre}" actualizado correctamente.`)
    } else {
      const creado = await crearEstadoAdmin(payload)
      setMensajeExito(`Estado "${creado.nombre}" registrado correctamente.`)
    }
    setModalForm(null)
    estadosApi.reload()
  }

  const handleConfirmar = async () => {
    if (!modalConfirm) return
    const { estado } = modalConfirm
    if (modalConfirm.tipo === 'estado') {
      const nuevoEstado = !estado.activo
      await cambiarEstadoCatalogoAdmin(estado.id, nuevoEstado)
      setMensajeExito(
        nuevoEstado
          ? `Estado "${estado.nombre}" activado correctamente.`
          : `Estado "${estado.nombre}" desactivado correctamente.`,
      )
    } else {
      await eliminarEstadoAdmin(estado.id)
      setMensajeExito(`Estado "${estado.nombre}" eliminado correctamente.`)
    }
    setModalConfirm(null)
    estadosApi.reload()
  }

  return (
    <section aria-label="Gestión de estados de solicitud">
      <div
        id={AVISO_SISTEMA_ID}
        role="note"
        className="mb-4 flex items-start gap-2.5 rounded-md border border-primary/25 bg-primary-soft px-4 py-3 text-[13px] text-ink"
      >
        <Icon name="shield" className="mt-0.5 size-4 text-primary" />
        <span>
          Los 6 estados base del ciclo de vida están protegidos: no se pueden desactivar ni eliminar y solo admiten editar su descripción.
        </span>
      </div>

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
          <label className="relative min-w-0 flex-[1_1_240px]">
            <span className="sr-only">Buscar estado</span>
            <Icon name="search" className="pointer-events-none absolute top-[11px] left-3 size-[18px] text-muted" />
            <input
              type="search"
              value={busqueda}
              onChange={(e) => setBusqueda(e.target.value)}
              placeholder="Buscar estado por nombre, código o descripción"
              className={`${selectClass} w-full pl-[38px]`}
            />
          </label>

          <select
            aria-label="Filtrar por tipo"
            value={filtroTipo}
            onChange={(e) => setFiltroTipo(e.target.value as FiltroTipoEstado)}
            className={selectClass}
          >
            <option value="todos">Todos los tipos</option>
            <option value="sistema">Sistema</option>
            <option value="personalizado">Personalizado</option>
          </select>

          <select
            aria-label="Filtrar por estado"
            value={filtroEstado}
            onChange={(e) => setFiltroEstado(e.target.value as FiltroEstadoCatalogo)}
            className={selectClass}
          >
            <option value="todos">Todos</option>
            <option value="activos">Activos</option>
            <option value="inactivos">Inactivos</option>
          </select>

          <Button
            variant="primary"
            disabled={estadosApi.status !== 'success'}
            onClick={() => {
              setMensajeExito(null)
              setModalForm({ modo: 'crear' })
            }}
          >
            <Icon name="plus" className="size-4" />
            Nuevo estado
          </Button>
        </div>

        {estadosApi.status === 'error' ? (
          <LoadError message={estadosApi.error.message} onRetry={estadosApi.reload} />
        ) : estadosApi.status === 'loading' ? (
          <div aria-label="Cargando estados" className="grid gap-3 p-5">
            {[0, 1, 2, 3, 4, 5].map((i) => (
              <span key={i} className="h-10 animate-pulse rounded bg-line-soft" />
            ))}
          </div>
        ) : todos.length === 0 ? (
          <EmptyState
            icon="layers"
            title="Aún no hay estados registrados"
            description="Crea el primer estado para configurar el catálogo administrativo."
          >
            <Button variant="primary" size="sm" onClick={() => setModalForm({ modo: 'crear' })}>
              Nuevo estado
            </Button>
          </EmptyState>
        ) : filtrados.length === 0 ? (
          <EmptyState
            icon="search"
            title="No hay estados que coincidan"
            description="Prueba con otro término de búsqueda o cambia los filtros de tipo y estado."
          >
            <Button size="sm" onClick={limpiarFiltros}>
              Quitar filtros
            </Button>
          </EmptyState>
        ) : (
          <>
            <div className="overflow-x-auto max-md:hidden">
              <table className="w-full min-w-[920px] border-collapse text-[13px]">
                <thead>
                  <tr className="bg-table-head text-left text-[10px] tracking-[.05em] text-table-head-text uppercase">
                    <th scope="col" className="border-b border-line px-4 py-2.5 font-semibold whitespace-nowrap">
                      Orden
                    </th>
                    <th scope="col" className="border-b border-line px-4 py-2.5 font-semibold whitespace-nowrap">
                      Nombre
                    </th>
                    <th scope="col" className="border-b border-line px-4 py-2.5 font-semibold whitespace-nowrap">
                      Descripción
                    </th>
                    <th scope="col" className="border-b border-line px-4 py-2.5 font-semibold whitespace-nowrap">
                      Tipo
                    </th>
                    <th scope="col" className="border-b border-line px-4 py-2.5 font-semibold whitespace-nowrap">
                      ¿Es final?
                    </th>
                    <th scope="col" className="border-b border-line px-4 py-2.5 font-semibold whitespace-nowrap">
                      Estado
                    </th>
                    <th scope="col" className="border-b border-line px-4 py-2.5 text-right font-semibold whitespace-nowrap">
                      Acciones
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {filtrados.map((estado) => (
                    <tr key={estado.id} className="border-b border-line-soft last:border-b-0 hover:bg-row-hover">
                      <td className="px-4 py-3.5 align-top whitespace-nowrap font-mono text-ink">
                        {estado.orden}
                      </td>
                      <td className="px-4 py-3.5 align-top">
                        <StatusChip estado={estado.nombre} />
                        <div className="mt-1 font-mono text-[11px] text-muted">{estado.codigo}</div>
                        <div className="mt-0.5 text-xs text-muted">
                          {resumenUsoEstado(estado.solicitudesCount, estado.historialCount)}
                        </div>
                      </td>
                      <td className="max-w-[260px] px-4 py-3.5 align-top text-muted">
                        {estado.descripcion ?? '—'}
                      </td>
                      <td className="px-4 py-3.5 align-top">
                        <TipoBadge esSistema={estado.esSistema} />
                      </td>
                      <td className="px-4 py-3.5 align-top whitespace-nowrap font-medium text-ink">
                        {estado.esFinal ? 'Sí' : 'No'}
                      </td>
                      <td className="px-4 py-3.5 align-top">
                        <DisponibilidadBadge activo={estado.activo} />
                      </td>
                      <td className="px-4 py-3.5 text-right align-top whitespace-nowrap">
                        <div className="inline-flex items-center gap-1.5">
                          <Button
                            size="sm"
                            onClick={() => {
                              setMensajeExito(null)
                              setModalForm({ modo: 'editar', estado })
                            }}
                          >
                            Editar
                          </Button>
                          <Button
                            size="sm"
                            disabled={estado.esSistema}
                            title={estado.esSistema ? TOOLTIP_SISTEMA : undefined}
                            aria-describedby={estado.esSistema ? AVISO_SISTEMA_ID : undefined}
                            onClick={() => {
                              setMensajeExito(null)
                              setModalConfirm({ tipo: 'estado', estado })
                            }}
                          >
                            {estado.activo ? 'Desactivar' : 'Activar'}
                          </Button>
                          <Button
                            size="sm"
                            variant="ghost"
                            disabled={estado.esSistema}
                            title={estado.esSistema ? TOOLTIP_SISTEMA : undefined}
                            aria-describedby={estado.esSistema ? AVISO_SISTEMA_ID : undefined}
                            className="text-bad hover:bg-bad-soft"
                            onClick={() => {
                              setMensajeExito(null)
                              setModalConfirm({ tipo: 'eliminar', estado })
                            }}
                          >
                            Eliminar
                          </Button>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <ul className="md:hidden">
              {filtrados.map((estado) => (
                <li key={estado.id} className="border-b border-line-soft px-4 py-4 last:border-b-0">
                  <div className="flex items-start justify-between gap-2">
                    <div className="min-w-0">
                      <StatusChip estado={estado.nombre} />
                      <p className="mt-1 font-mono text-[11px] text-muted">{estado.codigo}</p>
                      <p className="mt-0.5 text-xs text-muted">
                        {resumenUsoEstado(estado.solicitudesCount, estado.historialCount)}
                      </p>
                    </div>
                    <DisponibilidadBadge activo={estado.activo} />
                  </div>
                  {estado.descripcion && (
                    <p className="mt-2 text-xs text-muted">{estado.descripcion}</p>
                  )}
                  <div className="mt-2 flex flex-wrap items-center gap-2 text-xs text-muted">
                    <span>
                      Orden: <b className="font-mono font-medium text-ink">{estado.orden}</b>
                    </span>
                    <span>·</span>
                    <TipoBadge esSistema={estado.esSistema} />
                    <span>·</span>
                    <span>
                      Final: <b className="font-medium text-ink">{estado.esFinal ? 'Sí' : 'No'}</b>
                    </span>
                  </div>
                  <div className="mt-3 flex flex-wrap gap-2">
                    <Button
                      size="sm"
                      onClick={() => {
                        setMensajeExito(null)
                        setModalForm({ modo: 'editar', estado })
                      }}
                    >
                      Editar
                    </Button>
                    <Button
                      size="sm"
                      disabled={estado.esSistema}
                      title={estado.esSistema ? TOOLTIP_SISTEMA : undefined}
                      aria-describedby={estado.esSistema ? AVISO_SISTEMA_ID : undefined}
                      onClick={() => {
                        setMensajeExito(null)
                        setModalConfirm({ tipo: 'estado', estado })
                      }}
                    >
                      {estado.activo ? 'Desactivar' : 'Activar'}
                    </Button>
                    <Button
                      size="sm"
                      variant="ghost"
                      disabled={estado.esSistema}
                      title={estado.esSistema ? TOOLTIP_SISTEMA : undefined}
                      aria-describedby={estado.esSistema ? AVISO_SISTEMA_ID : undefined}
                      className="text-bad hover:bg-bad-soft"
                      onClick={() => {
                        setMensajeExito(null)
                        setModalConfirm({ tipo: 'eliminar', estado })
                      }}
                    >
                      Eliminar
                    </Button>
                  </div>
                </li>
              ))}
            </ul>
          </>
        )}

        {estadosApi.status === 'success' && todos.length > 0 && (
          <p className="border-t border-line px-5 py-3 text-[13px] text-muted">
            Mostrando {filtrados.length} de {todos.length} {todos.length === 1 ? 'estado' : 'estados'}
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
        <EstadoFormModal
          key={modalForm.modo === 'editar' ? `editar-${modalForm.estado.id}` : 'crear'}
          estado={modalForm.modo === 'editar' ? modalForm.estado : null}
          onClose={() => setModalForm(null)}
          onSave={handleGuardar}
        />
      )}

      {modalConfirm && (
        <ConfirmarAccionModal
          key={`${modalConfirm.tipo}-${modalConfirm.estado.id}`}
          titulo={
            modalConfirm.tipo === 'eliminar'
              ? `Eliminar estado "${modalConfirm.estado.nombre}"`
              : modalConfirm.estado.activo
                ? `Desactivar estado "${modalConfirm.estado.nombre}"`
                : `Activar estado "${modalConfirm.estado.nombre}"`
          }
          descripcion={
            modalConfirm.tipo === 'eliminar'
              ? 'Esta acción eliminará permanentemente el estado personalizado solo si no tiene solicitudes ni movimientos en el historial asociados. En caso contrario, el servidor rechazará el borrado.'
              : modalConfirm.estado.activo
                ? 'Al desactivar el estado dejará de figurar en el catálogo activo, pero se conservará en administración y en el historial existente.'
                : 'El estado volverá a figurar como activo en el catálogo.'
          }
          confirmarTexto={
            modalConfirm.tipo === 'eliminar'
              ? 'Eliminar estado'
              : modalConfirm.estado.activo
                ? 'Desactivar'
                : 'Activar'
          }
          peligroso={modalConfirm.tipo === 'eliminar'}
          onClose={() => setModalConfirm(null)}
          onConfirm={handleConfirmar}
        />
      )}
    </section>
  )
}
