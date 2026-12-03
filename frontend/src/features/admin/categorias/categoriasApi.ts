import { apiFetch } from '../../../lib/api'
import type { CategoriaAdmin, GuardarCategoriaPayload } from './types'

export const fetchCategoriasAdmin = () => apiFetch<CategoriaAdmin[]>('/api/admin/categorias')

export const crearCategoriaAdmin = (payload: GuardarCategoriaPayload) =>
  apiFetch<CategoriaAdmin>('/api/admin/categorias', { method: 'POST', body: payload })

export const actualizarCategoriaAdmin = (id: number, payload: GuardarCategoriaPayload) =>
  apiFetch<CategoriaAdmin>(`/api/admin/categorias/${id}`, { method: 'PUT', body: payload })

export const cambiarEstadoCategoriaAdmin = (id: number, activo: boolean) =>
  apiFetch<CategoriaAdmin>(`/api/admin/categorias/${id}/estado`, { method: 'PATCH', body: { activo } })

export const eliminarCategoriaAdmin = (id: number) =>
  apiFetch<void>(`/api/admin/categorias/${id}`, { method: 'DELETE' })
