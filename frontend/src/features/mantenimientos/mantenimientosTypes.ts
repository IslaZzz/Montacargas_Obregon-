export type EstadoMantenimiento =
  | "PENDIENTE"
  | "ASIGNADO"
  | "EN_PROCESO"
  | "COMPLETADO"
  | "CANCELADO";

// Equivale a MantenimientoResponse
export interface Mantenimiento {
  id: number;
  numeroUnidad: string;
  descripcionEquipo: string;
  tipo: "PREVENTIVO" | "CORRECTIVO";
  descripcionFalla: string;
  reportadoPor: string | null;
  fechaReporte: string;
  fechaLimite: string | null;
  folioRenta: string | null; // Siempre null hasta que exista Renta
  mecanicoId: number | null;
  mecanicoNombre: string | null;
  estado: EstadoMantenimiento;
  avisoMecanico: boolean; // Alguna tarea tiene un aviso del mecánico sin resolver (F-57)
  tareas: TareaOficina[]; // En solo lectura (F-37)
}

// Equivale a MantenimientoResponse.TareaOficina
export interface TareaOficina {
  titulo: string;
  hallazgo: string | null;
  origen: "ASIGNADA" | "AGREGADA";
  estado: "PENDIENTE" | "ATENDIDA";
  incidencia: string | null; // Lo que escribió el mecánico cuando no pudo completarla
}

// Equivale a AsignarRequest
export interface AsignarRequest {
  mantenimientoIds: number[];
  personalId: number;
}