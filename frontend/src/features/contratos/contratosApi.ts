import { getApi, postApi } from "../../services/apiClient";
import type { Contrato, RegistrarPago, ContratoResumen } from "./contratosTypes";

// GET /api/contratos/5, devuelve el detalle
export const obtenerContrato = (id: number | string) =>
  getApi<Contrato>(`/contratos/${id}`);

// POST /api/contratos/5/pagos (HU-24): devuelve el contrato con los totales recalculados
export const registrarPago = (id: number, pago: RegistrarPago) =>
  postApi<Contrato>(`/contratos/${id}/pagos`, pago);

// POST /api/contratos/5/cancelacion: cancela el contrato y, si tiene, su renta (HU-26).
// Responde 400 sin motivo y 409 si ya no se puede cancelar
export const cancelarContrato = (id: number, motivo: string) =>
  postApi<Contrato>(`/contratos/${id}/cancelacion`, { motivo });

// GET /api/contratos/5/pdf: dirección del PDF. Con descargar=true el navegador lo descarga en vez de abrirlo
export const urlPdfContrato = (id: number, descargar = false) =>
  `/api/contratos/${id}/pdf${descargar ? "?descargar=true" : ""}`;

// GET /api/contratos: todos los contratos, el más nuevo primero, con el estado de su renta (HU-34)
export const listarContratos = () => getApi<ContratoResumen[]>("/contratos");
