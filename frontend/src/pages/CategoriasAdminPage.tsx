import { useState } from 'react'
import { Button } from '../components/ui/Button'
import { EmptyState } from '../components/ui/EmptyState'
import { Icon } from '../components/ui/Icon'
import { LoadError } from '../components/ui/LoadError'
import { fetchAreasAdmin } from '../features/admin/areas/areasApi'
import type { AreaAdmin } from '../features/admin/areas/types'
import { ConfirmarAccionModal } from '../features/admin/catalogos/ConfirmarAccionModal'
import {
  actualizarCategoriaAdmin,
  cambiarEstadoCategoriaAdmin,
  crearCategoriaAdmin,
  eliminarCategoriaAdmin,
  fetchCategoriasAdmin,
} from '../features/admin/categorias/categoriasApi'
import { CategoriaFormModal } from '../features/admin/categorias/components/CategoriaFormModal'
import type {
  CategoriaAdmin,
  FiltroEstadoCategoria,
  GuardarCategoriaPayload,
} from '../features/admin/categorias/types'
import { filtrarCategorias, resumenSolicitudes } from '../features/admin/categorias/validacion'
import { useApi } from '../lib/useApi'

const selectClass =
  'h-10 rounded border border-line bg-field px-2.5 text-[13px] text-ink focus:border-primary focus:outline-2 focus:outline-offset-1 focus:outline-primary max-sm:min-h-11 max-sm:text-base'

type ModalFormulario = { modo: 'crear' } | { modo: 'editar'; categoria: CategoriaAdmin }
type ModalConfirmacion =
  | { tipo: 'estado'; categoria: CategoriaAdmin }
  | { tipo: 'eliminar'; categoria: CategoriaAdmin }

type DatosCatalogo = {
  categorias: CategoriaAdmin[]
  areas: AreaAdmin[]
}

const cargarDatos = async (): Promise<DatosCatalogo> => {
  const [categorias, areas] = await Promise.all([fetchCategoriasAdmin(), fetchAreasAdmin()])
  return { categorias, areas }
}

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

function UbicacionBadge({ requiere }: { requiere: boolean }) {
  return (
    <span
      className={`inline-flex items-center gap-1 rounded-full px-2.5 py-0.5 text-xs font-semibold whitespace-nowrap ${
        requiere ? 'bg-primary/10 text-primary' : 'bg-line-soft text-muted'
      }`}
    >
      {requiere ? 'Sí' : 'No'}
    </span>
  )
}

