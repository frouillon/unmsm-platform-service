import { useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import { Button } from '../components/ui/Button'
import { Field } from '../components/ui/Field'
import { Icon } from '../components/ui/Icon'
import { inputClass } from '../components/ui/inputClass'
import { LoadError } from '../components/ui/LoadError'
import { PageHeader } from '../components/ui/PageHeader'
import {
  actualizarConfiguracionAdmin,
  fetchConfiguracionAdmin,
} from '../features/admin/configuracion/configuracionApi'
import type { ConfiguracionSistema } from '../features/admin/configuracion/types'
import { ApiError } from '../lib/api'
import { useApi } from '../lib/useApi'

function ConfiguracionForm({
  inicial,
  onGuardado,
  onError,
}: {
  inicial: ConfiguracionSistema
  onGuardado: () => void
  onError: (mensaje: string | null) => void
}) {
  const [slaAlertasHabilitado, setSlaAlertasHabilitado] = useState(inicial.slaAlertasHabilitado)
  const [slaUmbralHoras, setSlaUmbralHoras] = useState(String(inicial.slaUmbralHoras))
  const [slaConsolidadoHabilitado, setSlaConsolidadoHabilitado] = useState(inicial.slaConsolidadoHabilitado)
  const [correoNotificacionesHabilitado, setCorreoNotificacionesHabilitado] = useState(
    inicial.correoNotificacionesHabilitado,
  )
  const [errorUmbral, setErrorUmbral] = useState<string | undefined>()
  const [guardando, setGuardando] = useState(false)

  const handleSubmit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault()
    onError(null)
    setErrorUmbral(undefined)

    const horas = Number(slaUmbralHoras)
    if (!Number.isInteger(horas) || horas < 1 || horas > 168) {
      setErrorUmbral('Ingresa un número entero entre 1 y 168 horas.')
      return
    }

    setGuardando(true)
    try {
      await actualizarConfiguracionAdmin({
        slaAlertasHabilitado,
        slaUmbralHoras: horas,
        slaConsolidadoHabilitado,
        correoNotificacionesHabilitado,
      })
      onGuardado()
    } catch (error) {
      const apiError = error instanceof ApiError ? error : null
      if (apiError?.fieldErrors.slaUmbralHoras) {
        setErrorUmbral(apiError.fieldErrors.slaUmbralHoras)
      } else {
        onError(apiError?.message ?? 'No se pudo guardar la configuración.')
      }
    } finally {
      setGuardando(false)
    }
  }

  return (
    <form noValidate onSubmit={handleSubmit} aria-busy={guardando} className="grid gap-5">
      <label className="flex items-start gap-3 rounded border border-line bg-field px-4 py-3 text-[13px]">
        <input
          type="checkbox"
          checked={slaAlertasHabilitado}
          onChange={(e) => setSlaAlertasHabilitado(e.target.checked)}
          className="mt-0.5 size-4 accent-primary"
        />
        <span>
          <b className="font-semibold">Alertas automáticas de vencimiento SLA</b>
          <span className="block text-xs text-muted">
            Emite avisos a supervisores cuando una solicitud está por vencer o ya venció su plazo.
          </span>
        </span>
      </label>

      <Field
        id="config-umbral"
        label="Umbral de alerta previa (horas)"
        required
        error={errorUmbral}
        hint="Horas antes del vencimiento para marcar una solicitud como «en riesgo» (entre 1 y 168)."
      >
        <input
          id="config-umbral"
          type="number"
          min={1}
          max={168}
          step={1}
          value={slaUmbralHoras}
          onChange={(e) => {
            setSlaUmbralHoras(e.target.value)
            setErrorUmbral(undefined)
          }}
          className={`${inputClass(!!errorUmbral)} max-w-[180px]`}
        />
      </Field>

      <label className="flex items-start gap-3 rounded border border-line bg-field px-4 py-3 text-[13px]">
        <input
          type="checkbox"
          checked={slaConsolidadoHabilitado}
          onChange={(e) => setSlaConsolidadoHabilitado(e.target.checked)}
          className="mt-0.5 size-4 accent-primary"
        />
        <span>
          <b className="font-semibold">Resumen consolidado diario a supervisores</b>
          <span className="block text-xs text-muted">
            Envía un resumen matutino por área con solicitudes abiertas, por vencer y vencidas.
          </span>
        </span>
      </label>

      <label className="flex items-start gap-3 rounded border border-line bg-field px-4 py-3 text-[13px]">
        <input
          type="checkbox"
          checked={correoNotificacionesHabilitado}
          onChange={(e) => setCorreoNotificacionesHabilitado(e.target.checked)}
          className="mt-0.5 size-4 accent-primary"
        />
        <span>
          <b className="font-semibold">Notificaciones por correo electrónico (SMTP)</b>
          <span className="block text-xs text-muted">
            Habilita el envío de correos institucionales al asignar o cambiar el estado de una solicitud.
          </span>
        </span>
      </label>

      <div className="flex justify-end border-t border-line pt-4">
        <Button type="submit" variant="primary" disabled={guardando} aria-busy={guardando}>
          {guardando ? 'Guardando…' : 'Guardar configuración'}
        </Button>
      </div>
    </form>
  )
}

export function ConfiguracionAdminPage() {
  const configApi = useApi(fetchConfiguracionAdmin, 'admin-configuracion')
  const [avisoError, setAvisoError] = useState<string | null>(null)
  const [mensajeExito, setMensajeExito] = useState<string | null>(null)

  return (
    <div className="max-w-[760px]">
      <PageHeader
        title="Configuración"
        subtitle="Parámetros globales de alertas SLA y notificaciones por correo electrónico."
        actions={
          <Link
            to="/admin/catalogos/prioridades"
            className="inline-flex h-10 items-center gap-2 rounded border border-line bg-surface px-4 text-sm font-semibold text-ink hover:bg-line-soft"
          >
            <Icon name="flag" className="size-4" />
            Plazos SLA por prioridad
          </Link>
        }
      />

      {mensajeExito && (
        <div
          role="status"
          className="mb-4 flex items-center justify-between gap-3 rounded-md border border-ok/30 bg-ok-soft px-4 py-2.5 text-[13px] font-medium text-ok"
        >
          <span className="flex items-center gap-2">
            <Icon name="check" className="size-4" />
            {mensajeExito}
          </span>
          <button type="button" onClick={() => setMensajeExito(null)} aria-label="Ocultar aviso" className="p-1">
            <Icon name="x" className="size-3.5" />
          </button>
        </div>
      )}

      {avisoError && (
        <div
          role="alert"
          className="mb-4 flex items-start gap-2.5 rounded-md bg-bad-soft px-3 py-2.5 text-[13px] font-medium text-bad"
        >
          <Icon name="alert" className="mt-px size-[18px]" />
          <span>{avisoError}</span>
        </div>
      )}

      <div className="rounded-card border border-line bg-surface p-6">
        {configApi.status === 'error' ? (
          <LoadError message={configApi.error.message} onRetry={configApi.reload} />
        ) : configApi.status === 'loading' ? (
          <div aria-label="Cargando configuración" className="grid gap-4">
            {[0, 1, 2].map((i) => (
              <span key={i} className="h-14 animate-pulse rounded bg-line-soft" />
            ))}
          </div>
        ) : (
          <ConfiguracionForm
            key={JSON.stringify(configApi.data)}
            inicial={configApi.data}
            onError={setAvisoError}
            onGuardado={() => {
              setMensajeExito('Configuración guardada correctamente.')
              configApi.reload()
            }}
          />
        )}
      </div>
    </div>
  )
}