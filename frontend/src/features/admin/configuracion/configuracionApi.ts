import { apiFetch } from '../../../lib/api'
import type { ConfiguracionSistema } from './types'

export const fetchConfiguracionAdmin = () =>
  apiFetch<ConfiguracionSistema>('/api/admin/configuracion')

export const actualizarConfiguracionAdmin = (payload: ConfiguracionSistema) =>
  apiFetch<ConfiguracionSistema>('/api/admin/configuracion', { method: 'PUT', body: payload })