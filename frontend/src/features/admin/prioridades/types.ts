export type PrioridadAdmin = {
  id: number
  nombre: string
  slaDias: number
  diasHabiles: boolean
  orden: number | null
  activo: boolean
  solicitudesCount: number
}

export type GuardarPrioridadPayload = {
  nombre: string
  slaDias: number
  diasHabiles: boolean
  orden?: number | null
  activo?: boolean
}

export type FiltroEstadoPrioridad = 'todas' | 'activas' | 'inactivas'
