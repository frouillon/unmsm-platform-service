import { apiFetch } from '../../../lib/api'
import type { AreaAdmin, GuardarAreaPayload } from './types'

export const fetchAreasAdmin = () => apiFetch<AreaAdmin[]>('/api/admin/areas')

export const fetchAreaAdmin = (id: number) => apiFetch<AreaAdmin>(`/api/admin/areas/${id}`)

export const crearAreaAdmin = (payload: GuardarAreaPayload) =>
  apiFetch<AreaAdmin>('/api/admin/areas', { method: 'POST', body: payload })

export const actualizarAreaAdmin = (id: number, payload: GuardarAreaPayload) =>
  apiFetch<AreaAdmin>(`/api/admin/areas/${id}`, { method: 'PUT', body: payload })

export const cambiarEstadoAreaAdmin = (id: number, activo: boolean) =>
  apiFetch<AreaAdmin>(`/api/admin/areas/${id}/estado`, { method: 'PATCH', body: { activo } })

export const eliminarAreaAdmin = (id: number) =>
  apiFetch<void>(`/api/admin/areas/${id}`, { method: 'DELETE' })
