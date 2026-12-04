export type EstadoAdmin = {
  id: number
  codigo: string
  nombre: string
  descripcion: string | null
  orden: number
  esFinal: boolean
  esSistema: boolean
  activo: boolean
  solicitudesCount: number
  historialCount: number
}

export type GuardarEstadoPayload = {
  codigo: string
  nombre: string
  descripcion: string | null
  orden: number | null
  esFinal: boolean
  activo: boolean
}

export type FiltroEstadoCatalogo = 'todos' | 'activos' | 'inactivos'

export type FiltroTipoEstado = 'todos' | 'sistema' | 'personalizado'
