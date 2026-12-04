import { apiFetch } from '../../../lib/api'
import type { GuardarPrioridadPayload, PrioridadAdmin } from './types'

export const fetchPrioridadesAdmin = () => apiFetch<PrioridadAdmin[]>('/api/admin/prioridades')

export const crearPrioridadAdmin = (payload: GuardarPrioridadPayload) =>
  apiFetch<PrioridadAdmin>('/api/admin/prioridades', { method: 'POST', body: payload })

export const actualizarPrioridadAdmin = (id: number, payload: GuardarPrioridadPayload) =>
  apiFetch<PrioridadAdmin>(`/api/admin/prioridades/${id}`, { method: 'PUT', body: payload })

export const cambiarEstadoPrioridadAdmin = (id: number, activo: boolean) =>
  apiFetch<PrioridadAdmin>(`/api/admin/prioridades/${id}/estado`, { method: 'PATCH', body: { activo } })

export const eliminarPrioridadAdmin = (id: number) =>
  apiFetch<void>(`/api/admin/prioridades/${id}`, { method: 'DELETE' })
