import { createBrowserRouter, Navigate, type RouteObject } from 'react-router'
import { CatalogosLayout } from '../features/admin/catalogos/CatalogosLayout'
import { GuestOnly, HomeRedirect, RequireAuth } from '../features/auth/guards'
import { AppShell } from '../features/shell/AppShell'
import type { Rol } from '../lib/domain'
import { AreasAdminPage } from '../pages/AreasAdminPage'
import { AsignadasPage } from '../pages/AsignadasPage'
import { CategoriasAdminPage } from '../pages/CategoriasAdminPage'
import { ConfiguracionAdminPage } from '../pages/ConfiguracionAdminPage'
import { DetalleSolicitudPage } from '../pages/DetalleSolicitudPage'
import { EstadosAdminPage } from '../pages/EstadosAdminPage'
import { HistorialTecnicoPage } from '../pages/HistorialTecnicoPage'
import { InicioAdminPage } from '../pages/InicioAdminPage'
import { InicioEstudiantePage } from '../pages/InicioEstudiantePage'
import { InicioSupervisorPage } from '../pages/InicioSupervisorPage'
import { InicioTecnicoPage } from '../pages/InicioTecnicoPage'
import { LoginPage } from '../pages/LoginPage'
import { MisSolicitudesPage } from '../pages/MisSolicitudesPage'
import { NotFoundPage } from '../pages/NotFoundPage'
import { NotificacionesPage } from '../pages/NotificacionesPage'
import { NuevaSolicitudPage } from '../pages/NuevaSolicitudPage'
import { PerfilPage } from '../pages/PerfilPage'
import { PrioridadesAdminPage } from '../pages/PrioridadesAdminPage'
import { ReportesPage } from '../pages/ReportesPage'
import { RolesAdminPage } from '../pages/RolesAdminPage'
import { SolicitudesAdminPage } from '../pages/SolicitudesAdminPage'
import { SolicitudesAreaPage } from '../pages/SolicitudesAreaPage'
import { TecnicosPage } from '../pages/TecnicosPage'
import { UsuariosAdminPage } from '../pages/UsuariosAdminPage'

const forRole = (rol: Rol, children: RouteObject[]): RouteObject => ({
  element: <RequireAuth roles={[rol]} />,
  children,
})

export const router = createBrowserRouter([
  {
    element: <GuestOnly />,
    children: [{ path: '/login', element: <LoginPage /> }],
  },
  {
    element: <RequireAuth />,
    children: [
      { path: '/', element: <HomeRedirect /> },
      {
        element: <AppShell />,
        children: [
          forRole('ESTUDIANTE', [
            { path: '/inicio', element: <InicioEstudiantePage /> },
            { path: '/solicitudes', element: <MisSolicitudesPage /> },
            { path: '/solicitudes/nueva', element: <NuevaSolicitudPage /> },
            { path: '/solicitudes/:codigo', element: <DetalleSolicitudPage /> },
          ]),
          forRole('TECNICO', [
            { path: '/tecnico', element: <InicioTecnicoPage /> },
            { path: '/tecnico/asignadas', element: <AsignadasPage /> },
            { path: '/tecnico/asignadas/:codigo', element: <DetalleSolicitudPage /> },
            { path: '/tecnico/historial', element: <HistorialTecnicoPage /> },
            { path: '/tecnico/historial/:codigo', element: <DetalleSolicitudPage /> },
          ]),
          forRole('SUPERVISOR', [
            { path: '/supervisor', element: <InicioSupervisorPage /> },
            { path: '/supervisor/solicitudes', element: <SolicitudesAreaPage /> },
            { path: '/supervisor/solicitudes/:codigo', element: <DetalleSolicitudPage /> },
            { path: '/supervisor/tecnicos', element: <TecnicosPage /> },
            { path: '/supervisor/reportes', element: <ReportesPage /> },
          ]),
          forRole('ADMINISTRADOR', [
            { path: '/admin', element: <InicioAdminPage /> },
            { path: '/admin/solicitudes', element: <SolicitudesAdminPage /> },
            { path: '/admin/solicitudes/:codigo', element: <DetalleSolicitudPage /> },
            { path: '/admin/reportes', element: <ReportesPage /> },
            { path: '/admin/usuarios', element: <UsuariosAdminPage /> },
            { path: '/admin/roles', element: <RolesAdminPage /> },
            {
              path: '/admin/catalogos',
              element: <CatalogosLayout />,
              children: [
                { index: true, element: <Navigate to="/admin/catalogos/areas" replace /> },
                { path: 'areas', element: <AreasAdminPage /> },
                { path: 'categorias', element: <CategoriasAdminPage /> },
                { path: 'prioridades', element: <PrioridadesAdminPage /> },
                { path: 'estados', element: <EstadosAdminPage /> },
              ],
            },
            { path: '/admin/areas', element: <Navigate to="/admin/catalogos/areas" replace /> },
            { path: '/admin/categorias', element: <Navigate to="/admin/catalogos/categorias" replace /> },
            { path: '/admin/prioridades', element: <Navigate to="/admin/catalogos/prioridades" replace /> },
            { path: '/admin/estados', element: <Navigate to="/admin/catalogos/estados" replace /> },
            { path: '/admin/configuracion', element: <ConfiguracionAdminPage /> },
          ]),
          { path: '/notificaciones', element: <NotificacionesPage /> },
          { path: '/perfil', element: <PerfilPage /> },
        ],
      },
    ],
  },
  { path: '*', element: <NotFoundPage /> },
])