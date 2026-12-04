export type AreaAdmin = {
  id: number
  nombre: string
  descripcion: string | null
  activo: boolean
  categoriasCount: number
  usuariosCount: number
  solicitudesCount: number
}

export type GuardarAreaPayload = {
  nombre: string
  descripcion: string | null
  activo?: boolean
}

export type FiltroEstadoArea = 'todas' | 'activas' | 'inactivas'
