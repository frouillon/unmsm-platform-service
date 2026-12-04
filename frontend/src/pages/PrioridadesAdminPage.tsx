import { useState } from 'react'
import { Button } from '../components/ui/Button'
import { EmptyState } from '../components/ui/EmptyState'
import { Icon } from '../components/ui/Icon'
import { LoadError } from '../components/ui/LoadError'
import { PriorityTag } from '../components/ui/PriorityTag'
import { ConfirmarAccionModal } from '../features/admin/catalogos/ConfirmarAccionModal'
import { PrioridadFormModal } from '../features/admin/prioridades/components/PrioridadFormModal'
import {
  actualizarPrioridadAdmin,
  cambiarEstadoPrioridadAdmin,
  crearPrioridadAdmin,
  eliminarPrioridadAdmin,
  fetchPrioridadesAdmin,
} from '../features/admin/prioridades/prioridadesApi'
import type {
  FiltroEstadoPrioridad,
  GuardarPrioridadPayload,
  PrioridadAdmin,
} from '../features/admin/prioridades/types'
import { filtrarPrioridades, resumenSolicitudes } from '../features/admin/prioridades/validacion'
import { plazoTexto } from '../lib/format'
import { useApi } from '../lib/useApi'

const selectClass =
  'h-10 rounded border border-line bg-field px-2.5 text-[13px] text-ink focus:border-primary focus:outline-2 focus:outline-offset-1 focus:outline-primary max-sm:min-h-11 max-sm:text-base'

type ModalFormulario = { modo: 'crear' } | { modo: 'editar'; prioridad: PrioridadAdmin }
type ModalConfirmacion =
  | { tipo: 'estado'; prioridad: PrioridadAdmin }
  | { tipo: 'eliminar'; prioridad: PrioridadAdmin }

function EstadoBadge({ activo }: { activo: boolean }) {
  return (
    <span
      className={`inline-flex items-center gap-1.5 rounded-full px-2.5 py-0.5 text-xs font-semibold whitespace-nowrap ${
        activo ? 'bg-ok-soft text-ok' : 'bg-subtle-soft text-subtle'
      }`}
    >
      <span aria-hidden className={`size-1.5 rounded-full ${activo ? 'bg-ok' : 'bg-subtle'}`} />
      {activo ? 'Activa' : 'Inactiva'}
    </span>
  )
}

