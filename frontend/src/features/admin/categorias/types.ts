export type CategoriaAdmin = {
  id: number
  nombre: string
  descripcion: string | null
  areaId: number
  areaNombre: string
  areaActiva: boolean
  requiereUbicacion: boolean
  activo: boolean
  solicitudesCount: number
}

export type GuardarCategoriaPayload = {
  nombre: string
  descripcion: string | null
  areaId: number
  requiereUbicacion: boolean
  activo?: boolean
}

export type FiltroEstadoCategoria = 'todas' | 'activas' | 'inactivas'
