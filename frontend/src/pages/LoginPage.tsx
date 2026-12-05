import { useEffect, useRef, useState, type FormEvent } from 'react'
import { useLocation, useNavigate } from 'react-router'
import { Field } from '../components/ui/Field'
import { inputClass } from '../components/ui/inputClass'
import { Icon } from '../components/ui/Icon'
import { LoginVisual } from '../features/auth/components/LoginVisual'
import { homePath } from '../features/auth/homePath'
import type { MfaChallenge } from '../features/auth/types'
import { useAuth } from '../features/auth/useAuth'
import { ApiError } from '../lib/api'

const DOMINIO = /^[^@\s]+@unmsm\.edu\.pe$/i

type Errors = { correo?: string; password?: string }
type Notice = { tone: 'error' | 'info'; text: string }

function validate(correo: string, password: string): Errors {
  const errors: Errors = {}
  if (!correo) errors.correo = 'Ingresa tu correo institucional.'
  else if (!DOMINIO.test(correo)) errors.correo = 'Usa tu correo institucional @unmsm.edu.pe.'
  if (!password) errors.password = 'Ingresa tu contraseña.'
  return errors
}

export function LoginPage() {
  const { login, completarMfa, reenviarMfa, sessionExpired } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const from = (location.state as { from?: string } | null)?.from

  const [correo, setCorreo] = useState('')
  const [password, setPassword] = useState('')
  const [showPassword, setShowPassword] = useState(false)
  const [errors, setErrors] = useState<Errors>({})
  const [submitted, setSubmitted] = useState(false)
  const [loading, setLoading] = useState(false)
  const [notice, setNotice] = useState<Notice | null>(
    sessionExpired ? { tone: 'info', text: 'Tu sesión expiró. Inicia sesión nuevamente.' } : null,
  )
  const [mfa, setMfa] = useState<MfaChallenge | null>(null)
  const [codigo, setCodigo] = useState('')
  const [codigoError, setCodigoError] = useState<string | null>(null)
  const [resendIn, setResendIn] = useState(0)
  const correoRef = useRef<HTMLInputElement>(null)
  const passwordRef = useRef<HTMLInputElement>(null)
  const codigoRef = useRef<HTMLInputElement>(null)

  useEffect(() => {
    if (resendIn <= 0) return
    const timer = window.setTimeout(() => setResendIn((value) => value - 1), 1000)
    return () => window.clearTimeout(timer)
  }, [resendIn])

  const revalidate = (nextCorreo: string, nextPassword: string) => {
    if (submitted) setErrors(validate(nextCorreo.trim(), nextPassword))
  }

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setSubmitted(true)
    setNotice(null)
    const found = validate(correo.trim(), password)
    setErrors(found)
    if (found.correo) return correoRef.current?.focus()
    if (found.password) return passwordRef.current?.focus()

    setLoading(true)
    try {
      const resultado = await login(correo.trim(), password)
      if (resultado.tipo === 'mfa') {
        setMfa(resultado.desafio)
        setCodigo('')
        setCodigoError(null)
        setResendIn(60)
        setLoading(false)
        window.setTimeout(() => codigoRef.current?.focus(), 50)
        return
      }
      navigate(from && from !== '/login' ? from : homePath(resultado.usuario.rol), { replace: true })
    } catch (error) {
      const apiError = error instanceof ApiError ? error : null
      if (apiError?.status === 400 && Object.keys(apiError.fieldErrors).length > 0) {
        setErrors(apiError.fieldErrors)
      } else {
        setNotice({ tone: 'error', text: apiError?.message ?? 'Ocurrió un error inesperado. Inténtalo nuevamente.' })
      }
      setLoading(false)
    }
  }

  const handleMfaSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (!mfa) return
    setNotice(null)
    if (!/^\d{6}$/.test(codigo)) {
      setCodigoError('Ingresa el código de 6 dígitos.')
      return codigoRef.current?.focus()
    }
    setCodigoError(null)
    setLoading(true)
    try {
      const usuario = await completarMfa(mfa.desafio, codigo)
      navigate(from && from !== '/login' ? from : homePath(usuario.rol), { replace: true })
    } catch (error) {
      const apiError = error instanceof ApiError ? error : null
      setCodigoError(apiError?.message ?? 'No pudimos verificar el código. Inténtalo nuevamente.')
      setLoading(false)
    }
  }

  const handleResend = async () => {
    if (!mfa || resendIn > 0) return
    setNotice(null)
    setCodigoError(null)
    try {
      const nuevo = await reenviarMfa(mfa.desafio)
      setMfa(nuevo)
      setCodigo('')
      setResendIn(60)
      setNotice({ tone: 'info', text: `Enviamos un nuevo código a ${nuevo.correoEnmascarado}.` })
    } catch (error) {
      const apiError = error instanceof ApiError ? error : null
      setNotice({ tone: 'error', text: apiError?.message ?? 'No pudimos reenviar el código.' })
    }
  }

  const volverACredenciales = () => {
    setMfa(null)
    setCodigo('')
    setCodigoError(null)
    setNotice(null)
    setPassword('')
  }

  return (
    <section className="grid min-h-dvh grid-cols-1 bg-canvas min-[701px]:grid-cols-[42%_58%] min-[901px]:grid-cols-[minmax(420px,48%)_1fr]">
      <LoginVisual />

      <div className="grid min-h-dvh place-items-center px-5 py-7 min-[701px]:px-[42px] min-[701px]:py-10 min-[901px]:px-16 min-[901px]:py-11">
        <div className="w-full max-w-[390px]">
          <div className="mb-6 flex items-center gap-2.5 min-[701px]:hidden">
            <img src="/escudo-unmsm.png" alt="Escudo UNMSM" className="size-11 rounded-full object-cover" />
            <div>
              <b className="block font-serif text-lg">San Marcos</b>
              <span className="mt-[3px] block text-[10px] tracking-[.14em] text-primary uppercase">Servicios</span>
            </div>
          </div>

          <h1 className="mb-1.5 text-[31px] leading-tight font-bold min-[701px]:text-[34px]">
            {mfa ? 'Verifica tu identidad' : 'Bienvenido'}
          </h1>
          <p className="mb-6 text-muted min-[701px]:mb-[26px]">
            {mfa
              ? `Enviamos un código de 6 dígitos a ${mfa.correoEnmascarado}.`
              : 'Ingresa con tu cuenta institucional.'}
          </p>

          {notice && (
            <div
              role="alert"
              className={`mb-4 flex items-start gap-2.5 rounded-md px-3 py-2.5 text-[13px] font-medium ${
                notice.tone === 'error' ? 'bg-bad-soft text-bad' : 'bg-subtle-soft text-subtle'
              }`}
            >
              <Icon name="alert" className="mt-px size-[18px]" />
              <span>{notice.text}</span>
            </div>
          )}

          {mfa ? (
            <form noValidate onSubmit={handleMfaSubmit}>
              <Field id="login-codigo" label="Código de verificación" error={codigoError ?? undefined} className="mt-[18px]">
                <div className="relative">
                  <Icon name="lock" className="pointer-events-none absolute top-[11px] left-3 size-[18px] text-muted" />
                  <input
                    ref={codigoRef}
                    id="login-codigo"
                    type="text"
                    inputMode="numeric"
                    autoComplete="one-time-code"
                    maxLength={6}
                    placeholder="000000"
                    value={codigo}
                    onChange={(e) => setCodigo(e.target.value.replace(/\D/g, '').slice(0, 6))}
                    aria-invalid={!!codigoError}
                    aria-describedby={codigoError ? 'login-codigo-error' : undefined}
                    className={`${inputClass(!!codigoError)} pl-[38px] tracking-[.35em]`}
                  />
                </div>
              </Field>

              <div className="mt-3 mb-[22px] flex items-center text-[13px]">
                <button
                  type="button"
                  onClick={handleResend}
                  disabled={resendIn > 0}
                  className="ml-auto text-right font-semibold text-primary-hover hover:underline disabled:cursor-not-allowed disabled:text-muted disabled:no-underline max-sm:min-h-11"
                >
                  {resendIn > 0 ? `Reenviar código en ${resendIn}s` : 'Reenviar código'}
                </button>
              </div>

              <button
                type="submit"
                disabled={loading}
                aria-busy={loading}
                className="inline-flex h-[46px] w-full items-center justify-center gap-2 rounded-md border border-primary bg-primary text-sm font-semibold text-white transition-colors hover:border-primary-hover hover:bg-primary-hover disabled:cursor-wait disabled:opacity-80"
              >
                {loading && <span className="size-4 animate-spin rounded-full border-2 border-white/40 border-t-white" />}
                {loading ? 'Verificando…' : 'Verificar código'}
              </button>

              <button
                type="button"
                onClick={volverACredenciales}
                className="mt-4 w-full text-center text-[13px] font-semibold text-muted hover:text-ink"
              >
                Usar otra cuenta
              </button>
            </form>
          ) : (
          <form noValidate onSubmit={handleSubmit}>
            <Field id="login-correo" label="Correo institucional" error={errors.correo} className="mt-[18px]">
              <div className="relative">
                <Icon name="mail" className="pointer-events-none absolute top-[11px] left-3 size-[18px] text-muted" />
                <input
                  ref={correoRef}
                  id="login-correo"
                  type="email"
                  autoComplete="username"
                  inputMode="email"
                  placeholder="nombre@unmsm.edu.pe"
                  value={correo}
                  onChange={(e) => {
                    setCorreo(e.target.value)
                    revalidate(e.target.value, password)
                  }}
                  aria-invalid={!!errors.correo}
                  aria-describedby={errors.correo ? 'login-correo-error' : undefined}
                  className={`${inputClass(!!errors.correo)} pl-[38px]`}
                />
              </div>
            </Field>

            <Field id="login-password" label="Contraseña" error={errors.password} className="mt-[18px]">
              <div className="relative">
                <Icon name="lock" className="pointer-events-none absolute top-[11px] left-3 size-[18px] text-muted" />
                <input
                  ref={passwordRef}
                  id="login-password"
                  type={showPassword ? 'text' : 'password'}
                  autoComplete="current-password"
                  placeholder="Tu contraseña"
                  value={password}
                  onChange={(e) => {
                    setPassword(e.target.value)
                    revalidate(correo, e.target.value)
                  }}
                  aria-invalid={!!errors.password}
                  aria-describedby={errors.password ? 'login-password-error' : undefined}
                  className={`${inputClass(!!errors.password)} pr-[42px] pl-[38px]`}
                />
                <button
                  type="button"
                  onClick={() => setShowPassword((v) => !v)}
                  aria-label={showPassword ? 'Ocultar contraseña' : 'Mostrar contraseña'}
                  aria-pressed={showPassword}
                  className="absolute top-1 right-1 grid size-8 place-items-center rounded-lg text-muted hover:text-ink max-sm:top-0.5 max-sm:size-10"
                >
                  <Icon name={showPassword ? 'eye-off' : 'eye'} />
                </button>
              </div>
            </Field>

            <div className="mt-4 mb-[22px] flex items-center text-[13px]">
              <button
                type="button"
                onClick={() =>
                  setNotice({
                    tone: 'info',
                    text: 'Para restablecer tu contraseña, comunícate con el administrador del sistema.',
                  })
                }
                className="ml-auto text-right font-semibold text-primary-hover hover:underline max-sm:min-h-11"
              >
                ¿Olvidaste tu contraseña?
              </button>
            </div>

            <button
              type="submit"
              disabled={loading}
              aria-busy={loading}
              className="inline-flex h-[46px] w-full items-center justify-center gap-2 rounded-md border border-primary bg-primary text-sm font-semibold text-white transition-colors hover:border-primary-hover hover:bg-primary-hover disabled:cursor-wait disabled:opacity-80"
            >
              {loading && <span className="size-4 animate-spin rounded-full border-2 border-white/40 border-t-white" />}
              {loading ? 'Iniciando sesión…' : 'Iniciar sesión'}
            </button>
          </form>
          )}
        </div>
      </div>
    </section>
  )
}
