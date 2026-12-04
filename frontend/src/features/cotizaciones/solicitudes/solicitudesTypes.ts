import type { Cliente } from "../../clientes/clientesTypes";

// Una línea de la solicitud: cuántos equipos de una categoría
export interface LineaSolicitud {
  categoriaId: number;
  categoria: string;
  cantidad: number;
}

// Lo que trae la consulta pública al abrir el formulario.
// Las fechas van como 2026-10-12
export interface ConsultaCliente {
  lineas: LineaSolicitud[];
  desde: string;
  hasta: string;
}

export interface CategoriaPublica {
  id: number;
  nombre: string;
}

export interface CategoriaLibre {
  categoriaId: number;
  categoria: string;
  libres: number;
}

export interface DireccionEntrega {
  calle: string;
  numero: string;
  colonia: string;
  ciudad: string;
  estado: string;
  codigoPostal: string;
}

// Lo que se envía; las fechas con hora van como 2026-10-12T09:00
export interface DatosSolicitud {
  nombre: string;
  apellidoPaterno: string;
  apellidoMaterno: string | null;
  empresa: string;
  telefono: string;
  correo: string;
  direccionEntrega: DireccionEntrega;
  equipos: { categoriaId: number; cantidad: number }[];
  fechaHoraEntrega: string;
  fechaHoraRecoleccion: string;
}

// Equivale a SolicitudResponse (lo que responde el POST público)
export interface Solicitud {
  id: number;
  folio: string;
  estado: string;
  nombre: string;
  apellidoPaterno: string;
  apellidoMaterno: string | null;
  empresa: string;
  telefono: string;
  correo: string;
  direccionEntrega: DireccionEntrega;
  equipos: LineaSolicitud[];
  fechaHoraEntrega: string;
  fechaHoraRecoleccion: string;
}

export type EstadoSolicitud = "NUEVA" | "CONVERTIDA" | "DESCARTADA";

export type MotivoDescarte = "SIN_EQUIPO" | "PRECIO" | "DUPLICADA" | "OTRO";

export interface EquipoSolicitud {
  categoria: string;
  cantidad: number;
}

// Equivale a SolicitudResumenResponse (una fila de la lista); el nombre ya viene completo
export interface SolicitudResumen {
  id: number;
  folio: string;
  nombre: string;
  empresa: string;
  fechaHoraEntrega: string;
  fechaHoraRecoleccion: string;
  equipos: EquipoSolicitud[];
  estado: EstadoSolicitud;
}

// Equivale a SolicitudResponse (el detalle)
export interface SolicitudDetalle {
  id: number;
  folio: string;
  estado: EstadoSolicitud;
  nombre: string;
  apellidoPaterno: string;
  apellidoMaterno: string | null;
  empresa: string;
  telefono: string;
  correo: string;
  direccionEntrega: DireccionEntrega;
  equipos: LineaSolicitud[];
  fechaHoraEntrega: string;
  fechaHoraRecoleccion: string;
  motivoDescarte: MotivoDescarte | null;
  cotizacionId: number | null; // Solo si ya se convirtió
  cotizacionFolio: string | null;
}

// Equivale a ClienteCandidatoResponse: un cliente registrado que se parece y por qué ("correo", "teléfono", "empresa")
export interface ClienteCandidato {
  cliente: Cliente;
  coincidencias: string[];
}

// Lo que se manda al registro de cliente para que abra con estos datos escritos
export interface DatosSolicitudParaCliente {
  id: number;
  folio: string;
  nombre: string;
  apellidoPaterno: string;
  apellidoMaterno: string | null;
  empresa: string;
  telefono: string;
  correo: string;
}