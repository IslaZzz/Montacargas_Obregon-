import { getApi } from "../../services/apiClient";

/** Panel "Resumen" del historial (OHU-22): equipos del mes. */
export interface ResumenMes {
  mes: string; // "2026-12"
  enRenta: number; // Rentados al menos un día del mes
  disponibles: number; // Operativos que no se rentaron en el mes (sin los que están en mantenimiento)
}

/** Sin mes, el backend usa el mes en curso. */
export const obtenerResumenMes = (mes?: string) =>
  getApi<ResumenMes>(`/historial-rentas/resumen${mes ? `?mes=${encodeURIComponent(mes)}` : ""}`);