import type { Rol } from '../../../lib/domain'

export type UsuarioAdmin = {
  id: number
  nombres: string
  correo: string
  rolId: number
  rolNombre: Rol
  areaId: number | null
  areaNombre: string | null
  activo: boolean
}

export type RolAdmin = {
  id: number
  nombre: Rol
  usuariosCount: number
}

export type GuardarUsuarioPayload = {
  nombres: string
  correo: string
  password: string | null
  rolId: number
  areaId: number | null
  activo: boolean
}

export type FiltroEstadoUsuario = 'todos' | 'activos' | 'inactivos'