export function PrioridadesAdminPage() {
  const prioridadesApi = useApi(fetchPrioridadesAdmin, 'admin-prioridades')
  const [busqueda, setBusqueda] = useState('')
  const [filtroEstado, setFiltroEstado] = useState<FiltroEstadoPrioridad>('todas')
  const [modalForm, setModalForm] = useState<ModalFormulario | null>(null)
  const [modalConfirm, setModalConfirm] = useState<ModalConfirmacion | null>(null)
  const [mensajeExito, setMensajeExito] = useState<string | null>(null)

  const todas = prioridadesApi.data ?? []
  const filtradas = filtrarPrioridades(todas, busqueda, filtroEstado)
  const hayFiltros = Boolean(busqueda.trim() || filtroEstado !== 'todas')

  const limpiarFiltros = () => {
    setBusqueda('')
    setFiltroEstado('todas')
  }

  const handleGuardar = async (payload: GuardarPrioridadPayload) => {
    if (modalForm?.modo === 'editar') {
      const actualizada = await actualizarPrioridadAdmin(modalForm.prioridad.id, payload)
      setMensajeExito(`Prioridad "${actualizada.nombre}" actualizada correctamente.`)
    } else {
      const creada = await crearPrioridadAdmin(payload)
      setMensajeExito(`Prioridad "${creada.nombre}" registrada correctamente.`)
    }
    setModalForm(null)
    prioridadesApi.reload()
  }

  const handleConfirmar = async () => {
    if (!modalConfirm) return
    const { prioridad } = modalConfirm
    if (modalConfirm.tipo === 'estado') {
      const nuevoEstado = !prioridad.activo
      await cambiarEstadoPrioridadAdmin(prioridad.id, nuevoEstado)
      setMensajeExito(
        nuevoEstado
          ? `Prioridad "${prioridad.nombre}" activada correctamente.`
          : `Prioridad "${prioridad.nombre}" desactivada correctamente.`,
      )
    } else {
      await eliminarPrioridadAdmin(prioridad.id)
      setMensajeExito(`Prioridad "${prioridad.nombre}" eliminada correctamente.`)
    }
    setModalConfirm(null)
    prioridadesApi.reload()
  }

  return (
    <section aria-label="Gestión de prioridades y plazos SLA">
      <div
        role="note"
        className="mb-4 flex items-start gap-2.5 rounded-md border border-primary/25 bg-primary-soft px-4 py-3 text-[13px] text-ink"
      >
        <Icon name="clock" className="mt-0.5 size-4 text-primary" />
        <span>Los cambios en los plazos SLA aplican únicamente a las nuevas solicitudes.</span>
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
            <span className="sr-only">Buscar prioridad</span>
            <Icon name="search" className="pointer-events-none absolute top-[11px] left-3 size-[18px] text-muted" />
            <input
              type="search"
              value={busqueda}
              onChange={(e) => setBusqueda(e.target.value)}
              placeholder="Buscar prioridad por nombre o plazo SLA"
              className={`${selectClass} w-full pl-[38px]`}
            />
          </label>

          <select
            aria-label="Filtrar por estado"
            value={filtroEstado}
            onChange={(e) => setFiltroEstado(e.target.value as FiltroEstadoPrioridad)}
            className={selectClass}
          >
            <option value="todas">Todas</option>
            <option value="activas">Activas</option>
            <option value="inactivas">Inactivas</option>
          </select>

          <Button
            variant="primary"
            disabled={prioridadesApi.status !== 'success'}
            onClick={() => {
              setMensajeExito(null)
              setModalForm({ modo: 'crear' })
            }}
          >
            <Icon name="plus" className="size-4" />
            Nueva prioridad
          </Button>
        </div>

        {prioridadesApi.status === 'error' ? (
          <LoadError message={prioridadesApi.error.message} onRetry={prioridadesApi.reload} />
        ) : prioridadesApi.status === 'loading' ? (
          <div aria-label="Cargando prioridades" className="grid gap-3 p-5">
            {[0, 1, 2, 3].map((i) => (
              <span key={i} className="h-10 animate-pulse rounded bg-line-soft" />
            ))}
          </div>
        ) : todas.length === 0 ? (
          <EmptyState
            icon="flag"
            title="Aún no hay prioridades registradas"
            description="Crea la primera prioridad indicando su plazo máximo de atención (SLA)."
          >
            <Button variant="primary" size="sm" onClick={() => setModalForm({ modo: 'crear' })}>
              Nueva prioridad
            </Button>
          </EmptyState>
        ) : filtradas.length === 0 ? (
          <EmptyState
            icon="search"
            title="No hay prioridades que coincidan"
            description="Prueba con otro término de búsqueda o cambia el filtro de estado."
          >
            <Button size="sm" onClick={limpiarFiltros}>
              Quitar filtros
            </Button>
          </EmptyState>
        ) : (
          <>
            <div className="overflow-x-auto max-md:hidden">
              <table className="w-full min-w-[780px] border-collapse text-[13px]">
                <thead>
                  <tr className="bg-table-head text-left text-[10px] tracking-[.05em] text-table-head-text uppercase">
                    <th scope="col" className="border-b border-line px-5 py-2.5 font-semibold whitespace-nowrap">
                      Nombre
                    </th>
                    <th scope="col" className="border-b border-line px-5 py-2.5 font-semibold whitespace-nowrap">
                      Plazo SLA
                    </th>
                    <th scope="col" className="border-b border-line px-5 py-2.5 font-semibold whitespace-nowrap">
                      Orden / Nivel
                    </th>
                    <th scope="col" className="border-b border-line px-5 py-2.5 font-semibold whitespace-nowrap">
                      Estado
                    </th>
                    <th scope="col" className="border-b border-line px-5 py-2.5 text-right font-semibold whitespace-nowrap">
                      Acciones
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {filtradas.map((prioridad) => (
                    <tr key={prioridad.id} className="border-b border-line-soft last:border-b-0 hover:bg-row-hover">
                      <td className="px-5 py-3.5 align-top">
                        <PriorityTag prioridad={prioridad.nombre} />
                        <div className="mt-0.5 text-xs text-muted">
                          {resumenSolicitudes(prioridad.solicitudesCount)}
                        </div>
                      </td>
                      <td className="px-5 py-3.5 align-top whitespace-nowrap font-medium text-ink">
                        {plazoTexto(prioridad.slaDias, prioridad.diasHabiles)}
                      </td>
                      <td className="px-5 py-3.5 align-top whitespace-nowrap font-mono text-ink">
                        {prioridad.orden ?? '—'}
                      </td>
                      <td className="px-5 py-3.5 align-top">
                        <EstadoBadge activo={prioridad.activo} />
                      </td>
                      <td className="px-5 py-3.5 text-right align-top whitespace-nowrap">
                        <div className="inline-flex items-center gap-1.5">
                          <Button
                            size="sm"
                            onClick={() => {
                              setMensajeExito(null)
                              setModalForm({ modo: 'editar', prioridad })
                            }}
                          >
                            Editar
                          </Button>
                          <Button
                            size="sm"
                            onClick={() => {
                              setMensajeExito(null)
                              setModalConfirm({ tipo: 'estado', prioridad })
                            }}
                          >
                            {prioridad.activo ? 'Desactivar' : 'Activar'}
                          </Button>
                          <Button
                            size="sm"
                            variant="ghost"
                            className="text-bad hover:bg-bad-soft"
                            onClick={() => {
                              setMensajeExito(null)
                              setModalConfirm({ tipo: 'eliminar', prioridad })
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
              {filtradas.map((prioridad) => (
                <li key={prioridad.id} className="border-b border-line-soft px-4 py-4 last:border-b-0">
                  <div className="flex items-start justify-between gap-2">
                    <div className="min-w-0">
                      <PriorityTag prioridad={prioridad.nombre} />
                      <p className="mt-0.5 text-xs text-muted">
                        {resumenSolicitudes(prioridad.solicitudesCount)}
                      </p>
                    </div>
                    <EstadoBadge activo={prioridad.activo} />
                  </div>
                  <div className="mt-2 flex flex-wrap items-center gap-2 text-xs text-muted">
                    <span>
                      SLA:{' '}
                      <b className="font-medium text-ink">
                        {plazoTexto(prioridad.slaDias, prioridad.diasHabiles)}
                      </b>
                    </span>
                    <span>·</span>
                    <span>
                      Orden: <b className="font-mono font-medium text-ink">{prioridad.orden ?? '—'}</b>
                    </span>
                  </div>
                  <div className="mt-3 flex flex-wrap gap-2">
                    <Button
                      size="sm"
                      onClick={() => {
                        setMensajeExito(null)
                        setModalForm({ modo: 'editar', prioridad })
                      }}
                    >
                      Editar
                    </Button>
                    <Button
                      size="sm"
                      onClick={() => {
                        setMensajeExito(null)
                        setModalConfirm({ tipo: 'estado', prioridad })
                      }}
                    >
                      {prioridad.activo ? 'Desactivar' : 'Activar'}
                    </Button>
                    <Button
                      size="sm"
                      variant="ghost"
                      className="text-bad hover:bg-bad-soft"
                      onClick={() => {
                        setMensajeExito(null)
                        setModalConfirm({ tipo: 'eliminar', prioridad })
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

        {prioridadesApi.status === 'success' && todas.length > 0 && (
          <p className="border-t border-line px-5 py-3 text-[13px] text-muted">
            Mostrando {filtradas.length} de {todas.length} {todas.length === 1 ? 'prioridad' : 'prioridades'}
            {hayFiltros && filtradas.length > 0 && (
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
        <PrioridadFormModal
          key={modalForm.modo === 'editar' ? `editar-${modalForm.prioridad.id}` : 'crear'}
          prioridad={modalForm.modo === 'editar' ? modalForm.prioridad : null}
          onClose={() => setModalForm(null)}
          onSave={handleGuardar}
        />
      )}

      {modalConfirm && (
        <ConfirmarAccionModal
          key={`${modalConfirm.tipo}-${modalConfirm.prioridad.id}`}
          titulo={
            modalConfirm.tipo === 'eliminar'
              ? `Eliminar prioridad "${modalConfirm.prioridad.nombre}"`
              : modalConfirm.prioridad.activo
                ? `Desactivar prioridad "${modalConfirm.prioridad.nombre}"`
                : `Activar prioridad "${modalConfirm.prioridad.nombre}"`
          }
          descripcion={
            modalConfirm.tipo === 'eliminar'
              ? 'Esta acción eliminará permanentemente la prioridad solo si no tiene solicitudes asociadas y no es la última prioridad activa del sistema. En caso contrario, el servidor rechazará el borrado.'
              : modalConfirm.prioridad.activo
                ? 'Al desactivar la prioridad dejará de mostrarse en el formulario de Nueva Solicitud, pero las solicitudes ya registradas conservarán su prioridad y fecha de vencimiento histórica.'
                : 'La prioridad volverá a estar disponible para nuevas solicitudes con su plazo SLA vigente.'
          }
          confirmarTexto={
            modalConfirm.tipo === 'eliminar'
              ? 'Eliminar prioridad'
              : modalConfirm.prioridad.activo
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
