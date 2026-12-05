import type { Rol } from '../../../lib/domain'
import type { FiltroEstadoUsuario, UsuarioAdmin } from './types'

const DOMINIO = /^[^@\s]+@unmsm\.edu\.pe$/i

export type FormularioUsuario = {
  nombres: string
  correo: string
  password: string
  rolId: number | null
  rolNombre: Rol | null
  areaId: number | null
}

export type ErroresUsuario = Partial<Record<'nombres' | 'correo' | 'password' | 'rolId' | 'areaId', string>>

export function validarUsuario(datos: FormularioUsuario, esEdicion: boolean): ErroresUsuario {
  const errores: ErroresUsuario = {}
  const nombres = datos.nombres.trim()
  const correo = datos.correo.trim()

  if (!nombres) {
    errores.nombres = 'Escribe los nombres y apellidos.'
  } else if (nombres.length > 150) {
    errores.nombres = 'El nombre admite hasta 150 caracteres.'
  }

  if (!correo) {
    errores.correo = 'Escribe el correo institucional.'
  } else if (!DOMINIO.test(correo)) {
    errores.correo = 'Usa un correo institucional @unmsm.edu.pe.'
  }

  if (!esEdicion && !datos.password) {
    errores.password = 'Escribe una contraseña inicial.'
  } else if (datos.password && datos.password.length < 6) {
    errores.password = 'La contraseña debe tener al menos 6 caracteres.'
  }

  if (datos.rolId == null) {
    errores.rolId = 'Selecciona un rol.'
  }

  const requiereArea = datos.rolNombre === 'TECNICO' || datos.rolNombre === 'SUPERVISOR'
  if (requiereArea && datos.areaId == null) {
    errores.areaId = 'Selecciona un área responsable para este rol.'
  }

  return errores
}

const normalizar = (texto: string) =>
  texto
    .normalize('NFD')
    .replace(/\p{Diacritic}/gu, '')
    .toLowerCase()

export function filtrarUsuarios(
  usuarios: UsuarioAdmin[],
  busqueda: string,
  rolId: number | null,
  estado: FiltroEstadoUsuario,
): UsuarioAdmin[] {
  const termino = normalizar(busqueda.trim())
  return usuarios.filter((u) => {
    if (rolId != null && u.rolId !== rolId) return false
    if (estado === 'activos' && !u.activo) return false
    if (estado === 'inactivos' && u.activo) return false
    if (!termino) return true
    return (
      normalizar(u.nombres).includes(termino) ||
      normalizar(u.correo).includes(termino) ||
      normalizar(u.areaNombre ?? '').includes(termino)
    )
  })
}