import { useState } from 'react'
import { Button } from '../components/ui/Button'
import { EmptyState } from '../components/ui/EmptyState'
import { Icon } from '../components/ui/Icon'
import { LoadError } from '../components/ui/LoadError'
import {
  actualizarAreaAdmin,
  cambiarEstadoAreaAdmin,
  crearAreaAdmin,
  eliminarAreaAdmin,
  fetchAreasAdmin,
} from '../features/admin/areas/areasApi'
import { AreaFormModal } from '../features/admin/areas/components/AreaFormModal'
import { ConfirmarAccionModal } from '../features/admin/areas/components/ConfirmarAccionModal'
import type { AreaAdmin, FiltroEstadoArea, GuardarAreaPayload } from '../features/admin/areas/types'
import { filtrarAreas, resumenDependencias } from '../features/admin/areas/validacion'
import { useApi } from '../lib/useApi'

const selectClass =
  'h-10 rounded border border-line bg-field px-2.5 text-[13px] text-ink focus:border-primary focus:outline-2 focus:outline-offset-1 focus:outline-primary max-sm:min-h-11 max-sm:text-base'

type ModalFormulario = { modo: 'crear' } | { modo: 'editar'; area: AreaAdmin }
type ModalConfirmacion = { tipo: 'estado'; area: AreaAdmin } | { tipo: 'eliminar'; area: AreaAdmin }

