import { formatoMoneda } from "../../utils/formato";
import type { Cotizacion } from "./cotizacionesTypes";

const LADA_MEXICO = "52";

// Mensaje de HU-19: «Hola {cliente}, te comparto la cotización {folio} por {total}.»
export const mensajeWhatsApp = (c: Cotizacion) =>
  `Hola ${c.cliente.nombre.trim()}, te comparto la cotización ${c.folio} por ${formatoMoneda(c.total)}.`;

// Número con lada de país, sin + ni espacios (52 y 10 dígitos). Null si no hay celular válido
export function celularWhatsApp(telefono: string | null | undefined): string | null {
  const digitos = (telefono ?? "").replace(/\D/g, "");
  if (digitos.length === 10) return LADA_MEXICO + digitos;
  if (digitos.length === 12 && digitos.startsWith(LADA_MEXICO)) return digitos;
  return null;
}

// Laptop: WhatsApp Web en el chat del cliente (TC-19-03).
// Sin número, WhatsApp Web pide elegir el contacto (TC-19-04)
export function urlWhatsAppWeb(celular: string | null, mensaje: string) {
  const texto = encodeURIComponent(mensaje);
  return celular
    ? `https://web.whatsapp.com/send?phone=${celular}&text=${texto}`
    : `https://web.whatsapp.com/send?text=${texto}`;
}

// Celular sin menú de compartir: abre la app de WhatsApp
export function urlWaMe(celular: string | null, mensaje: string) {
  const texto = encodeURIComponent(mensaje);
  return celular ? `https://wa.me/${celular}?text=${texto}` : `https://wa.me/?text=${texto}`;
}

// Android, iPhone o iPad (el iPad se presenta como Mac, pero con pantalla táctil)
export function esCelular() {
  const agente = navigator.userAgent;
  return (
    /Android|iPhone|iPad|iPod/i.test(agente) ||
    (/Macintosh/.test(agente) && navigator.maxTouchPoints > 1)
  );
}

// El menú de compartir con archivos solo existe con HTTPS o localhost, y no en Firefox
export function puedeCompartirArchivo(archivo: File) {
  return typeof navigator.canShare === "function" && navigator.canShare({ files: [archivo] });
}

export function descargarArchivo(archivo: File) {
  const url = URL.createObjectURL(archivo);
  const enlace = document.createElement("a");
  enlace.href = url;
  enlace.download = archivo.name;
  document.body.appendChild(enlace);
  enlace.click();
  enlace.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}