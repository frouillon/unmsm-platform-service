import { apiFetch } from '../../../lib/api'
import type { GuardarUsuarioPayload, RolAdmin, UsuarioAdmin } from './types'

export const fetchUsuariosAdmin = () => apiFetch<UsuarioAdmin[]>('/api/admin/usuarios')

export const fetchRolesAdmin = () => apiFetch<RolAdmin[]>('/api/admin/roles')

export const crearUsuarioAdmin = (payload: GuardarUsuarioPayload) =>
  apiFetch<UsuarioAdmin>('/api/admin/usuarios', { method: 'POST', body: payload })

export const actualizarUsuarioAdmin = (id: number, payload: GuardarUsuarioPayload) =>
  apiFetch<UsuarioAdmin>(`/api/admin/usuarios/${id}`, { method: 'PUT', body: payload })

export const cambiarEstadoUsuarioAdmin = (id: number, activo: boolean) =>
  apiFetch<UsuarioAdmin>(`/api/admin/usuarios/${id}/estado`, { method: 'PATCH', body: { activo } })