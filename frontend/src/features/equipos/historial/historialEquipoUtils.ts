import type { ChipStatus } from "../../../components/chips";
import { aFecha } from "../../../utils/formato";
import type { Evento, ResultadoRevision, TipoEvento } from "./historialEquipoApi";

const MESES = ["ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic"];

/** "2026-09-02T16:15:00" → "2 sep 2026, 4:15 p. m." */
export function fechaEvento(texto: string): string {
  const f = aFecha(texto);
  const horas = f.getHours();
  const minutos = String(f.getMinutes()).padStart(2, "0");
  return `${f.getDate()} ${MESES[f.getMonth()]} ${f.getFullYear()}, ${horas % 12 || 12}:${minutos} ${horas < 12 ? "a. m." : "p. m."}`;
}

/** "2026-09-23", "2026-10-09" → "23 sep – 9 oct 2026"; si cambian de año, los dos lo llevan. */
export function periodoCorto(inicio: string, fin: string): string {
  const a = aFecha(inicio);
  const b = aFecha(fin);
  const dia = (f: Date) => `${f.getDate()} ${MESES[f.getMonth()]}`;
  const desde = a.getFullYear() === b.getFullYear() ? dia(a) : `${dia(a)} ${a.getFullYear()}`;
  return `${desde} – ${dia(b)} ${b.getFullYear()}`;
}

/** "2026-10-09" → "9 oct" */
export function diaCorto(texto: string): string {
  const f = aFecha(texto);
  return `${f.getDate()} ${MESES[f.getMonth()]}`;
}

// Pestañas del historial, en orden
export type Filtro = "all" | TipoEvento;

export const NOMBRE_TIPO: Record<TipoEvento, string> = {
  RENTA: "Rentas",
  MANTENIMIENTO: "Mantenimientos",
  DANO: "Daños",
};

// Mensaje cuando el filtro no tiene eventos, con la concordancia de cada tipo (BUG-15)
export const SIN_EVENTOS: Record<TipoEvento, string> = {
  RENTA: "Este equipo no tiene rentas registradas.",
  MANTENIMIENTO: "Este equipo no tiene mantenimientos registrados.",
  DANO: "Este equipo no tiene daños registrados.",
};

// Etiqueta de cada tarjeta y clase de su color
export const ETIQUETA_TIPO: Record<TipoEvento, string> = {
  RENTA: "Renta",
  MANTENIMIENTO: "Mantenimiento",
  DANO: "Daño",
};

export const CLASE_TIPO: Record<TipoEvento, string> = {
  RENTA: "evento-renta",
  MANTENIMIENTO: "evento-mantenimiento",
  DANO: "evento-dano",
};

export const filtrarEventos = (eventos: Evento[], filtro: Filtro) =>
  filtro === "all" ? eventos : eventos.filter((e) => e.tipo === filtro);

// Resultado de una revisión: texto y chip (mismos colores que en Revisiones)
export const NOMBRE_RESULTADO: Record<ResultadoRevision, string> = {
  SIN_NOVEDAD: "Sin novedad",
  CON_OBSERVACIONES: "Con observaciones",
  REQUIERE_MANTENIMIENTO: "Requiere mantenimiento",
};

export const CHIP_RESULTADO: Record<ResultadoRevision, ChipStatus> = {
  SIN_NOVEDAD: "sin-novedad",
  CON_OBSERVACIONES: "con-observaciones",
  REQUIERE_MANTENIMIENTO: "requiere-mantenimiento",
};

// Cuántos eventos se muestran al inicio y cuántos más con "Ver eventos más antiguos"
export const EVENTOS_POR_PAGINA = 10;