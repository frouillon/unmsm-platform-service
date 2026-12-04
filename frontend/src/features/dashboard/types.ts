export type ConteoItem = {
  nombre: string
  cantidad: number
}

export type Dashboard = {
  total: number
  pendientes: number
  enProceso: number
  resueltas: number
  vencidas: number
  porcentajeResolucion: number | null
  porEstado: ConteoItem[]
  porCategoria: ConteoItem[]
  porArea: ConteoItem[]
  porPrioridad: ConteoItem[]
}
