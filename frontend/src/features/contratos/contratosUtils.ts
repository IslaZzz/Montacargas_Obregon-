import type { ChipStatus } from "../../components/chips";
import { textoDias } from "../cotizaciones/cotizacionesUtils";
import type { EstadoContrato, TipoPago } from "./contratosTypes";

// Texto y chip de cada estado del contrato
export const ESTADOS_CONTRATO: Record<
  EstadoContrato,
  { etiqueta: string; chip: ChipStatus }
> = {
  APARTADO: { etiqueta: "Apartado", chip: "apartado" },
  APARTADO_VENCIDO: { etiqueta: "Apartado vencido", chip: "apartado-vencido" },
  CONTRATADO: { etiqueta: "Contratado", chip: "contratado" },
  CANCELADO: { etiqueta: "Cancelado", chip: "cancelado" },
};

// Opciones de «Tipo» en el diálogo y en la tabla de pagos (HU-24)
export const TIPOS_PAGO: Record<TipoPago, string> = {
  ANTICIPO: "Anticipo",
  PAGO: "Pago",
};

// "2026-10-10" de hoy en la hora del equipo, para el valor por defecto de «Fecha»
export function hoyISO() {
  const hoy = new Date();
  const mes = String(hoy.getMonth() + 1).padStart(2, "0");
  const dia = String(hoy.getDate()).padStart(2, "0");
  return `${hoy.getFullYear()}-${mes}-${dia}`;
}

// "Con 5 días de anticipación: Se devuelve el anticipo completo" (HU-26)
export const textoAnticipacion = (dias: number, devuelveAnticipo: boolean) =>
  `Con ${textoDias(dias)} de anticipación: ${
    devuelveAnticipo
      ? "Se devuelve el anticipo completo"
      : "Se pierde el anticipo (penalización)"
  }`;

// Lo que dice el PDF del contrato después del anticipo (ContratoPdfService)
export const TITULO_POLITICA = "POLÍTICA DE CANCELACIÓN Y PENALIZACIONES";
export const POLITICA = [
  "Cancelación con 3 días o más antes de la entrega: se devuelve el anticipo completo.",
  "Cancelación con menos de 3 días: se pierde el anticipo como penalización.",
  "Si el anticipo no se paga antes de la fecha límite, el apartado vence y los equipos se liberan.",
  "El cliente firmará una carta responsiva al recibir el equipo.",
];
