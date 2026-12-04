import { useEffect, useMemo, useState, type FormEvent } from 'react'
import { Button } from '../../../../components/ui/Button'
import { Field } from '../../../../components/ui/Field'
import { Icon } from '../../../../components/ui/Icon'
import { inputClass } from '../../../../components/ui/inputClass'
import { ApiError } from '../../../../lib/api'
import type { AreaAdmin } from '../../areas/types'
import type { CategoriaAdmin, GuardarCategoriaPayload } from '../types'
import { LIMITES_CATEGORIA, validarCategoria, type ErroresCategoria } from '../validacion'

type CategoriaFormModalProps = {
  categoria: CategoriaAdmin | null
  areas: AreaAdmin[]
  onClose: () => void
  onSave: (payload: GuardarCategoriaPayload) => Promise<void>
}

export function CategoriaFormModal({ categoria, areas, onClose, onSave }: CategoriaFormModalProps) {
  const esEdicion = categoria !== null
  const areasActivas = useMemo(() => areas.filter((a) => a.activo), [areas])
  const areasActivasIds = useMemo(() => new Set(areasActivas.map((a) => a.id)), [areasActivas])

  const [nombre, setNombre] = useState(categoria?.nombre ?? '')
  const [descripcion, setDescripcion] = useState(categoria?.descripcion ?? '')
  const [areaId, setAreaId] = useState<number | null>(categoria?.areaId ?? null)
  const [requiereUbicacion, setRequiereUbicacion] = useState(categoria?.requiereUbicacion ?? false)
  const [activo, setActivo] = useState(categoria?.activo ?? true)
  const [errores, setErrores] = useState<ErroresCategoria>({})
  const [enviado, setEnviado] = useState(false)
  const [guardando, setGuardando] = useState(false)
  const [aviso, setAviso] = useState<string | null>(null)

  const areaActualInactiva = esEdicion && categoria != null && !areasActivasIds.has(categoria.areaId)

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && !guardando) onClose()
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [guardando, onClose])

  const actualizarNombre = (valor: string) => {
    setNombre(valor)
    if (enviado) setErrores(validarCategoria({ nombre: valor, descripcion, areaId }, areasActivasIds))
    setAviso(null)
  }

  const actualizarDescripcion = (valor: string) => {
    setDescripcion(valor)
    if (enviado) setErrores(validarCategoria({ nombre, descripcion: valor, areaId }, areasActivasIds))
    setAviso(null)
  }

  const actualizarArea = (valor: string) => {
    const siguienteId = valor ? Number(valor) : null
    setAreaId(siguienteId)
    if (enviado) setErrores(validarCategoria({ nombre, descripcion, areaId: siguienteId }, areasActivasIds))
    setAviso(null)
  }

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setEnviado(true)
    setAviso(null)

    const encontrados = validarCategoria({ nombre, descripcion, areaId }, areasActivasIds)
    setErrores(encontrados)
    if (Object.keys(encontrados).length > 0) {
      const primerCampo = encontrados.nombre
        ? 'categoria-nombre'
        : encontrados.descripcion
          ? 'categoria-descripcion'
          : 'categoria-area'
      document.getElementById(primerCampo)?.focus()
      return
    }

    if (areaId == null) return

    setGuardando(true)
    try {
      const descLimpia = descripcion.trim()
      await onSave({
        nombre: nombre.trim(),
        descripcion: descLimpia ? descLimpia : null,
        areaId,
        requiereUbicacion,
        activo,
      })
    } catch (error) {
      const apiError = error instanceof ApiError ? error : null
      if (apiError && Object.keys(apiError.fieldErrors).length > 0) {
        setErrores({
          nombre: apiError.fieldErrors.nombre,
          descripcion: apiError.fieldErrors.descripcion,
          areaId: apiError.fieldErrors.areaId,
        })
        if (!apiError.fieldErrors.nombre && !apiError.fieldErrors.descripcion && !apiError.fieldErrors.areaId) {
          setAviso(apiError.message)
        }
      } else {
        setAviso(apiError?.message ?? 'No se pudo guardar la categoría. Inténtalo nuevamente.')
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
        aria-labelledby="categoria-modal-titulo"
        className="w-full max-w-[540px] rounded-card border border-line bg-surface shadow-xl"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-start justify-between gap-4 border-b border-line px-6 py-4">
          <div>
            <h2 id="categoria-modal-titulo" className="text-[22px] leading-snug font-bold">
              {esEdicion ? 'Editar categoría' : 'Nueva categoría'}
            </h2>
            <p className="mt-0.5 text-[13px] text-muted">
              {esEdicion
                ? 'Actualiza los datos y el área responsable de la categoría.'
                : 'Registra una categoría de servicio vinculada a un área responsable activa.'}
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
              id="categoria-nombre"
              label="Nombre"
              required
              error={errores.nombre}
              hint={`${nombre.trim().length}/${LIMITES_CATEGORIA.nombreMax} caracteres`}
            >
              <input
                id="categoria-nombre"
                type="text"
                value={nombre}
                maxLength={LIMITES_CATEGORIA.nombreMax}
                autoFocus
                onChange={(e) => actualizarNombre(e.target.value)}
                placeholder="Ej. Conectividad y redes"
                aria-invalid={!!errores.nombre}
                aria-describedby={errores.nombre ? 'categoria-nombre-error categoria-nombre-hint' : 'categoria-nombre-hint'}
                className={inputClass(!!errores.nombre)}
              />
            </Field>

            <Field
              id="categoria-descripcion"
              label="Descripción"
              optional
              error={errores.descripcion}
              hint={`${descripcion.trim().length}/${LIMITES_CATEGORIA.descripcionMax} caracteres`}
            >
              <textarea
                id="categoria-descripcion"
                value={descripcion}
                maxLength={LIMITES_CATEGORIA.descripcionMax}
                rows={3}
                onChange={(e) => actualizarDescripcion(e.target.value)}
                placeholder="Describe brevemente qué tipo de incidencias o trámites cubre esta categoría."
                aria-invalid={!!errores.descripcion}
                aria-describedby={
                  errores.descripcion
                    ? 'categoria-descripcion-error categoria-descripcion-hint'
                    : 'categoria-descripcion-hint'
                }
                className={`${inputClass(!!errores.descripcion)} h-auto min-h-24 resize-y py-2.5`}
              />
            </Field>

            <Field
              id="categoria-area"
              label="Área responsable"
              required
              error={errores.areaId}
              hint={
                areasActivas.length === 0
                  ? 'No hay áreas activas disponibles. Activa o crea un área primero.'
                  : areaActualInactiva
                    ? 'El área actual está inactiva; selecciona un área activa para guardar cambios.'
                    : 'Solo se permiten áreas responsables activas.'
              }
            >
              <select
                id="categoria-area"
                value={areaId ?? ''}
                onChange={(e) => actualizarArea(e.target.value)}
                aria-invalid={!!errores.areaId}
                aria-describedby={errores.areaId ? 'categoria-area-error categoria-area-hint' : 'categoria-area-hint'}
                className={`${inputClass(!!errores.areaId)} ${areaId == null ? 'text-muted' : ''}`}
              >
                <option value="">Selecciona un área responsable</option>
                {areaActualInactiva && categoria && (
                  <option value={categoria.areaId} disabled>
                    {categoria.areaNombre} (inactiva)
                  </option>
                )}
                {areasActivas.map((area) => (
                  <option key={area.id} value={area.id} className="text-ink">
                    {area.nombre}
                  </option>
                ))}
              </select>
            </Field>

            <label className="flex items-start gap-2.5 rounded border border-line bg-field px-3.5 py-2.5 text-[13px]">
              <input
                id="categoria-ubicacion"
                type="checkbox"
                checked={requiereUbicacion}
                onChange={(e) => setRequiereUbicacion(e.target.checked)}
                className="mt-0.5 size-4 accent-primary"
              />
              <span>
                <b className="font-semibold">Requiere ubicación (pabellón, nivel y ambiente)</b>
                <span className="block text-xs text-muted">
                  Al activar esta opción, el estudiante deberá especificar pabellón, piso/nivel y ambiente al registrar una solicitud.
                </span>
              </span>
            </label>

            <label className="flex items-start gap-2.5 rounded border border-line bg-field px-3.5 py-2.5 text-[13px]">
              <input
                id="categoria-activo"
                type="checkbox"
                checked={activo}
                onChange={(e) => setActivo(e.target.checked)}
                className="mt-0.5 size-4 accent-primary"
              />
              <span>
                <b className="font-semibold">Categoría activa</b>
                <span className="block text-xs text-muted">
                  Las categorías inactivas no aparecen en el formulario de Nueva Solicitud, pero conservan su historial.
                </span>
              </span>
            </label>
          </div>

          <div className="mt-6 flex justify-end gap-2.5 border-t border-line pt-4 max-sm:flex-col-reverse">
            <Button onClick={onClose} disabled={guardando}>
              Cancelar
            </Button>
            <Button type="submit" variant="primary" disabled={guardando} aria-busy={guardando}>
              {guardando ? 'Guardando…' : esEdicion ? 'Guardar cambios' : 'Crear categoría'}
            </Button>
          </div>
        </form>
      </div>
    </div>
  )
}