function EstadoAreaBadge({ activo }: { activo: boolean }) {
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

export function AreasAdminPage() {
  const areasApi = useApi(fetchAreasAdmin, 'admin-areas')
  const [busqueda, setBusqueda] = useState('')
  const [filtroEstado, setFiltroEstado] = useState<FiltroEstadoArea>('todas')
  const [modalForm, setModalForm] = useState<ModalFormulario | null>(null)
  const [modalConfirm, setModalConfirm] = useState<ModalConfirmacion | null>(null)
  const [mensajeExito, setMensajeExito] = useState<string | null>(null)

  const todas = areasApi.data ?? []
  const filtradas = filtrarAreas(todas, busqueda, filtroEstado)
  const hayFiltros = Boolean(busqueda.trim() || filtroEstado !== 'todas')

  const handleGuardar = async (payload: GuardarAreaPayload) => {
    if (modalForm?.modo === 'editar') {
      const actualizada = await actualizarAreaAdmin(modalForm.area.id, payload)
      setMensajeExito(`Área "${actualizada.nombre}" actualizada correctamente.`)
    } else {
      const creada = await crearAreaAdmin(payload)
      setMensajeExito(`Área "${creada.nombre}" registrada correctamente.`)
    }
    setModalForm(null)
    areasApi.reload()
  }

  const handleConfirmar = async () => {
    if (!modalConfirm) return
    const { area } = modalConfirm
    if (modalConfirm.tipo === 'estado') {
      const nuevoEstado = !area.activo
      await cambiarEstadoAreaAdmin(area.id, nuevoEstado)
      setMensajeExito(
        nuevoEstado
          ? `Área "${area.nombre}" activada correctamente.`
          : `Área "${area.nombre}" desactivada correctamente.`,
      )
    } else {
      await eliminarAreaAdmin(area.id)
      setMensajeExito(`Área "${area.nombre}" eliminada correctamente.`)
    }
    setModalConfirm(null)
    areasApi.reload()
  }

  return (
    <section aria-label="Gestión de áreas responsables">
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
            <span className="sr-only">Buscar área por nombre</span>
            <Icon name="search" className="pointer-events-none absolute top-[11px] left-3 size-[18px] text-muted" />
            <input
              type="search"
              value={busqueda}
              onChange={(e) => setBusqueda(e.target.value)}
              placeholder="Buscar área por nombre o descripción"
              className={`${selectClass} w-full pl-[38px]`}
            />
          </label>

          <select
            aria-label="Filtrar por estado"
            value={filtroEstado}
            onChange={(e) => setFiltroEstado(e.target.value as FiltroEstadoArea)}
            className={selectClass}
          >
            <option value="todas">Todas</option>
            <option value="activas">Activas</option>
            <option value="inactivas">Inactivas</option>
          </select>

          <Button
            variant="primary"
            onClick={() => {
              setMensajeExito(null)
              setModalForm({ modo: 'crear' })
            }}
          >
            <Icon name="plus" className="size-4" />
            Nueva área
          </Button>
        </div>

        {areasApi.status === 'error' ? (
          <LoadError message={areasApi.error.message} onRetry={areasApi.reload} />
        ) : areasApi.status === 'loading' ? (
          <div aria-label="Cargando áreas" className="grid gap-3 p-5">
            {[0, 1, 2, 3].map((i) => (
              <span key={i} className="h-10 animate-pulse rounded bg-line-soft" />
            ))}
          </div>
        ) : todas.length === 0 ? (
          <EmptyState
            icon="building"
            title="Aún no hay áreas registradas"
            description="Crea la primera área responsable para vincular categorías y equipos de atención."
          >
            <Button variant="primary" size="sm" onClick={() => setModalForm({ modo: 'crear' })}>
              Nueva área
            </Button>
          </EmptyState>
        ) : filtradas.length === 0 ? (
          <EmptyState
            icon="search"
            title="No hay áreas que coincidan"
            description="Prueba con otro término de búsqueda o cambia el filtro de estado."
          >
            <Button
              size="sm"
              onClick={() => {
                setBusqueda('')
                setFiltroEstado('todas')
              }}
            >
              Quitar filtros
            </Button>
          </EmptyState>
        ) : (
          <>
            <div className="overflow-x-auto max-md:hidden">
              <table className="w-full min-w-[760px] border-collapse text-[13px]">
                <thead>
                  <tr className="bg-table-head text-left text-[10px] tracking-[.05em] text-table-head-text uppercase">
                    <th scope="col" className="border-b border-line px-5 py-2.5 font-semibold whitespace-nowrap">
                      Nombre
                    </th>
                    <th scope="col" className="border-b border-line px-5 py-2.5 font-semibold">
                      Descripción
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
                  {filtradas.map((area) => (
                    <tr key={area.id} className="border-b border-line-soft last:border-b-0 hover:bg-row-hover">
                      <td className="px-5 py-3.5 align-top">
                        <div className="font-semibold text-ink">{area.nombre}</div>
                        <div className="mt-0.5 text-xs text-muted">{resumenDependencias(area)}</div>
                      </td>
                      <td className={`max-w-[340px] px-5 py-3.5 align-top ${area.descripcion ? 'text-ink' : 'text-muted'}`}>
                        {area.descripcion ?? 'Sin descripción'}
                      </td>
                      <td className="px-5 py-3.5 align-top">
                        <EstadoAreaBadge activo={area.activo} />
                      </td>
                      <td className="px-5 py-3.5 text-right align-top whitespace-nowrap">
                        <div className="inline-flex items-center gap-1.5">
                          <Button
                            size="sm"
                            onClick={() => {
                              setMensajeExito(null)
                              setModalForm({ modo: 'editar', area })
                            }}
                          >
                            Editar
                          </Button>
                          <Button
                            size="sm"
                            onClick={() => {
                              setMensajeExito(null)
                              setModalConfirm({ tipo: 'estado', area })
                            }}
                          >
                            {area.activo ? 'Desactivar' : 'Activar'}
                          </Button>
                          <Button
                            size="sm"
                            variant="ghost"
                            className="text-bad hover:bg-bad-soft"
                            onClick={() => {
                              setMensajeExito(null)
                              setModalConfirm({ tipo: 'eliminar', area })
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
              {filtradas.map((area) => (
                <li key={area.id} className="border-b border-line-soft px-4 py-4 last:border-b-0">
                  <div className="flex items-start justify-between gap-2">
                    <div className="min-w-0">
                      <p className="font-semibold text-ink">{area.nombre}</p>
                      <p className="mt-0.5 text-xs text-muted">{resumenDependencias(area)}</p>
                    </div>
                    <EstadoAreaBadge activo={area.activo} />
                  </div>
                  <p className={`mt-2 text-[13px] ${area.descripcion ? 'text-ink' : 'text-muted'}`}>
                    {area.descripcion ?? 'Sin descripción'}
                  </p>
                  <div className="mt-3 flex flex-wrap gap-2">
                    <Button
                      size="sm"
                      onClick={() => {
                        setMensajeExito(null)
                        setModalForm({ modo: 'editar', area })
                      }}
                    >
                      Editar
                    </Button>
                    <Button
                      size="sm"
                      onClick={() => {
                        setMensajeExito(null)
                        setModalConfirm({ tipo: 'estado', area })
                      }}
                    >
                      {area.activo ? 'Desactivar' : 'Activar'}
                    </Button>
                    <Button
                      size="sm"
                      variant="ghost"
                      className="text-bad hover:bg-bad-soft"
                      onClick={() => {
                        setMensajeExito(null)
                        setModalConfirm({ tipo: 'eliminar', area })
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

        {areasApi.status === 'success' && todas.length > 0 && (
          <p className="border-t border-line px-5 py-3 text-[13px] text-muted">
            Mostrando {filtradas.length} de {todas.length} {todas.length === 1 ? 'área' : 'áreas'}
            {hayFiltros && filtradas.length > 0 && (
              <>
                {' · '}
                <button
                  type="button"
                  onClick={() => {
                    setBusqueda('')
                    setFiltroEstado('todas')
                  }}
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
        <AreaFormModal
          key={modalForm.modo === 'editar' ? `editar-${modalForm.area.id}` : 'crear'}
          area={modalForm.modo === 'editar' ? modalForm.area : null}
          onClose={() => setModalForm(null)}
          onSave={handleGuardar}
        />
      )}

      {modalConfirm && (
        <ConfirmarAccionModal
          key={`${modalConfirm.tipo}-${modalConfirm.area.id}`}
          titulo={
            modalConfirm.tipo === 'eliminar'
              ? `Eliminar área "${modalConfirm.area.nombre}"`
              : modalConfirm.area.activo
                ? `Desactivar área "${modalConfirm.area.nombre}"`
                : `Activar área "${modalConfirm.area.nombre}"`
          }
          descripcion={
            modalConfirm.tipo === 'eliminar'
              ? 'Esta acción eliminará permanentemente el área si no tiene categorías, usuarios ni solicitudes asociadas. Si tiene registros vinculados, el sistema rechazará el borrado y deberás desactivarla en su lugar.'
              : modalConfirm.area.activo
                ? 'Al desactivar el área se conservará su historial, pero dejará de figurar como activa en nuevos flujos operativos.'
                : 'El área volverá a estar disponible como activa en el sistema.'
          }
          confirmarTexto={
            modalConfirm.tipo === 'eliminar'
              ? 'Eliminar área'
              : modalConfirm.area.activo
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
