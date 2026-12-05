import { useEffect, useMemo, useState, type FormEvent } from 'react'
import { Button } from '../../../../components/ui/Button'
import { Field } from '../../../../components/ui/Field'
import { Icon } from '../../../../components/ui/Icon'
import { inputClass } from '../../../../components/ui/inputClass'
import { ApiError } from '../../../../lib/api'
import { ROL_LABEL } from '../../../../lib/domain'
import type { AreaAdmin } from '../../areas/types'
import type { GuardarUsuarioPayload, RolAdmin, UsuarioAdmin } from '../types'
import { validarUsuario, type ErroresUsuario } from '../validacion'

type UsuarioFormModalProps = {
  usuario: UsuarioAdmin | null
  roles: RolAdmin[]
  areas: AreaAdmin[]
  onClose: () => void
  onSave: (payload: GuardarUsuarioPayload) => Promise<void>
}

export function UsuarioFormModal({ usuario, roles, areas, onClose, onSave }: UsuarioFormModalProps) {
  const esEdicion = usuario !== null
  const areasActivas = useMemo(() => areas.filter((a) => a.activo), [areas])

  const [nombres, setNombres] = useState(usuario?.nombres ?? '')
  const [correo, setCorreo] = useState(usuario?.correo ?? '')
  const [password, setPassword] = useState('')
  const [rolId, setRolId] = useState<number | null>(usuario?.rolId ?? null)
  const [areaId, setAreaId] = useState<number | null>(usuario?.areaId ?? null)
  const [activo, setActivo] = useState(usuario?.activo ?? true)
  const [errores, setErrores] = useState<ErroresUsuario>({})
  const [enviado, setEnviado] = useState(false)
  const [guardando, setGuardando] = useState(false)
  const [aviso, setAviso] = useState<string | null>(null)

  const rolActual = roles.find((r) => r.id === rolId) ?? null
  const esEstudiante = rolActual?.nombre === 'ESTUDIANTE'
  const requiereArea = rolActual?.nombre === 'TECNICO' || rolActual?.nombre === 'SUPERVISOR'

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && !guardando) onClose()
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [guardando, onClose])

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setEnviado(true)
    setAviso(null)

    const encontrados = validarUsuario(
      { nombres, correo, password, rolId, rolNombre: rolActual?.nombre ?? null, areaId: esEstudiante ? null : areaId },
      esEdicion,
    )
    setErrores(encontrados)
    if (Object.keys(encontrados).length > 0) return
    if (rolId == null) return

    setGuardando(true)
    try {
      await onSave({
        nombres: nombres.trim(),
        correo: correo.trim().toLowerCase(),
        password: password.trim() ? password : null,
        rolId,
        areaId: esEstudiante ? null : areaId,
        activo,
      })
    } catch (error) {
      const apiError = error instanceof ApiError ? error : null
      if (apiError && Object.keys(apiError.fieldErrors).length > 0) {
        setErrores({
          nombres: apiError.fieldErrors.nombres,
          correo: apiError.fieldErrors.correo,
          password: apiError.fieldErrors.password,
          rolId: apiError.fieldErrors.rolId,
          areaId: apiError.fieldErrors.areaId,
        })
      } else {
        setAviso(apiError?.message ?? 'No se pudo guardar el usuario. Inténtalo nuevamente.')
      }
    } finally {
      setGuardando(false)
    }
  }

  return (
    <div
      className="fixed inset-0 z-50 grid place-items-center bg-ink/45 p-4"
      onClick={() => {
        if (!guardando) onClose()
      }}
    >
      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby="usuario-modal-titulo"
        className="max-h-[90vh] w-full max-w-[540px] overflow-y-auto rounded-card border border-line bg-surface shadow-xl"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-start justify-between gap-4 border-b border-line px-6 py-4">
          <div>
            <h2 id="usuario-modal-titulo" className="text-[22px] leading-snug font-bold">
              {esEdicion ? 'Editar usuario' : 'Nuevo usuario'}
            </h2>
            <p className="mt-0.5 text-[13px] text-muted">
              {esEdicion
                ? 'Actualiza los datos, rol o área de la cuenta institucional.'
                : 'Registra una cuenta institucional y asígnale su rol en el sistema.'}
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            disabled={guardando}
            aria-label="Cerrar ventana"
            className="grid size-8 flex-none place-items-center rounded text-muted transition-colors hover:bg-line-soft hover:text-ink disabled:opacity-50"
          >
            <Icon name="x" className="size-[18px]" />
          </button>
        </div>

        <form noValidate onSubmit={handleSubmit} aria-busy={guardando} className="px-6 py-5">
          {aviso && (
            <div
              role="alert"
              className="mb-4 flex items-start gap-2.5 rounded-md bg-bad-soft px-3 py-2.5 text-[13px] font-medium text-bad"
            >
              <Icon name="alert" className="mt-px size-[18px]" />
              <span>{aviso}</span>
            </div>
          )}

          <div className="grid gap-4">
            <Field id="usuario-nombres" label="Nombres y apellidos" required error={errores.nombres}>
              <input
                id="usuario-nombres"
                type="text"
                value={nombres}
                maxLength={150}
                autoFocus
                onChange={(e) => {
                  setNombres(e.target.value)
                  if (enviado) setErrores((prev) => ({ ...prev, nombres: undefined }))
                }}
                placeholder="Ej. Ana Torres"
                className={inputClass(!!errores.nombres)}
              />
            </Field>

            <Field id="usuario-correo" label="Correo institucional" required error={errores.correo}>
              <input
                id="usuario-correo"
                type="email"
                value={correo}
                maxLength={150}
                onChange={(e) => {
                  setCorreo(e.target.value)
                  if (enviado) setErrores((prev) => ({ ...prev, correo: undefined }))
                }}
                placeholder="nombre.apellido@unmsm.edu.pe"
                className={inputClass(!!errores.correo)}
              />
            </Field>

            <Field
              id="usuario-password"
              label={esEdicion ? 'Nueva contraseña' : 'Contraseña inicial'}
              required={!esEdicion}
              optional={esEdicion}
              error={errores.password}
              hint={esEdicion ? 'Déjalo vacío para conservar la contraseña actual.' : 'Mínimo 6 caracteres.'}
            >
              <input
                id="usuario-password"
                type="password"
                value={password}
                maxLength={100}
                onChange={(e) => {
                  setPassword(e.target.value)
                  if (enviado) setErrores((prev) => ({ ...prev, password: undefined }))
                }}
                placeholder={esEdicion ? 'Sin cambios' : 'Mínimo 6 caracteres'}
                className={inputClass(!!errores.password)}
              />
            </Field>

            <div className="grid gap-4 sm:grid-cols-2">
              <Field id="usuario-rol" label="Rol" required error={errores.rolId}>
                <select
                  id="usuario-rol"
                  value={rolId ?? ''}
                  onChange={(e) => {
                    const siguiente = e.target.value ? Number(e.target.value) : null
                    setRolId(siguiente)
                    const rolSel = roles.find((r) => r.id === siguiente)
                    if (rolSel?.nombre === 'ESTUDIANTE') setAreaId(null)
                    if (enviado) setErrores((prev) => ({ ...prev, rolId: undefined, areaId: undefined }))
                  }}
                  className={inputClass(!!errores.rolId)}
                >
                  <option value="">Selecciona un rol</option>
                  {roles.map((r) => (
                    <option key={r.id} value={r.id}>
                      {ROL_LABEL[r.nombre] ?? r.nombre}
                    </option>
                  ))}
                </select>
              </Field>

              <Field
                id="usuario-area"
                label="Área responsable"
                required={requiereArea}
                optional={!requiereArea}
                error={errores.areaId}
              >
                <select
                  id="usuario-area"
                  value={esEstudiante ? '' : (areaId ?? '')}
                  disabled={esEstudiante}
                  onChange={(e) => {
                    setAreaId(e.target.value ? Number(e.target.value) : null)
                    if (enviado) setErrores((prev) => ({ ...prev, areaId: undefined }))
                  }}
                  className={`${inputClass(!!errores.areaId)} disabled:cursor-not-allowed disabled:opacity-60`}
                >
                  <option value="">{esEstudiante ? 'No aplica' : 'Sin área asignada'}</option>
                  {areasActivas.map((a) => (
                    <option key={a.id} value={a.id}>
                      {a.nombre}
                    </option>
                  ))}
                </select>
              </Field>
            </div>

            <label className="flex items-start gap-2.5 rounded border border-line bg-field px-3.5 py-2.5 text-[13px]">
              <input
                type="checkbox"
                checked={activo}
                onChange={(e) => setActivo(e.target.checked)}
                className="mt-0.5 size-4 accent-primary"
              />
              <span>
                <b className="font-semibold">Cuenta activa</b>
                <span className="block text-xs text-muted">
                  Los usuarios inactivos no pueden iniciar sesión pero conservan su historial de solicitudes.
                </span>
              </span>
            </label>
          </div>

          <div className="mt-6 flex justify-end gap-2.5 border-t border-line pt-4 max-sm:flex-col-reverse">
            <Button onClick={onClose} disabled={guardando}>
              Cancelar
            </Button>
            <Button type="submit" variant="primary" disabled={guardando} aria-busy={guardando}>
              {guardando ? 'Guardando…' : esEdicion ? 'Guardar cambios' : 'Crear usuario'}
            </Button>
          </div>
        </form>
      </div>
    </div>
  )
}