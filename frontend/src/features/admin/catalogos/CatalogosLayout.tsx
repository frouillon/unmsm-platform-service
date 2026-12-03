import { NavLink, Outlet } from 'react-router'
import { EmptyState } from '../../../components/ui/EmptyState'
import { Icon, type IconName } from '../../../components/ui/Icon'
import { PageHeader } from '../../../components/ui/PageHeader'

type CatalogoTab = {
  to: string
  label: string
  icon: IconName
}

const TABS: CatalogoTab[] = [
  { to: '/admin/catalogos/areas', label: 'Áreas', icon: 'building' },
  { to: '/admin/catalogos/categorias', label: 'Categorías', icon: 'tag' },
  { to: '/admin/catalogos/prioridades', label: 'Prioridades (SLA)', icon: 'flag' },
  { to: '/admin/catalogos/estados', label: 'Estados', icon: 'layers' },
]

export function CatalogosLayout() {
  return (
    <>
      <PageHeader
        title="Administración de catálogos"
        subtitle="Gestiona las áreas responsables, categorías, prioridades con SLA y estados del sistema."
      />

      <nav
        aria-label="Secciones de catálogos"
        className="mb-6 flex flex-wrap gap-1.5 border-b border-line pb-3"
      >
        {TABS.map((tab) => (
          <NavLink
            key={tab.to}
            to={tab.to}
            className={({ isActive }) =>
              `inline-flex items-center gap-2 rounded border px-3.5 py-2 text-[13px] font-semibold transition-colors max-sm:min-h-11 ${
                isActive
                  ? 'border-primary bg-primary text-white'
                  : 'border-line bg-surface text-ink hover:bg-line-soft'
              }`
            }
          >
            <Icon name={tab.icon} className="size-4" />
            <span>{tab.label}</span>
          </NavLink>
        ))}
      </nav>

      <Outlet />
    </>
  )
}

export function CatalogoPendiente({ title, description, icon }: { title: string; description: string; icon: IconName }) {
  return (
    <div className="rounded-card border border-line bg-surface">
      <EmptyState icon={icon} title={title} description={description} />
    </div>
  )
}
