import { apiFetch } from '../../lib/api'
import type { LoginResult, LoginResponse, MfaChallenge, UsuarioActual } from './types'

export function login(correo: string, password: string): Promise<LoginResult> {
  return apiFetch<LoginResult>('/api/auth/login', { method: 'POST', body: { correo, password } })
}

export function verificarMfa(desafio: string, codigo: string): Promise<LoginResponse> {
  return apiFetch<LoginResponse>('/api/auth/mfa/verificar', { method: 'POST', body: { desafio, codigo } })
}

export function reenviarMfa(desafio: string): Promise<MfaChallenge> {
  return apiFetch<MfaChallenge>('/api/auth/mfa/reenviar', { method: 'POST', body: { desafio } })
}

export function fetchUsuarioActual(): Promise<UsuarioActual> {
  return apiFetch<UsuarioActual>('/api/auth/me')
}
