import { getApi, postFormApi } from "../../services/apiClient";
import type { AdjuntarFactura, Facturas } from "./facturasTypes";

// ruta: "/contratos/5" o "/rentas/7". La renta usa las facturas de su contrato

// GET /api/contratos/5/facturas o /api/rentas/7/facturas (404 si la renta no tiene contrato)
export const obtenerFacturas = (ruta: string) => getApi<Facturas>(`${ruta}/facturas`);

// POST multipart: guarda la factura ligada al contrato y la envía al correo (HU-25)
export function adjuntarFactura(ruta: string, datos: AdjuntarFactura) {
  const formulario = new FormData();
  formulario.append("pdf", datos.pdf);
  formulario.append("xml", datos.xml);
  formulario.append("para", datos.para);
  return postFormApi<Facturas>(`${ruta}/facturas`, formulario);
}

// GET /api/facturas/3/pdf o /xml: para abrir o descargar el archivo
export const urlArchivoFactura = (id: number, tipo: "pdf" | "xml", descargar = false) =>
  `/api/facturas/${id}/${tipo}${descargar ? "?descargar=true" : ""}`;