export function CategoriasAdminPage() {
  const datosApi = useApi(cargarDatos, 'admin-categorias')
  const [busqueda, setBusqueda] = useState('')
  const [filtroAreaId, setFiltroAreaId] = useState<number | null>(null)
  const [filtroEstado, setFiltroEstado] = useState<FiltroEstadoCategoria>('todas')
  const [modalForm, setModalForm] = useState<ModalFormulario | null>(null)
  const [modalConfirm, setModalConfirm] = useState<ModalConfirmacion | null>(null)
  const [mensajeExito, setMensajeExito] = useState<string | null>(null)

  const todas = datosApi.data?.categorias ?? []
  const areas = datosApi.data?.areas ?? []
  const filtradas = filtrarCategorias(todas, busqueda, filtroAreaId, filtroEstado)
  const hayFiltros = Boolean(busqueda.trim() || filtroAreaId != null || filtroEstado !== 'todas')

  const limpiarFiltros = () => {
    setBusqueda('')
    setFiltroAreaId(null)
    setFiltroEstado('todas')
  }

  const handleGuardar = async (payload: GuardarCategoriaPayload) => {
    if (modalForm?.modo === 'editar') {
      const actualizada = await actualizarCategoriaAdmin(modalForm.categoria.id, payload)
      setMensajeExito(`Categoría "${actualizada.nombre}" actualizada correctamente.`)
    } else {
      const creada = await crearCategoriaAdmin(payload)
      setMensajeExito(`Categoría "${creada.nombre}" registrada correctamente.`)
    }
    setModalForm(null)
    datosApi.reload()
  }

  const handleConfirmar = async () => {
    if (!modalConfirm) return
    const { categoria } = modalConfirm
    if (modalConfirm.tipo === 'estado') {
      const nuevoEstado = !categoria.activo
      await cambiarEstadoCategoriaAdmin(categoria.id, nuevoEstado)
      setMensajeExito(
        nuevoEstado
          ? `Categoría "${categoria.nombre}" activada correctamente.`
          : `Categoría "${categoria.nombre}" desactivada correctamente.`,
      )
    } else {
      await eliminarCategoriaAdmin(categoria.id)
      setMensajeExito(`Categoría "${categoria.nombre}" eliminada correctamente.`)
    }
    setModalConfirm(null)
    datosApi.reload()
  }

  return (
    <section aria-label="Gestión de categorías de servicio">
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
            <span className="sr-only">Buscar categoría</span>
            <Icon name="search" className="pointer-events-none absolute top-[11px] left-3 size-[18px] text-muted" />
            <input
              type="search"
              value={busqueda}
              onChange={(e) => setBusqueda(e.target.value)}
              placeholder="Buscar categoría por nombre, descripción o área"
              className={`${selectClass} w-full pl-[38px]`}
            />
          </label>

          <select
            aria-label="Filtrar por área responsable"
            value={filtroAreaId ?? ''}
            onChange={(e) => setFiltroAreaId(e.target.value ? Number(e.target.value) : null)}
            className={selectClass}
          >
            <option value="">Todas las áreas</option>
            {areas.map((area) => (
              <option key={area.id} value={area.id}>
                {area.activo ? area.nombre : `${area.nombre} (inactiva)`}
              </option>
            ))}
          </select>

          <select
            aria-label="Filtrar por estado"
            value={filtroEstado}
            onChange={(e) => setFiltroEstado(e.target.value as FiltroEstadoCategoria)}
            className={selectClass}
          >
            <option value="todas">Todas</option>
            <option value="activas">Activas</option>
            <option value="inactivas">Inactivas</option>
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
            Nueva categoría
          </Button>
        </div>

        {datosApi.status === 'error' ? (
          <LoadError message={datosApi.error.message} onRetry={datosApi.reload} />
        ) : datosApi.status === 'loading' ? (
          <div aria-label="Cargando categorías" className="grid gap-3 p-5">
            {[0, 1, 2, 3].map((i) => (
              <span key={i} className="h-10 animate-pulse rounded bg-line-soft" />
            ))}
          </div>
        ) : todas.length === 0 ? (
          <EmptyState
            icon="tag"
            title="Aún no hay categorías registradas"
            description="Crea la primera categoría de servicio y vincúlala a un área responsable activa."
          >
            <Button variant="primary" size="sm" onClick={() => setModalForm({ modo: 'crear' })}>
              Nueva categoría
            </Button>
          </EmptyState>
        ) : filtradas.length === 0 ? (
          <EmptyState
            icon="search"
            title="No hay categorías que coincidan"
            description="Prueba con otro término de búsqueda o cambia los filtros de área y estado."
          >
            <Button size="sm" onClick={limpiarFiltros}>
              Quitar filtros
            </Button>
          </EmptyState>
        ) : (
          <>
            <div className="overflow-x-auto max-md:hidden">
              <table className="w-full min-w-[820px] border-collapse text-[13px]">
                <thead>
                  <tr className="bg-table-head text-left text-[10px] tracking-[.05em] text-table-head-text uppercase">
                    <th scope="col" className="border-b border-line px-5 py-2.5 font-semibold whitespace-nowrap">
                      Nombre
                    </th>
                    <th scope="col" className="border-b border-line px-5 py-2.5 font-semibold whitespace-nowrap">
                      Área responsable
                    </th>
                    <th scope="col" className="border-b border-line px-5 py-2.5 font-semibold whitespace-nowrap">
                      Requiere ubicación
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
                  {filtradas.map((categoria) => (
                    <tr key={categoria.id} className="border-b border-line-soft last:border-b-0 hover:bg-row-hover">
                      <td className="max-w-[300px] px-5 py-3.5 align-top">
                        <div className="font-semibold text-ink">{categoria.nombre}</div>
                        {categoria.descripcion && (
                          <div className="mt-0.5 text-xs text-muted">{categoria.descripcion}</div>
                        )}
                        <div className="mt-0.5 text-xs text-muted">{resumenSolicitudes(categoria.solicitudesCount)}</div>
                      </td>
                      <td className="px-5 py-3.5 align-top">
                        <div className="font-medium text-ink">{categoria.areaNombre}</div>
                        {!categoria.areaActiva && (
                          <span className="mt-0.5 inline-block text-xs font-medium text-bad">
                            Área inactiva (oculta en formulario)
                          </span>
                        )}
                      </td>
                      <td className="px-5 py-3.5 align-top">
                        <UbicacionBadge requiere={categoria.requiereUbicacion} />
                      </td>
                      <td className="px-5 py-3.5 align-top">
                        <EstadoBadge activo={categoria.activo} />
                      </td>
                      <td className="px-5 py-3.5 text-right align-top whitespace-nowrap">
                        <div className="inline-flex items-center gap-1.5">
                          <Button
                            size="sm"
                            onClick={() => {
                              setMensajeExito(null)
                              setModalForm({ modo: 'editar', categoria })
                            }}
                          >
                            Editar
                          </Button>
                          <Button
                            size="sm"
                            onClick={() => {
                              setMensajeExito(null)
                              setModalConfirm({ tipo: 'estado', categoria })
                            }}
                          >
                            {categoria.activo ? 'Desactivar' : 'Activar'}
                          </Button>
                          <Button
                            size="sm"
                            variant="ghost"
                            className="text-bad hover:bg-bad-soft"
                            onClick={() => {
                              setMensajeExito(null)
                              setModalConfirm({ tipo: 'eliminar', categoria })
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
              {filtradas.map((categoria) => (
                <li key={categoria.id} className="border-b border-line-soft px-4 py-4 last:border-b-0">
                  <div className="flex items-start justify-between gap-2">
                    <div className="min-w-0">
                      <p className="font-semibold text-ink">{categoria.nombre}</p>
                      <p className="mt-0.5 text-xs text-muted">{resumenSolicitudes(categoria.solicitudesCount)}</p>
                    </div>
                    <EstadoBadge activo={categoria.activo} />
                  </div>
                  {categoria.descripcion && (
                    <p className="mt-2 text-[13px] text-ink">{categoria.descripcion}</p>
                  )}
                  <div className="mt-2 flex flex-wrap items-center gap-2 text-xs text-muted">
                    <span>
                      Área: <b className="font-medium text-ink">{categoria.areaNombre}</b>
                      {!categoria.areaActiva && <span className="ml-1 font-semibold text-bad">(inactiva)</span>}
                    </span>
                    <span>·</span>
                    <span>
                      Ubicación: <UbicacionBadge requiere={categoria.requiereUbicacion} />
                    </span>
                  </div>
                  <div className="mt-3 flex flex-wrap gap-2">
                    <Button
                      size="sm"
                      onClick={() => {
                        setMensajeExito(null)
                        setModalForm({ modo: 'editar', categoria })
                      }}
                    >
                      Editar
                    </Button>
                    <Button
                      size="sm"
                      onClick={() => {
                        setMensajeExito(null)
                        setModalConfirm({ tipo: 'estado', categoria })
                      }}
                    >
                      {categoria.activo ? 'Desactivar' : 'Activar'}
                    </Button>
                    <Button
                      size="sm"
                      variant="ghost"
                      className="text-bad hover:bg-bad-soft"
                      onClick={() => {
                        setMensajeExito(null)
                        setModalConfirm({ tipo: 'eliminar', categoria })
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

        {datosApi.status === 'success' && todas.length > 0 && (
          <p className="border-t border-line px-5 py-3 text-[13px] text-muted">
            Mostrando {filtradas.length} de {todas.length} {todas.length === 1 ? 'categoría' : 'categorías'}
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
        <CategoriaFormModal
          key={modalForm.modo === 'editar' ? `editar-${modalForm.categoria.id}` : 'crear'}
          categoria={modalForm.modo === 'editar' ? modalForm.categoria : null}
          areas={areas}
          onClose={() => setModalForm(null)}
          onSave={handleGuardar}
        />
      )}

      {modalConfirm && (
        <ConfirmarAccionModal
          key={`${modalConfirm.tipo}-${modalConfirm.categoria.id}`}
          titulo={
            modalConfirm.tipo === 'eliminar'
              ? `Eliminar categoría "${modalConfirm.categoria.nombre}"`
              : modalConfirm.categoria.activo
                ? `Desactivar categoría "${modalConfirm.categoria.nombre}"`
                : `Activar categoría "${modalConfirm.categoria.nombre}"`
          }
          descripcion={
            modalConfirm.tipo === 'eliminar'
              ? 'Esta acción eliminará permanentemente la categoría solo si no tiene solicitudes asociadas. Si ya existen solicitudes registradas con ella, el sistema rechazará el borrado y deberás desactivarla en su lugar.'
              : modalConfirm.categoria.activo
                ? 'Al desactivar la categoría dejará de mostrarse en el formulario de Nueva Solicitud, pero las solicitudes ya registradas conservarán su historial.'
                : 'La categoría volverá a estar disponible para nuevas solicitudes siempre que su área responsable esté activa.'
          }
          confirmarTexto={
            modalConfirm.tipo === 'eliminar'
              ? 'Eliminar categoría'
              : modalConfirm.categoria.activo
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
