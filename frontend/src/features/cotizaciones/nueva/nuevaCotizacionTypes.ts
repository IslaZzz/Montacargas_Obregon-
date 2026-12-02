import type { DatosDireccionRequest } from "../../../types/comun";
import type { Cliente } from "../../clientes/clientesTypes";
import type { SolicitudDetalle } from "../solicitudes/solicitudesTypes";

export interface EquipoCatalogo {
  id: number;
  numeroUnidad: string;
  numeroSerie: string;
  anioCompra: number | null;
  estado: string;
  etiquetas: { id: number; nombre: string }[];
  modelo: {
    id: number;
    nombre: string;
    marca: string;
    codigo: string;
    tarifaDia: number;
    categoria: string;
  };
}

// Lo que pidió el cliente en la solicitud, solo como referencia para elegir los equipos
export interface PedidoSolicitud {
  folio: string;
  equipos: { categoria: string; cantidad: number }[];
}

export interface BorradorCotizacion {
  cliente: Cliente | null;
  razonSocialId: number | null;
  fechaEntrega: string;
  horaEntrega: string;
  fechaRecoleccion: string;
  horaRecoleccion: string;
  // Dirección de la obra, campo por campo
  calleObra: string;
  numeroObra: string;
  coloniaObra: string;
  ciudadObra: string;
  estadoObra: string;
  codigoPostalObra: string;
  contactoObra: string;
  telefonoContacto: string;
  equipos: EquipoCatalogo[];
  // Solo si la cotización nace de una solicitud; null si se hace directo
  solicitudId: number | null;
  pedido: PedidoSolicitud | null;
}

export type CampoTexto = {
  [K in keyof BorradorCotizacion]: BorradorCotizacion[K] extends string ? K : never;
}[keyof BorradorCotizacion];

export type Errores = Partial<Record<keyof BorradorCotizacion, string>>;

export const borradorVacio: BorradorCotizacion = {
  cliente: null,
  razonSocialId: null,
  fechaEntrega: "",
  horaEntrega: "09:00",
  fechaRecoleccion: "",
  horaRecoleccion: "17:00",
  calleObra: "",
  numeroObra: "",
  coloniaObra: "",
  ciudadObra: "",
  estadoObra: "",
  codigoPostalObra: "",
  contactoObra: "",
  telefonoContacto: "",
  equipos: [],
  solicitudId: null,
  pedido: null,
};

export interface CrearCotizacionRequest {
  clienteId: number;
  razonSocialId: number;
  fechaEntrega: string;
  fechaRecoleccion: string;
  direccionObra: DatosDireccionRequest;
  contactoObra: string;
  telefonoContacto: string;
  equipoIds: number[];
  solicitudId?: number | null; // Al guardar, esa solicitud pasa a «Convertida»
}

// La dirección de la obra como la recibe el backend, sin espacios de más
export const direccionObra = (b: BorradorCotizacion): DatosDireccionRequest => ({
  calle: b.calleObra.trim(),
  numero: b.numeroObra.trim(),
  colonia: b.coloniaObra.trim(),
  ciudad: b.ciudadObra.trim(),
  estado: b.estadoObra.trim(),
  codigoPostal: b.codigoPostalObra,
});

// Los datos de la solicitud, ya cargados en la cotización.
// El contacto de la obra no se carga: la solicitud no lo trae y lo pregunta el auxiliar
export const borradorDesdeSolicitud = (s: SolicitudDetalle): Partial<BorradorCotizacion> => ({
  solicitudId: s.id,
  pedido: { folio: s.folio, equipos: s.equipos.map((e) => ({ categoria: e.categoria, cantidad: e.cantidad })) },
  fechaEntrega: s.fechaHoraEntrega.slice(0, 10),
  horaEntrega: s.fechaHoraEntrega.slice(11, 16),
  fechaRecoleccion: s.fechaHoraRecoleccion.slice(0, 10),
  horaRecoleccion: s.fechaHoraRecoleccion.slice(11, 16),
  calleObra: s.direccionEntrega.calle,
  numeroObra: s.direccionEntrega.numero,
  coloniaObra: s.direccionEntrega.colonia,
  ciudadObra: s.direccionEntrega.ciudad,
  estadoObra: s.direccionEntrega.estado,
  codigoPostalObra: s.direccionEntrega.codigoPostal,
});