import type { DireccionEntrega, LineaSolicitud } from './solicitudesApi'

export const TELEFONO_OFICINA = '(644) 123 4567'
export const TELEFONO_LLAMADA = '6441234567'

// Pantalla de consulta de disponibilidad; cambiar si el equipo usa otra dirección
export const RUTA_CONSULTA = '/consulta'

// 2026-10-12 pasa a una fecha local, sin desfase de zona horaria
const aFecha = (iso: string) => {
  const [anio, mes, dia] = iso.split('-').map(Number)
  return new Date(anio, mes - 1, dia)
}

// Lunes 12/10/2026
export const diaLargo = (iso: string) => {
  const f = aFecha(iso)
  const dia = f.toLocaleDateString('es-MX', { weekday: 'long' })
  const numeros = f.toLocaleDateString('es-MX', { day: '2-digit', month: '2-digit', year: 'numeric' })
  return `${dia.charAt(0).toUpperCase()}${dia.slice(1)} ${numeros}`
}

// Montacargas × 2
export const textoLinea = (l: LineaSolicitud) => `${l.categoria} × ${l.cantidad}`

// Calle 5, Centro, Guasave, Sinaloa, C.P. 81000
export const textoDireccion = (d: DireccionEntrega) =>
  `${d.calle} ${d.numero}, ${d.colonia}, ${d.ciudad}, ${d.estado}, C.P. ${d.codigoPostal}`

// 6872104455 pasa a «687 210 4455»
export const telefonoConEspacios = (telefono: string) =>
  telefono.replace(/(\d{3})(\d{3})(\d{4})/, '$1 $2 $3')

// Datos de contacto y dirección que se recuerdan en el navegador del cliente
const CLAVE_DATOS = 'solicitud.datos'

const CAMPOS_CONTACTO = [
  'nombre', 'empresa', 'telefono', 'correo',
  'calle', 'numero', 'codigoPostal', 'colonia', 'ciudad', 'estado',
] as const

export type DatosContacto = Record<(typeof CAMPOS_CONTACTO)[number], string>

export const DATOS_CONTACTO_VACIOS: DatosContacto = {
  nombre: '', empresa: '', telefono: '', correo: '',
  calle: '', numero: '', codigoPostal: '', colonia: '', ciudad: '', estado: '',
}

// Lee lo guardado; si no hay nada o el navegador no deja, regresa todo vacío
export const leerDatosGuardados = (): DatosContacto => {
  try {
    const guardado = JSON.parse(localStorage.getItem(CLAVE_DATOS) ?? '{}')
    const datos = { ...DATOS_CONTACTO_VACIOS }
    for (const campo of CAMPOS_CONTACTO) {
      if (typeof guardado[campo] === 'string') datos[campo] = guardado[campo]
    }
    return datos
  } catch {
    return { ...DATOS_CONTACTO_VACIOS }
  }
}

export const guardarDatos = (datos: DatosContacto) => {
  try {
    localStorage.setItem(CLAVE_DATOS, JSON.stringify(datos))
  } catch {
    // Sin almacenamiento disponible: la solicitud se envía igual
  }
}

export const borrarDatosGuardados = () => {
  try {
    localStorage.removeItem(CLAVE_DATOS)
  } catch {
    // Nada que borrar
  }
}