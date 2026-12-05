import { Link } from 'react-router'
import { Icon } from '../components/ui/Icon'
import { LoadError } from '../components/ui/LoadError'
import { PageHeader } from '../components/ui/PageHeader'
import { fetchRolesAdmin } from '../features/admin/usuarios/usuariosApi'
import { ROL_LABEL, type Rol } from '../lib/domain'
import { useApi } from '../lib/useApi'

const PERMISOS_POR_ROL: Record<Rol, { descripcion: string; permisos: string[] }> = {
  ESTUDIANTE: {
    descripcion: 'Registra solicitudes de servicio, adjunta evidencias y da conformidad al cierre.',
    permisos: [
      'Registrar nuevas solicitudes y adjuntar evidencias',
      'Consultar y comentar sus propias solicitudes',
      'Confirmar el cierre de solicitudes resueltas',
    ],
  },
  TECNICO: {
    descripcion: 'Atiende las solicitudes asignadas a su área y registra avances técnicos.',
    permisos: [
      'Ver bandeja de solicitudes asignadas e historial',
      'Iniciar atención y marcar solicitudes como resueltas con nota técnica',
      'Comentar en las solicitudes asignadas',
    ],
  },
  SUPERVISOR: {
    descripcion: 'Coordina la atención de su área, asigna técnicos y revisa reportes operativos.',
    permisos: [
      'Revisar solicitudes de su área y asignar técnicos',
      'Ver carga de técnicos y reportes de cumplimiento SLA',
      'Recibir alertas de SLA y consolidado diario de su área',
    ],
  },
  ADMINISTRADOR: {
    descripcion: 'Control total sobre catálogos, cuentas de usuario, reportes globales y configuración.',
    permisos: [
      'Administrar áreas, categorías, prioridades (SLA) y estados',
      'Crear, editar y activar/desactivar cuentas y asignar roles',
      'Configurar alertas SLA y notificaciones globales del sistema',
    ],
  },
}

export function RolesAdminPage() {
  const rolesApi = useApi(fetchRolesAdmin, 'admin-roles')

  return (
    <>
      <PageHeader
        title="Roles"
        subtitle="Perfiles disponibles en el portal de servicios y permisos asociados a cada uno."
        actions={
          <Link
            to="/admin/usuarios"
            className="inline-flex h-10 items-center gap-2 rounded border border-primary bg-primary px-4 text-sm font-semibold text-white transition-colors hover:border-primary-hover hover:bg-primary-hover"
          >
            <Icon name="users" className="size-4" />
            Gestionar usuarios
          </Link>
        }
      />

      {rolesApi.status === 'error' ? (
        <LoadError message={rolesApi.error.message} onRetry={rolesApi.reload} />
      ) : rolesApi.status === 'loading' ? (
        <div aria-label="Cargando roles" className="grid gap-4 sm:grid-cols-2">
          {[0, 1, 2, 3].map((i) => (
            <span key={i} className="h-44 animate-pulse rounded-card bg-line-soft" />
          ))}
        </div>
      ) : (
        <div className="grid gap-4 sm:grid-cols-2">
          {rolesApi.data.map((rol) => {
            const info = PERMISOS_POR_ROL[rol.nombre]
            return (
              <article key={rol.id} className="rounded-card border border-line bg-surface p-5">
                <div className="flex items-start justify-between gap-3">
                  <div>
                    <h2 className="text-lg font-bold text-ink">{ROL_LABEL[rol.nombre] ?? rol.nombre}</h2>
                    <span className="font-mono text-[11px] text-muted">{rol.nombre}</span>
                  </div>
                  <span className="inline-flex items-center gap-1 rounded-full bg-primary-soft px-2.5 py-0.5 text-xs font-semibold text-primary">
                    {rol.usuariosCount} {rol.usuariosCount === 1 ? 'usuario' : 'usuarios'}
                  </span>
                </div>
                {info && (
                  <>
                    <p className="mt-2.5 text-[13px] text-muted">{info.descripcion}</p>
                    <ul className="mt-3 grid gap-1.5 border-t border-line-soft pt-3 text-[13px] text-ink">
                      {info.permisos.map((permiso) => (
                        <li key={permiso} className="flex items-start gap-2">
                          <Icon name="check" className="mt-0.5 size-4 flex-none text-ok" />
                          <span>{permiso}</span>
                        </li>
                      ))}
                    </ul>
                  </>
                )}
              </article>
            )
          })}
        </div>
      )}
    </>
  )
}