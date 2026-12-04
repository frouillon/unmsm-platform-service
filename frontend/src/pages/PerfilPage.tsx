import { Button } from '../components/ui/Button'
import { PageHeader } from '../components/ui/PageHeader'
import { useAuth } from '../features/auth/useAuth'
import { iniciales, ROL_LABEL } from '../lib/domain'

export function PerfilPage() {
  const { usuario, logout } = useAuth()

  if (!usuario) return null

  const filas: { etiqueta: string; valor: string }[] = [
    { etiqueta: 'Nombre', valor: usuario.nombres },
    { etiqueta: 'Correo institucional', valor: usuario.correo },
    { etiqueta: 'Rol', valor: ROL_LABEL[usuario.rol] ?? usuario.rol },
    { etiqueta: 'Área', valor: usuario.areaNombre ?? 'Sin área asignada' },
  ]

  return (
    <div className="mx-auto max-w-[720px]">
      <PageHeader
        title="Perfil"
        subtitle="Tu cuenta institucional en San Marcos Servicios."
        actions={
          <Button onClick={logout}>
            Cerrar sesión
          </Button>
        }
      />

      <section className="rounded-card border border-line bg-surface p-5 sm:p-6">
        <div className="mb-6 flex items-center gap-4">
          <span
            aria-hidden
            className="grid size-14 place-items-center rounded-full border border-line text-lg font-semibold text-primary"
          >
            {iniciales(usuario.nombres)}
          </span>
          <div>
            <h2 className="text-xl font-bold">{usuario.nombres}</h2>
            <p className="text-[13px] text-muted">{usuario.correo}</p>
          </div>
        </div>

        <dl className="grid gap-0 border-t border-line">
          {filas.map((f) => (
            <div
              key={f.etiqueta}
              className="grid gap-1 border-b border-line-soft py-3.5 sm:grid-cols-[180px_1fr] sm:gap-4"
            >
              <dt className="text-[13px] font-semibold text-muted">{f.etiqueta}</dt>
              <dd className="text-[15px]">{f.valor}</dd>
            </div>
          ))}
        </dl>
      </section>
    </div>
  )
}
