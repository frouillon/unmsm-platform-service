import { Link } from 'react-router'
import { EmptyState } from '../components/ui/EmptyState'
import { LoadError } from '../components/ui/LoadError'
import { PageHeader } from '../components/ui/PageHeader'
import { rangoRapido } from '../features/reportes/filtros'
import { fetchReporte } from '../features/reportes/reportesApi'
import { useApi } from '../lib/useApi'

/** HU-23: matriz de carga del equipo del área (últimos 30 días). */
export function TecnicosPage() {
  const periodo = rangoRapido('30d')
  const reporte = useApi(
    () => fetchReporte({ desde: periodo.desde, hasta: periodo.hasta, areaId: '' }),
    `carga-tecnicos:${periodo.desde}:${periodo.hasta}`,
  )

  const carga = reporte.data?.cargaTecnica ?? []

  return (
    <>
      <PageHeader
        title="Técnicos"
        subtitle="Carga de trabajo del equipo de atención en los últimos 30 días."
        actions={
          <Link
            to={`/supervisor/reportes?desde=${periodo.desde}&hasta=${periodo.hasta}`}
            className="inline-flex h-10 items-center justify-center rounded border border-line bg-surface px-4 text-sm font-semibold hover:bg-line-soft max-sm:min-h-11"
          >
            Ver reporte completo
          </Link>
        }
      />

      <section className="overflow-hidden rounded-card border border-line bg-surface">
        {reporte.status === 'error' ? (
          <LoadError message={reporte.error.message} onRetry={reporte.reload} />
        ) : reporte.status === 'loading' ? (
          <div aria-label="Cargando carga técnica" className="grid gap-3 p-5">
            {[0, 1, 2].map((i) => (
              <span key={i} className="h-10 animate-pulse rounded bg-line-soft" />
            ))}
          </div>
        ) : carga.length === 0 ? (
          <EmptyState
            icon="users"
            title="Sin carga registrada"
            description="Cuando haya solicitudes asignadas a técnicos de tu área, verás el resumen aquí."
          />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full min-w-[560px] border-collapse text-[13px]">
              <thead>
                <tr className="bg-table-head text-left text-[10px] tracking-[.05em] text-table-head-text uppercase">
                  <th scope="col" className="border-b border-line px-5 py-2.5 font-semibold">
                    Técnico
                  </th>
                  {['Asignadas', 'En proceso', 'Resueltas', 'Total'].map((th) => (
                    <th key={th} scope="col" className="border-b border-line px-5 py-2.5 text-right font-semibold">
                      {th}
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {carga.map((c) => (
                  <tr key={c.tecnico} className="border-b border-line-soft last:border-b-0 hover:bg-row-hover">
                    <td className="px-5 py-3.5 font-medium">{c.tecnico}</td>
                    <td className="px-5 py-3.5 text-right tabular-nums">{c.asignadas}</td>
                    <td className="px-5 py-3.5 text-right tabular-nums">{c.enProceso}</td>
                    <td className="px-5 py-3.5 text-right tabular-nums">{c.resueltas}</td>
                    <td className="px-5 py-3.5 text-right font-semibold tabular-nums">
                      {c.asignadas + c.enProceso + c.resueltas}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </>
  )
}
