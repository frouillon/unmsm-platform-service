import { apiFetch } from '../../../lib/api'
import type { EstadoAdmin, GuardarEstadoPayload } from './types'

export const fetchEstadosAdmin = () => apiFetch<EstadoAdmin[]>('/api/admin/estados')

export const crearEstadoAdmin = (payload: GuardarEstadoPayload) =>
  apiFetch<EstadoAdmin>('/api/admin/estados', { method: 'POST', body: payload })

export const actualizarEstadoAdmin = (id: number, payload: GuardarEstadoPayload) =>
  apiFetch<EstadoAdmin>(`/api/admin/estados/${id}`, { method: 'PUT', body: payload })

export const cambiarEstadoCatalogoAdmin = (id: number, activo: boolean) =>
  apiFetch<EstadoAdmin>(`/api/admin/estados/${id}/estado`, { method: 'PATCH', body: { activo } })

export const eliminarEstadoAdmin = (id: number) =>
  apiFetch<void>(`/api/admin/estados/${id}`, { method: 'DELETE' })
