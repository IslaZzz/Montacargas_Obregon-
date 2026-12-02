import { getApi } from "../../../services/apiClient";
import type { EstadoMantenimiento } from "../../mantenimientos/mantenimientosTypes";
import type { EstadoConsultaEquipo } from "../estados/estadosTypes";

/** Como se muestra en Equipos, o BAJA si ya no forma parte de la flotilla. */
export type EstadoFicha = EstadoConsultaEquipo | "BAJA";

export interface Especificacion {
  campoId: number;
  nombre: string;
  tipo: string; // ENTERO, DECIMAL, TEXTO…
  unidad: string | null;
  orden: number;
  valor: string;
}

/** Ficha de un equipo (OHU-21). */
export interface FichaEquipo {
  id: number;
  numeroUnidad: string;
  numeroSerie: string;
  anioCompra: number | null;
  categoria: string;
  marca: string;
  modelo: string;
  estado: EstadoFicha;
  etiquetas: string[];
  especificaciones: Especificacion[];
  rentaActual: {
    id: number;
    folio: string;
    cliente: string;
    fechaInicio: string;
    fechaFin: string;
  } | null;
}

export type ResultadoRevision = "SIN_NOVEDAD" | "CON_OBSERVACIONES" | "REQUIERE_MANTENIMIENTO";

export interface EventoRenta {
  rentaId: number;
  folio: string;
  cliente: string;
  fechaInicio: string;
  fechaFin: string;
  estado: "PROGRAMADA" | "EN_CURSO" | "CERRADA";
  salida: ResultadoRevision | null; // null: la revisión no se ha hecho
  devolucion: ResultadoRevision | null;
  entrego: string | null; // null: la entrega no ha terminado
  recibio: string | null;
}

export interface EventoMantenimiento {
  id: number;
  tipo: "PREVENTIVO" | "CORRECTIVO";
  estado: EstadoMantenimiento;
  motivo: string;
  trabajo: string | null;
  mecanico: string | null;
  reportadoPor: string | null;
  revision: "SALIDA" | "ENTRADA" | null; // La revisión que lo pidió y dejó el equipo en mantenimiento
  rentaId: number | null; // La renta de esa revisión
  rentaFolio: string | null;
  terminado: string | null;
}

export interface EventoDano {
  origen: "REVISION" | "COBRO";
  resultado: ResultadoRevision | null; // En una revisión
  titulo: string | null; // En un cobro: su concepto
  detalle: string | null;
  quien: string | null;
  rentaId: number;
  rentaFolio: string;
}

export type TipoEvento = "RENTA" | "MANTENIMIENTO" | "DANO";

export interface Evento {
  tipo: TipoEvento;
  fecha: string;
  renta: EventoRenta | null;
  mantenimiento: EventoMantenimiento | null;
  dano: EventoDano | null;
}

/** Historial de un equipo (OHU-21), del evento más reciente al más antiguo. */
export interface HistorialEquipo {
  id: number;
  numeroUnidad: string;
  equipo: string; // "Caterpillar P3000"
  estado: EstadoFicha;
  rentas: number;
  mantenimientos: number;
  danos: number;
  eventos: Evento[];
}

export const obtenerFichaEquipo = (id: string) => getApi<FichaEquipo>(`/equipos/${encodeURIComponent(id)}/ficha`);

export const obtenerHistorialEquipo = (id: string) =>
  getApi<HistorialEquipo>(`/historial-equipos/${encodeURIComponent(id)}`);
