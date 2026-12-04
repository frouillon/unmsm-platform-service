import { useEffect, useState, type FormEvent } from 'react'
import { Button } from '../../../../components/ui/Button'
import { Field } from '../../../../components/ui/Field'
import { Icon } from '../../../../components/ui/Icon'
import { inputClass } from '../../../../components/ui/inputClass'
import { ApiError } from '../../../../lib/api'
import type { EstadoAdmin, GuardarEstadoPayload } from '../types'
import {
  LIMITES_ESTADO,
  parseEnteroEstricto,
  sugerirCodigoEstado,
  validarEstado,
  type ErroresEstado,
} from '../validacion'

type EstadoFormModalProps = {
  estado: EstadoAdmin | null
  onClose: () => void
  onSave: (payload: GuardarEstadoPayload) => Promise<void>
}

export function EstadoFormModal({ estado, onClose, onSave }: EstadoFormModalProps) {
  const esEdicion = estado !== null
  const esSistema = Boolean(estado?.esSistema)

  const [nombre, setNombre] = useState(estado?.nombre ?? '')
  const [codigo, setCodigo] = useState(estado?.codigo ?? '')
  const [codigoEditadoManualmente, setCodigoEditadoManualmente] = useState(esEdicion)
  const [descripcion, setDescripcion] = useState(estado?.descripcion ?? '')
  const [orden, setOrden] = useState(estado ? String(estado.orden) : '')
  const [esFinal, setEsFinal] = useState(estado?.esFinal ?? false)
  const [activo, setActivo] = useState(estado?.activo ?? true)
  const [errores, setErrores] = useState<ErroresEstado>({})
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

  const revalidar = (datos: { codigo: string; nombre: string; descripcion: string; orden: string }) => {
    if (enviado) setErrores(validarEstado(datos, { esSistema }))
  }

  const actualizarNombre = (valor: string) => {
    setNombre(valor)
    const siguienteCodigo = !codigoEditadoManualmente ? sugerirCodigoEstado(valor) : codigo
    if (!codigoEditadoManualmente) {
      setCodigo(siguienteCodigo)
    }
    revalidar({ codigo: siguienteCodigo, nombre: valor, descripcion, orden })
    setAviso(null)
  }

  const actualizarCodigo = (valor: string) => {
    setCodigoEditadoManualmente(true)
    setCodigo(valor)
    revalidar({ codigo: valor, nombre, descripcion, orden })
    setAviso(null)
  }

  const actualizarDescripcion = (valor: string) => {
    setDescripcion(valor)
    revalidar({ codigo, nombre, descripcion: valor, orden })
    setAviso(null)
  }

  const actualizarOrden = (valor: string) => {
    setOrden(valor)
    revalidar({ codigo, nombre, descripcion, orden: valor })
    setAviso(null)
  }

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setEnviado(true)
    setAviso(null)

    const encontrados = validarEstado({ codigo, nombre, descripcion, orden }, { esSistema })
    setErrores(encontrados)
    if (Object.keys(encontrados).length > 0) {
      const primerCampo = encontrados.nombre
        ? 'estado-nombre'
        : encontrados.codigo
          ? 'estado-codigo'
          : encontrados.descripcion
            ? 'estado-descripcion'
            : 'estado-orden'
      document.getElementById(primerCampo)?.focus()
      return
    }

    const descripcionNormalizada = descripcion.trim() || null
    const payload: GuardarEstadoPayload = esSistema && estado
      ? {
          codigo: estado.codigo,
          nombre: estado.nombre,
          descripcion: descripcionNormalizada,
          orden: estado.orden,
          esFinal: estado.esFinal,
          activo: estado.activo,
        }
      : {
          codigo: codigo.trim().toUpperCase(),
          nombre: nombre.trim(),
          descripcion: descripcionNormalizada,
          orden: orden.trim() ? parseEnteroEstricto(orden) : null,
          esFinal,
          activo,
        }

    setGuardando(true)
    try {
      await onSave(payload)
    } catch (error) {
      const apiError = error instanceof ApiError ? error : null
      if (apiError && Object.keys(apiError.fieldErrors).length > 0) {
        setErrores({
          codigo: apiError.fieldErrors.codigo,
          nombre: apiError.fieldErrors.nombre,
          descripcion: apiError.fieldErrors.descripcion,
          orden: apiError.fieldErrors.orden,
        })
        if (
          !apiError.fieldErrors.codigo &&
          !apiError.fieldErrors.nombre &&
          !apiError.fieldErrors.descripcion &&
          !apiError.fieldErrors.orden
        ) {
          setAviso(apiError.message)
        }
      } else {
        setAviso(apiError?.message ?? 'No se pudo guardar el estado. Inténtalo nuevamente.')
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
        aria-labelledby="estado-modal-titulo"
        className="max-h-[90vh] w-full max-w-[540px] overflow-y-auto rounded-card border border-line bg-surface shadow-xl"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-start justify-between gap-4 border-b border-line px-6 py-4">
          <div>
            <h2 id="estado-modal-titulo" className="text-[22px] leading-snug font-bold">
              {esEdicion ? 'Editar estado' : 'Nuevo estado'}
            </h2>
            <p className="mt-0.5 text-[13px] text-muted">
              {esSistema
                ? 'Estado base protegido del ciclo de vida. Solo puedes actualizar su descripción.'
                : esEdicion
                  ? 'Actualiza los datos del estado personalizado en el catálogo.'
                  : 'Registra un estado personalizado para el catálogo administrativo.'}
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
          {esSistema && (
            <div
              role="note"
              className="mb-4 flex items-start gap-2.5 rounded-md border border-primary/25 bg-primary-soft px-3 py-2.5 text-[13px] text-ink"
            >
              <Icon name="shield" className="mt-px size-[18px] text-primary" />
              <span>
                Este estado pertenece al ciclo de vida base del sistema. Su nombre, código, orden, condición final y disponibilidad están protegidos.
              </span>
            </div>
          )}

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
              id="estado-nombre"
              label="Nombre"
              required
              error={errores.nombre}
              hint={`${nombre.trim().length}/${LIMITES_ESTADO.nombreMax} caracteres`}
            >
              <input
                id="estado-nombre"
                type="text"
                value={nombre}
                maxLength={LIMITES_ESTADO.nombreMax}
                autoFocus={!esSistema}
                disabled={esSistema}
                onChange={(e) => actualizarNombre(e.target.value)}
                placeholder="Ej. En espera de repuesto"
                aria-invalid={!!errores.nombre}
                aria-describedby={errores.nombre ? 'estado-nombre-error estado-nombre-hint' : 'estado-nombre-hint'}
                className={`${inputClass(!!errores.nombre)} disabled:cursor-not-allowed disabled:opacity-60`}
              />
            </Field>

            <div className="grid gap-4 sm:grid-cols-2">
              <Field
                id="estado-codigo"
                label="Código"
                required
                error={errores.codigo}
                hint="Formato UPPER_SNAKE_CASE (ej. EN_ESPERA)."
              >
                <input
                  id="estado-codigo"
                  type="text"
                  value={codigo}
                  maxLength={LIMITES_ESTADO.codigoMax}
                  disabled={esSistema}
                  onChange={(e) => actualizarCodigo(e.target.value)}
                  placeholder="Ej. EN_ESPERA_REPUESTO"
                  aria-invalid={!!errores.codigo}
                  aria-describedby={errores.codigo ? 'estado-codigo-error estado-codigo-hint' : 'estado-codigo-hint'}
                  className={`${inputClass(!!errores.codigo)} font-mono uppercase disabled:cursor-not-allowed disabled:opacity-60`}
                />
              </Field>

              <Field
                id="estado-orden"
                label="Orden"
                optional
                error={errores.orden}
                hint={esEdicion ? 'Entre 1 y 999.' : 'Entre 1 y 999; vacío asigna al final.'}
              >
                <input
                  id="estado-orden"
                  type="number"
                  inputMode="numeric"
                  min={LIMITES_ESTADO.ordenMin}
                  max={LIMITES_ESTADO.ordenMax}
                  step={1}
                  value={orden}
                  disabled={esSistema}
                  onChange={(e) => actualizarOrden(e.target.value)}
                  placeholder="Ej. 7"
                  aria-invalid={!!errores.orden}
                  aria-describedby={errores.orden ? 'estado-orden-error estado-orden-hint' : 'estado-orden-hint'}
                  className={`${inputClass(!!errores.orden)} disabled:cursor-not-allowed disabled:opacity-60`}
                />
              </Field>
            </div>

            <Field
              id="estado-descripcion"
              label="Descripción"
              optional
              error={errores.descripcion}
              hint={`${descripcion.trim().length}/${LIMITES_ESTADO.descripcionMax} caracteres`}
            >
              <textarea
                id="estado-descripcion"
                rows={3}
                value={descripcion}
                maxLength={LIMITES_ESTADO.descripcionMax}
                autoFocus={esSistema}
                onChange={(e) => actualizarDescripcion(e.target.value)}
                placeholder="Describe brevemente el significado o uso de este estado"
                aria-invalid={!!errores.descripcion}
                aria-describedby={
                  errores.descripcion
                    ? 'estado-descripcion-error estado-descripcion-hint'
                    : 'estado-descripcion-hint'
                }
                className={`${inputClass(!!errores.descripcion)} min-h-[84px] py-2`}
              />
            </Field>

            <label
              className={`flex items-start gap-2.5 rounded border border-line bg-field px-3.5 py-2.5 text-[13px] ${
                esSistema ? 'opacity-60' : ''
              }`}
            >
              <input
                id="estado-es-final"
                type="checkbox"
                checked={esFinal}
                disabled={esSistema}
                onChange={(e) => {
                  setEsFinal(e.target.checked)
                  setAviso(null)
                }}
                className="mt-0.5 size-4 accent-primary disabled:cursor-not-allowed"
              />
              <span>
                <b className="font-semibold">¿Es estado final?</b>
                <span className="block text-xs text-muted">
                  Indica si este estado representa la culminación definitiva de una solicitud.
                </span>
              </span>
            </label>

            <label
              className={`flex items-start gap-2.5 rounded border border-line bg-field px-3.5 py-2.5 text-[13px] ${
                esSistema ? 'opacity-60' : ''
              }`}
            >
              <input
                id="estado-activo"
                type="checkbox"
                checked={activo}
                disabled={esSistema}
                onChange={(e) => {
                  setActivo(e.target.checked)
                  setAviso(null)
                }}
                className="mt-0.5 size-4 accent-primary disabled:cursor-not-allowed"
              />
              <span>
                <b className="font-semibold">Estado activo</b>
                <span className="block text-xs text-muted">
                  Los estados inactivos permanecen registrados en administración sin mostrarse en el catálogo activo.
                </span>
              </span>
            </label>
          </div>

          <div className="mt-6 flex justify-end gap-2.5 border-t border-line pt-4 max-sm:flex-col-reverse">
            <Button onClick={onClose} disabled={guardando}>
              Cancelar
            </Button>
            <Button type="submit" variant="primary" disabled={guardando} aria-busy={guardando}>
              {guardando ? 'Guardando…' : esEdicion ? 'Guardar cambios' : 'Crear estado'}
            </Button>
          </div>
        </form>
      </div>
    </div>
  )
}
