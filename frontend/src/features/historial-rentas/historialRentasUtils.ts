import type { Renta } from "../rentas/estadosRentaTypes";

const fecha = (texto: string) => new Date(`${texto}T00:00:00`);

/** Empresa del cliente o, si no tiene, su nombre completo. */
export function nombreCliente(renta: Renta): string {
  const c = renta.cliente;
  return c.empresa || [c.nombre, c.apellidoPaterno, c.apellidoMaterno].filter(Boolean).join(" ");
}

/** Días de la renta, contando el de inicio y el de fin (como en la cotización). */
export function diasDeRenta(inicio: string, fin: string): number {
  return Math.round((fecha(fin).getTime() - fecha(inicio).getTime()) / 86400000) + 1;
}

/** "12 de noviembre – 15 de diciembre de 2026 (34 días)"; el año va una vez si es el mismo. */
export function textoPeriodo(inicio: string, fin: string): string {
  const desde = fecha(inicio);
  const hasta = fecha(fin);
  const diaMes = (d: Date) => d.toLocaleDateString("es-MX", { day: "numeric", month: "long" });
  const conAnio = (d: Date) => d.toLocaleDateString("es-MX", { day: "numeric", month: "long", year: "numeric" });
  const inicioTexto = desde.getFullYear() === hasta.getFullYear() ? diaMes(desde) : conAnio(desde);
  const dias = diasDeRenta(inicio, fin);
  return `${inicioTexto} – ${conAnio(hasta)} (${dias} ${dias === 1 ? "día" : "días"})`;
}

/** Nombre del mes del resumen: "2026-12" → "diciembre de 2026". */
export function nombreMes(mes: string): string {
  return fecha(`${mes}-01`).toLocaleDateString("es-MX", { month: "long", year: "numeric" });
}

/** Rentas con algún día dentro del periodo, ordenadas por fecha de inicio (y folio si empatan). */
export function filtrarYOrdenar(rentas: Renta[], desde: string, hasta: string, orden: "asc" | "desc"): Renta[] {
  const enPeriodo = rentas.filter((r) => (!desde || r.fechaFin >= desde) && (!hasta || r.fechaInicio <= hasta));
  const signo = orden === "asc" ? 1 : -1;
  return [...enPeriodo].sort(
    (a, b) => signo * (a.fechaInicio.localeCompare(b.fechaInicio) || a.folio.localeCompare(b.folio)),
  );
}
