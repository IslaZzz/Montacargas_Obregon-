import { postApi } from '../../../services/apiClient'

// Una línea de la solicitud: cuántos equipos de una categoría
export interface LineaSolicitud {
  categoriaId: number
  categoria: string
  cantidad: number
}

// Lo que trae la consulta pública (HU-31) al abrir el formulario.
// Las fechas van como 2026-10-12
export interface ConsultaCliente {
  lineas: LineaSolicitud[]
  desde: string
  hasta: string
}

export interface DireccionEntrega {
  calle: string
  numero: string
  colonia: string
  ciudad: string
  estado: string
  codigoPostal: string
}

// Lo que se envía; las fechas con hora van como 2026-10-12T09:00
export interface DatosSolicitud {
  nombre: string
  empresa: string
  telefono: string
  correo: string
  direccionEntrega: DireccionEntrega
  equipos: { categoriaId: number; cantidad: number }[]
  fechaHoraEntrega: string
  fechaHoraRecoleccion: string
}

// Equivale a SolicitudResponse
export interface Solicitud {
  id: number
  folio: string
  estado: string
  nombre: string
  empresa: string
  telefono: string
  correo: string
  direccionEntrega: DireccionEntrega
  equipos: LineaSolicitud[]
  fechaHoraEntrega: string
  fechaHoraRecoleccion: string
}

export const enviarSolicitud = (datos: DatosSolicitud) =>
  postApi<Solicitud>('/solicitudes', datos)