import { createContext } from 'react'
import type { LoginOutcome, MfaChallenge, UsuarioActual } from './types'

export type AuthStatus = 'loading' | 'authenticated' | 'anonymous'

export type AuthContextValue = {
  status: AuthStatus
  usuario: UsuarioActual | null
  sessionExpired: boolean
  login: (correo: string, password: string) => Promise<LoginOutcome>
  completarMfa: (desafio: string, codigo: string) => Promise<UsuarioActual>
  reenviarMfa: (desafio: string) => Promise<MfaChallenge>
  logout: () => void
}

export const AuthContext = createContext<AuthContextValue | null>(null)
