import type { Rol } from '../../lib/domain'

export type UsuarioActual = {
  id: number
  nombres: string
  correo: string
  rol: Rol
  areaId: number | null
  areaNombre: string | null
}

export type LoginResponse = {
  token: string
  tipo: 'Bearer'
  expiraEn: string
  usuario: UsuarioActual
}

export type MfaChallenge = {
  mfaRequerido: true
  desafio: string
  desafioExpiraEn: string
  correoEnmascarado: string
}

export type LoginResult = LoginResponse | MfaChallenge

export type LoginOutcome =
  | { tipo: 'autenticado'; usuario: UsuarioActual }
  | { tipo: 'mfa'; desafio: MfaChallenge }

export function esDesafioMfa(resultado: LoginResult): resultado is MfaChallenge {
  return 'mfaRequerido' in resultado && resultado.mfaRequerido === true
}
