import { useEffect, useState, type FormEvent } from 'react'
import { Button } from '../../../../components/ui/Button'
import { Field, FieldError } from '../../../../components/ui/Field'
import { Icon } from '../../../../components/ui/Icon'
import { inputClass } from '../../../../components/ui/inputClass'
import { ApiError } from '../../../../lib/api'
import { plazoTexto } from '../../../../lib/format'
import type { GuardarPrioridadPayload, PrioridadAdmin } from '../types'
import {
  LIMITES_PRIORIDAD,
  parseEnteroEstricto,
  validarPrioridad,
  type ErroresPrioridad,
} from '../validacion'

type PrioridadFormModalProps = {
  prioridad: PrioridadAdmin | null
  onClose: () => void
  onSave: (payload: GuardarPrioridadPayload) => Promise<void>
}

export function PrioridadFormModal({ prioridad, onClose, onSave }: PrioridadFormModalProps) {
  const esEdicion = prioridad !== null
  const [nombre, setNombre] = useState(prioridad?.nombre ?? '')
  const [slaDias, setSlaDias] = useState(prioridad ? String(prioridad.slaDias) : '3')
  const [diasHabiles, setDiasHabiles] = useState(prioridad?.diasHabiles ?? true)
  const [orden, setOrden] = useState(prioridad?.orden != null ? String(prioridad.orden) : '')
  const [activo, setActivo] = useState(prioridad?.activo ?? true)
  const [errores, setErrores] = useState<ErroresPrioridad>({})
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
    if (enviado) setErrores(validarPrioridad({ nombre: valor, slaDias, orden }))
    setAviso(null)
  }

  const actualizarSlaDias = (valor: string) => {
    setSlaDias(valor)
    if (enviado) setErrores(validarPrioridad({ nombre, slaDias: valor, orden }))
    setAviso(null)
  }

  const actualizarOrden = (valor: string) => {
    setOrden(valor)
    if (enviado) setErrores(validarPrioridad({ nombre, slaDias, orden: valor }))
    setAviso(null)
  }

  const slaPreview = parseEnteroEstricto(slaDias)
  const mostrarPreview =
    slaPreview != null && slaPreview >= LIMITES_PRIORIDAD.slaMin && slaPreview <= LIMITES_PRIORIDAD.slaMax

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setEnviado(true)
    setAviso(null)

    const encontrados = validarPrioridad({ nombre, slaDias, orden })
    setErrores(encontrados)
    if (Object.keys(encontrados).length > 0) {
      const primerCampo = encontrados.nombre
        ? 'prioridad-nombre'
        : encontrados.slaDias
          ? 'prioridad-sla'
          : 'prioridad-orden'
      document.getElementById(primerCampo)?.focus()
      return
    }

    const slaNumero = parseEnteroEstricto(slaDias)
    if (slaNumero == null) return
    const ordenNumero = orden.trim() ? parseEnteroEstricto(orden) : null

    setGuardando(true)
    try {
      await onSave({
        nombre: nombre.trim(),
        slaDias: slaNumero,
        diasHabiles,
        orden: ordenNumero,
        activo,
      })
    } catch (error) {
      const apiError = error instanceof ApiError ? error : null
      if (apiError && Object.keys(apiError.fieldErrors).length > 0) {
        setErrores({
          nombre: apiError.fieldErrors.nombre,
          slaDias: apiError.fieldErrors.slaDias,
          diasHabiles: apiError.fieldErrors.diasHabiles,
          orden: apiError.fieldErrors.orden,
        })
        if (
          !apiError.fieldErrors.nombre &&
          !apiError.fieldErrors.slaDias &&
          !apiError.fieldErrors.diasHabiles &&
          !apiError.fieldErrors.orden
        ) {
          setAviso(apiError.message)
        }
      } else {
        setAviso(apiError?.message ?? 'No se pudo guardar la prioridad. Inténtalo nuevamente.')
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
        aria-labelledby="prioridad-modal-titulo"
        className="w-full max-w-[540px] rounded-card border border-line bg-surface shadow-xl"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-start justify-between gap-4 border-b border-line px-6 py-4">
          <div>
            <h2 id="prioridad-modal-titulo" className="text-[22px] leading-snug font-bold">
              {esEdicion ? 'Editar prioridad' : 'Nueva prioridad'}
            </h2>
            <p className="mt-0.5 text-[13px] text-muted">
              {esEdicion
                ? 'Actualiza el nombre, plazo SLA y orden de la prioridad. El nuevo SLA aplicará solo a futuras solicitudes.'
                : 'Registra un nivel de prioridad con su plazo máximo de atención (SLA).'}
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
              id="prioridad-nombre"
              label="Nombre"
              required
              error={errores.nombre}
              hint={`${nombre.trim().length}/${LIMITES_PRIORIDAD.nombreMax} caracteres`}
            >
              <input
                id="prioridad-nombre"
                type="text"
                value={nombre}
                maxLength={LIMITES_PRIORIDAD.nombreMax}
                autoFocus
                onChange={(e) => actualizarNombre(e.target.value)}
                placeholder="Ej. Crítica"
                aria-invalid={!!errores.nombre}
                aria-describedby={errores.nombre ? 'prioridad-nombre-error prioridad-nombre-hint' : 'prioridad-nombre-hint'}
                className={inputClass(!!errores.nombre)}
              />
            </Field>

            <div className="grid gap-4 sm:grid-cols-2">
              <Field
                id="prioridad-sla"
                label="Plazo en días (SLA)"
                required
                error={errores.slaDias}
                hint={
                  mostrarPreview
                    ? `Plazo resultante: ${plazoTexto(slaPreview, diasHabiles)}.`
                    : `Entre ${LIMITES_PRIORIDAD.slaMin} y ${LIMITES_PRIORIDAD.slaMax} días.`
                }
              >
                <input
                  id="prioridad-sla"
                  type="number"
                  inputMode="numeric"
                  min={LIMITES_PRIORIDAD.slaMin}
                  max={LIMITES_PRIORIDAD.slaMax}
                  step={1}
                  value={slaDias}
                  onChange={(e) => actualizarSlaDias(e.target.value)}
                  placeholder="Ej. 3"
                  aria-invalid={!!errores.slaDias}
                  aria-describedby={errores.slaDias ? 'prioridad-sla-error prioridad-sla-hint' : 'prioridad-sla-hint'}
                  className={inputClass(!!errores.slaDias)}
                />
              </Field>

              <Field
                id="prioridad-orden"
                label="Orden"
                optional
                error={errores.orden}
                hint={esEdicion ? '1 = mayor urgencia.' : '1 = mayor urgencia; vacío asigna al final.'}
              >
                <input
                  id="prioridad-orden"
                  type="number"
                  inputMode="numeric"
                  min={LIMITES_PRIORIDAD.ordenMin}
                  max={LIMITES_PRIORIDAD.ordenMax}
                  step={1}
                  value={orden}
                  onChange={(e) => actualizarOrden(e.target.value)}
                  placeholder="Ej. 1"
                  aria-invalid={!!errores.orden}
                  aria-describedby={errores.orden ? 'prioridad-orden-error prioridad-orden-hint' : 'prioridad-orden-hint'}
                  className={inputClass(!!errores.orden)}
                />
              </Field>
            </div>

            <fieldset>
              <legend id="prioridad-tipo-dias-label" className="text-[13px] font-semibold">
                Tipo de días <span aria-hidden className="text-bad">*</span>
              </legend>
              <div
                role="radiogroup"
                aria-labelledby="prioridad-tipo-dias-label"
                className="mt-1.5 grid gap-2"
              >
                <label className="flex cursor-pointer items-start gap-2.5 rounded border border-line bg-field px-3.5 py-2.5 text-[13px] hover:bg-line-soft/40">
                  <input
                    type="radio"
                    name="tipoDias"
                    value="habiles"
                    checked={diasHabiles}
                    onChange={() => {
                      setDiasHabiles(true)
                      setAviso(null)
                    }}
                    className="mt-0.5 size-4 accent-primary"
                  />
                  <span>
                    <b className="font-semibold">Días hábiles (Lunes a Viernes)</b>
                    <span className="block text-xs text-muted">
                      El cómputo del plazo omite sábados y domingos.
                    </span>
                  </span>
                </label>

                <label className="flex cursor-pointer items-start gap-2.5 rounded border border-line bg-field px-3.5 py-2.5 text-[13px] hover:bg-line-soft/40">
                  <input
                    type="radio"
                    name="tipoDias"
                    value="calendario"
                    checked={!diasHabiles}
                    onChange={() => {
                      setDiasHabiles(false)
                      setAviso(null)
                    }}
                    className="mt-0.5 size-4 accent-primary"
                  />
                  <span>
                    <b className="font-semibold">Días calendario (incluye fines de semana)</b>
                    <span className="block text-xs text-muted">
                      Cuenta todos los días corridos, incluidos sábados y domingos.
                    </span>
                  </span>
                </label>
              </div>
              <FieldError id="prioridad-tipo-dias-error" message={errores.diasHabiles} />
            </fieldset>

            <label className="flex items-start gap-2.5 rounded border border-line bg-field px-3.5 py-2.5 text-[13px]">
              <input
                id="prioridad-activo"
                type="checkbox"
                checked={activo}
                onChange={(e) => {
                  setActivo(e.target.checked)
                  setAviso(null)
                }}
                className="mt-0.5 size-4 accent-primary"
              />
              <span>
                <b className="font-semibold">Prioridad activa</b>
                <span className="block text-xs text-muted">
                  Las prioridades inactivas no aparecen en el formulario de Nueva Solicitud. Siempre debe quedar al menos una activa.
                </span>
              </span>
            </label>
          </div>

          <div className="mt-6 flex justify-end gap-2.5 border-t border-line pt-4 max-sm:flex-col-reverse">
            <Button onClick={onClose} disabled={guardando}>
              Cancelar
            </Button>
            <Button type="submit" variant="primary" disabled={guardando} aria-busy={guardando}>
              {guardando ? 'Guardando…' : esEdicion ? 'Guardar cambios' : 'Crear prioridad'}
            </Button>
          </div>
        </form>
      </div>
    </div>
  )
}
