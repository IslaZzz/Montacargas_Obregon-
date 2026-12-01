import { getApi, postFormApi } from "../../services/apiClient";
import type { AdjuntarFactura, Facturas } from "./facturasTypes";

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