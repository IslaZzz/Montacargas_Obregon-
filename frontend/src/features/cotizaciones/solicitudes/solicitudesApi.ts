import { getApi, patchApi, postApi } from "../../../services/apiClient";
import type {
  ClienteCandidato,
  DatosSolicitud,
  EstadoSolicitud,
  MotivoDescarte,
  Solicitud,
  SolicitudDetalle,
  SolicitudResumen,
} from "./solicitudesTypes";

// Los tipos siguen saliendo de este archivo para no tocar las pantallas públicas
export type {
  ConsultaCliente,
  DatosSolicitud,
  DireccionEntrega,
  LineaSolicitud,
  Solicitud,
} from "./solicitudesTypes";

// POST /api/solicitudes, público: el cliente envía su solicitud
export const enviarSolicitud = (datos: DatosSolicitud) =>
  postApi<Solicitud>("/solicitudes", datos);

// GET /api/solicitudes, la más nueva primero; con estado trae solo ese
export const listarSolicitudes = (estado?: EstadoSolicitud) =>
  getApi<SolicitudResumen[]>(estado ? `/solicitudes?estado=${estado}` : "/solicitudes");

// GET /api/solicitudes/nuevas/total, cuántas están en «Nueva»
export const totalSolicitudesNuevas = () => getApi<number>("/solicitudes/nuevas/total");

// GET /api/solicitudes/5, el detalle
export const obtenerSolicitud = (id: number | string) =>
  getApi<SolicitudDetalle>(`/solicitudes/${id}`);

// GET /api/solicitudes/5/clientes-candidatos, responde 409 si ya no está Nueva
export const candidatosDeSolicitud = (id: number) =>
  getApi<ClienteCandidato[]>(`/solicitudes/${id}/clientes-candidatos`);

// PATCH /api/solicitudes/5/descartar, responde 409 si ya no está Nueva
export const descartarSolicitud = (id: number, motivo: MotivoDescarte) =>
  patchApi<SolicitudDetalle>(`/solicitudes/${id}/descartar`, { motivo });