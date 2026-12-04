// Reportes de operación y ocupación (OHU-23)

export type TipoReporte = "rentas" | "equipos";

/** Atajos del filtro "Filtrar por" (Figma: Este mes, Bimestral y el año). */
export type Atajo = "mes" | "bimestre" | "anio";

export interface Rango {
  desde: string; // "2026-10-01"
  hasta: string;
}

export const TITULO_REPORTE: Record<TipoReporte, string> = {
  rentas: "Generar reporte de rentas",
  equipos: "Generar reporte de equipos",
};

const iso = (fecha: Date) =>
  `${fecha.getFullYear()}-${String(fecha.getMonth() + 1).padStart(2, "0")}-${String(fecha.getDate()).padStart(2, "0")}`;

/** Rango de un atajo: el mes en curso, este mes y el anterior, o todo el año en curso. */
export function rangoDeAtajo(atajo: Atajo, hoy: Date): Rango {
  const anio = hoy.getFullYear();
  const mes = hoy.getMonth();
  const finDeMes = iso(new Date(anio, mes + 1, 0));
  if (atajo === "mes") return { desde: iso(new Date(anio, mes, 1)), hasta: finDeMes };
  if (atajo === "bimestre") return { desde: iso(new Date(anio, mes - 1, 1)), hasta: finDeMes };
  return { desde: `${anio}-01-01`, hasta: `${anio}-12-31` };
}

/** El mismo mensaje que daría el backend, para no pedir un PDF que no se puede armar. */
export function errorDeRango({ desde, hasta }: Rango): string {
  if (!desde || !hasta) return "Elige las fechas Desde y Hasta del reporte.";
  if (desde > hasta) return "La fecha Desde no puede ser después de la fecha Hasta.";
  const dias = (new Date(`${hasta}T00:00:00`).getTime() - new Date(`${desde}T00:00:00`).getTime()) / 86400000 + 1;
  if (dias > 366) return "El reporte puede abarcar como máximo un año.";
  return "";
}

/** "1 de octubre al 31 de octubre de 2026"; el año va una vez si es el mismo. */
export function textoRango({ desde, hasta }: Rango): string {
  const d = new Date(`${desde}T00:00:00`);
  const h = new Date(`${hasta}T00:00:00`);
  const diaMes = (f: Date) => f.toLocaleDateString("es-MX", { day: "numeric", month: "long" });
  const conAnio = (f: Date) => f.toLocaleDateString("es-MX", { day: "numeric", month: "long", year: "numeric" });
  return `${d.getFullYear() === h.getFullYear() ? diaMes(d) : conAnio(d)} al ${conAnio(h)}`;
}

/** Dirección del PDF; con descargar, el navegador lo guarda en lugar de mostrarlo. */
export function urlPdfReporte(tipo: TipoReporte, rango: Rango, categoriaId: string, descargar = false): string {
  const parametros = new URLSearchParams({ desde: rango.desde, hasta: rango.hasta });
  if (tipo === "equipos" && categoriaId) parametros.set("categoriaId", categoriaId);
  if (descargar) parametros.set("descargar", "true");
  return `/api/reportes/${tipo}/pdf?${parametros}`;
}
