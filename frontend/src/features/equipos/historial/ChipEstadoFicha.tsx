import Chip from "../../../components/chips";
import { ChipEstadoEquipo } from "../estados/estadosUtils";
import type { EstadoFicha } from "./historialEquipoApi";

/** Estado del equipo como en Equipos; los dados de baja no salen ahí, así que tienen su propio chip. */
export default function ChipEstadoFicha({ estado }: { estado: EstadoFicha }) {
  return estado === "BAJA" ? (
    <Chip category="equipo" status="fuera-servicio">
      Dado de baja
    </Chip>
  ) : (
    <ChipEstadoEquipo estado={estado} />
  );
}
