import type { Factura } from "./facturasTypes";

// Igual que en FacturaService
export const MAXIMO_FACTURA = 10 * 1024 * 1024;
export const FALTAN_ARCHIVOS = "Adjunta el PDF y el XML de la factura";
export const PESA_DEMASIADO = "Pesa más de 10 MB. Elige un archivo más ligero.";

// Los errores del correo que manda el backend; se muestran debajo del campo
export const ERRORES_CORREO = ["Captura un correo", "Escribe un correo válido"];

const CORREO_VALIDO = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export const esPdf = (archivo: File) => archivo.name.toLowerCase().endsWith(".pdf");
export const esXml = (archivo: File) => archivo.name.toLowerCase().endsWith(".xml");

// «Archivo» en la tabla: el nombre del PDF sin la extensión, ej. "F-001"
export const nombreFactura = (f: Factura) => f.nombrePdf.replace(/\.pdf$/i, "");

// Vacío si el correo sirve
export function errorCorreo(correo: string) {
  const limpio = correo.trim();
  if (!limpio) return ERRORES_CORREO[0];
  if (!CORREO_VALIDO.test(limpio)) return ERRORES_CORREO[1];
  return "";
}