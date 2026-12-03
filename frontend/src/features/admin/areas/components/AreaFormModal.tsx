import { useEffect, useState, type FormEvent } from 'react'
import { Button } from '../../../../components/ui/Button'
import { Field } from '../../../../components/ui/Field'
import { Icon } from '../../../../components/ui/Icon'
import { inputClass } from '../../../../components/ui/inputClass'
import { ApiError } from '../../../../lib/api'
import type { AreaAdmin, GuardarAreaPayload } from '../types'
import { LIMITES_AREA, validarArea, type ErroresArea } from '../validacion'

type AreaFormModalProps = {
  area: AreaAdmin | null
  onClose: () => void
  onSave: (payload: GuardarAreaPayload) => Promise<void>
}

export function AreaFormModal({ area, onClose, onSave }: AreaFormModalProps) {
  const esEdicion = area !== null
  const [nombre, setNombre] = useState(area?.nombre ?? '')
  const [descripcion, setDescripcion] = useState(area?.descripcion ?? '')
  const [activo, setActivo] = useState(area?.activo ?? true)
  const [errores, setErrores] = useState<ErroresArea>({})
  const [enviado, setEnviado] = useState(false)
  const [guardando, setGuardando] = useState(false)
  const [aviso, setAviso] = useState<string | null>(null)

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && !guardando) onClose()
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [guardando, onClose])

  const actualizarNombre = (valor: string) => {
    setNombre(valor)
    if (enviado) setErrores(validarArea({ nombre: valor, descripcion }))
    setAviso(null)
  }

  const actualizarDescripcion = (valor: string) => {
    setDescripcion(valor)
    if (enviado) setErrores(validarArea({ nombre, descripcion: valor }))
    setAviso(null)
  }

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setEnviado(true)
    setAviso(null)

    const encontrados = validarArea({ nombre, descripcion })
    setErrores(encontrados)
    if (Object.keys(encontrados).length > 0) {
      document.getElementById(encontrados.nombre ? 'area-nombre' : 'area-descripcion')?.focus()
      return
    }

    setGuardando(true)
    try {
      const descLimpia = descripcion.trim()
      await onSave({
        nombre: nombre.trim(),
        descripcion: descLimpia ? descLimpia : null,
        activo,
      })
    } catch (error) {
      const apiError = error instanceof ApiError ? error : null
      if (apiError && Object.keys(apiError.fieldErrors).length > 0) {
        setErrores({
          nombre: apiError.fieldErrors.nombre,
          descripcion: apiError.fieldErrors.descripcion,
        })
        if (!apiError.fieldErrors.nombre && !apiError.fieldErrors.descripcion) {
          setAviso(apiError.message)
        }
      } else {
        setAviso(apiError?.message ?? 'No se pudo guardar el área. Inténtalo nuevamente.')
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
        aria-labelledby="area-modal-titulo"
        className="w-full max-w-[520px] rounded-card border border-line bg-surface shadow-xl"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-start justify-between gap-4 border-b border-line px-6 py-4">
          <div>
            <h2 id="area-modal-titulo" className="text-[22px] leading-snug font-bold">
              {esEdicion ? 'Editar área responsable' : 'Nueva área responsable'}
            </h2>
            <p className="mt-0.5 text-[13px] text-muted">
              {esEdicion
                ? 'Actualiza los datos del área. El nombre debe seguir siendo único.'
                : 'Registra un equipo o unidad responsable de atender solicitudes.'}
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
            <Field
              id="area-nombre"
              label="Nombre del área"
              required
              error={errores.nombre}
              hint={`${nombre.trim().length}/${LIMITES_AREA.nombreMax} caracteres`}
            >
              <input
                id="area-nombre"
                type="text"
                value={nombre}
                maxLength={LIMITES_AREA.nombreMax}
                autoFocus
                onChange={(e) => actualizarNombre(e.target.value)}
                placeholder="Ej. Bienestar universitario"
                aria-invalid={!!errores.nombre}
                aria-describedby={errores.nombre ? 'area-nombre-error area-nombre-hint' : 'area-nombre-hint'}
                className={inputClass(!!errores.nombre)}
              />
            </Field>

            <Field
              id="area-descripcion"
              label="Descripción"
              optional
              error={errores.descripcion}
              hint={`${descripcion.trim().length}/${LIMITES_AREA.descripcionMax} caracteres`}
            >
              <textarea
                id="area-descripcion"
                value={descripcion}
                maxLength={LIMITES_AREA.descripcionMax}
                rows={3}
                onChange={(e) => actualizarDescripcion(e.target.value)}
                placeholder="Resume brevemente los servicios o solicitudes que atiende esta área."
                aria-invalid={!!errores.descripcion}
                aria-describedby={
                  errores.descripcion ? 'area-descripcion-error area-descripcion-hint' : 'area-descripcion-hint'
                }
                className={`${inputClass(!!errores.descripcion)} h-auto min-h-24 resize-y py-2.5`}
              />
            </Field>

            <label className="flex items-center gap-2.5 rounded border border-line bg-field px-3.5 py-2.5 text-[13px]">
              <input
                type="checkbox"
                checked={activo}
                onChange={(e) => setActivo(e.target.checked)}
                className="size-4 accent-primary"
              />
              <span>
                <b className="font-semibold">Área activa</b>
                <span className="block text-xs text-muted">
                  Las áreas inactivas conservan su historial pero no aparecen en nuevos filtros operativos.
                </span>
              </span>
            </label>
          </div>

          <div className="mt-6 flex justify-end gap-2.5 border-t border-line pt-4 max-sm:flex-col-reverse">
            <Button onClick={onClose} disabled={guardando}>
              Cancelar
            </Button>
            <Button type="submit" variant="primary" disabled={guardando} aria-busy={guardando}>
              {guardando ? 'Guardando…' : esEdicion ? 'Guardar cambios' : 'Crear área'}
            </Button>
          </div>
        </form>
      </div>
    </div>
  )
}
