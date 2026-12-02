import type { EstadoRenta } from "../rentas/detalle/detalleTypes";
import type { RolUsuario } from "../sesion/sesionTypes";

export interface Cobro {
  id: number;
  rentaId: number;
  equipoId: number;
  numeroUnidad: string;
  equipo: string;
  concepto: string;
  monto: number;
  fecha: string;
  registradoPor: string;
  rolRegistradoPor: RolUsuario;
  registradoEn: string;
}

export interface CobrosDeRenta {
  rentaId: number;
  folio: string;
  cliente: string;
  estadoRenta: EstadoRenta;
  cobros: Cobro[];
}

export interface RegistrarCobroPayload {
  equipoId: number;
  concepto: string;
  monto: number;
  fecha: string;
}
