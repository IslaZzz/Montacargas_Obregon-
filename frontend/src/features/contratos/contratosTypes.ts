import type { Cotizacion, RentaDeCotizacion } from "../cotizaciones/cotizacionesTypes";
import type { EstadoRenta } from "../rentas/detalle/detalleTypes";

// Equivale a EstadoContrato del backend. Contratado llega con el anticipo (HU-24) y Cancelado con HU-26
export type EstadoContrato = "APARTADO" | "APARTADO_VENCIDO" | "CONTRATADO" | "CANCELADO";

// Equivale a TipoPago del backend
export type TipoPago = "ANTICIPO" | "PAGO";

// Equivale a PagoResponse: un renglón del bloque «Pagos»
export interface Pago {
  id: number;
  fecha: string; // "2026-10-10"
  monto: number;
  tipo: TipoPago;
  nota: string | null;
}

// Equivale a RegistrarPagoRequest
export interface RegistrarPago {
  monto: number;
  fecha: string; // "2026-10-10"
  tipo: TipoPago;
  nota: string;
}

// Equivale a ContratoResponse (el detalle). Cliente, equipos, fechas, lugar y precio vienen en la cotización
export interface Contrato {
  id: number;
  folio: string;
  estado: EstadoContrato;
  fechaGeneracion: string;
  fechaLimiteAnticipo: string; // "2026-10-12": último día para pagar; si no se paga, vence al terminar ese día
  anticipo: number; // 30% del total con IVA
  total: number; // Total con IVA
  pagado: number;
  pendiente: number;
  pagos: Pago[];
  renta: RentaDeCotizacion | null; // Nace al cubrir el anticipo (HU-24)
  cotizacion: Cotizacion;
  // Cancelación (HU-26). Los días y si se devuelve el anticipo son a hoy; en un Cancelado, a la fecha en que se canceló
  puedeCancelarse: boolean;
  diasAnticipacion: number;
  devuelveAnticipo: boolean;
  motivoCancelacion: string | null;
  fechaCancelacion: string | null;
}

// Equivale a ContratoResumenResponse: una fila de «Contratos y rentas» (HU-34)
export interface ContratoResumen {
  id: number;
  folio: string;
  cliente: string; // Nombre completo
  empresa: string | null;
  fechaEntrega: string;
  total: number; // Total con IVA
  estado: EstadoContrato;
  rentaEstado: EstadoRenta | null; // null mientras no tiene renta
}
