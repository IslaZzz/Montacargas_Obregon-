import { getApi, postApi } from "../../services/apiClient";
import type { Cobro, CobrosDeRenta, RegistrarCobroPayload } from "./cobrosTypes";

export const listarCobros = (rentaId: number | string) =>
  getApi<CobrosDeRenta>(`/rentas/${rentaId}/cobros`);

export const registrarCobro = (rentaId: number | string, payload: RegistrarCobroPayload) =>
  postApi<Cobro>(`/rentas/${rentaId}/cobros`, payload);
