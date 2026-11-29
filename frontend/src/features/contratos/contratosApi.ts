import { getApi, postApi } from "../../services/apiClient";
import type { Contrato, RegistrarPago } from "./contratosTypes";

// GET /api/contratos/5, devuelve el detalle
export const obtenerContrato = (id: number | string) =>
  getApi<Contrato>(`/contratos/${id}`);

// POST /api/contratos/5/pagos (HU-24): devuelve el contrato con los totales recalculados
export const registrarPago = (id: number, pago: RegistrarPago) =>
  postApi<Contrato>(`/contratos/${id}/pagos`, pago);

// GET /api/contratos/5/pdf: dirección del PDF. Con descargar=true el navegador lo descarga en vez de abrirlo
export const urlPdfContrato = (id: number, descargar = false) =>
  `/api/contratos/${id}/pdf${descargar ? "?descargar=true" : ""}`;
