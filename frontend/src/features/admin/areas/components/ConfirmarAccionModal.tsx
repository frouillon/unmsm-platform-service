import { useEffect, useState } from 'react'
import { Button } from '../../../../components/ui/Button'
import { Icon } from '../../../../components/ui/Icon'
import { ApiError } from '../../../../lib/api'

type ConfirmarAccionModalProps = {
  titulo: string
  descripcion: string
  confirmarTexto: string
  peligroso?: boolean
  onClose: () => void
  onConfirm: () => Promise<void>
}

export function ConfirmarAccionModal({
  titulo,
  descripcion,
  confirmarTexto,
  peligroso = false,
  onClose,
  onConfirm,
}: ConfirmarAccionModalProps) {
  const [ejecutando, setEjecutando] = useState(false)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && !ejecutando) onClose()
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [ejecutando, onClose])

  const handleConfirm = async () => {
    setError(null)
    setEjecutando(true)
    try {
      await onConfirm()
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'No se pudo completar la operación.')
    } finally {
      setEjecutando(false)
    }
  }

  return (
    <div
      className="fixed inset-0 z-50 grid place-items-center bg-ink/45 p-4"
      onClick={() => {
        if (!ejecutando) onClose()
      }}
    >
      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby="confirmar-modal-titulo"
        className="w-full max-w-[460px] rounded-card border border-line bg-surface shadow-xl"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-start justify-between gap-4 border-b border-line px-6 py-4">
          <h2 id="confirmar-modal-titulo" className="text-[20px] leading-snug font-bold">
            {titulo}
          </h2>
          <button
            type="button"
            onClick={onClose}
            disabled={ejecutando}
            aria-label="Cerrar confirmación"
            className="grid size-8 flex-none place-items-center rounded text-muted transition-colors hover:bg-line-soft hover:text-ink disabled:opacity-50"
          >
            <Icon name="x" className="size-[18px]" />
          </button>
        </div>

        <div className="px-6 py-5">
          <p className="text-[13px] leading-relaxed text-ink">{descripcion}</p>

          {error && (
            <div
              role="alert"
              className="mt-4 flex items-start gap-2.5 rounded-md bg-bad-soft px-3 py-2.5 text-[13px] font-medium text-bad"
            >
              <Icon name="alert" className="mt-px size-[18px]" />
              <span>{error}</span>
            </div>
          )}

          <div className="mt-6 flex justify-end gap-2.5 border-t border-line pt-4 max-sm:flex-col-reverse">
            <Button onClick={onClose} disabled={ejecutando}>
              Cancelar
            </Button>
            <Button
              variant={peligroso ? 'primary' : 'secondary'}
              onClick={handleConfirm}
              disabled={ejecutando}
              aria-busy={ejecutando}
              className={peligroso ? 'border-bad bg-bad hover:border-primary-hover hover:bg-primary-hover' : ''}
            >
              {ejecutando ? 'Procesando…' : confirmarTexto}
            </Button>
          </div>
        </div>
      </div>
    </div>
  )
}
