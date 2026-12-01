import { Link } from "react-router-dom";
import type { SolicitudResumen } from "../cotizaciones/solicitudes/solicitudesTypes";

interface Props {
  solicitud: SolicitudResumen;
  nuevo: boolean;
  onIr: () => void; // Cierra la lista al ir a la solicitud
}

export default function ItemAvisoSolicitud({ solicitud, nuevo, onIr }: Props) {
  return (
    <li className={`panel-aviso${nuevo ? " panel-aviso-nuevo" : ""}`}>
      <span className="panel-aviso-icono material-symbols-rounded" aria-hidden="true">
        inbox
      </span>
      <div className="panel-aviso-cuerpo">
        <p className="panel-aviso-titulo">
          Solicitud nueva: {solicitud.folio}
          {nuevo && <span className="avisos-oculto"> (nuevo)</span>}
        </p>
        <p>{[solicitud.nombre, solicitud.empresa].filter(Boolean).join(" · ")}</p>
        <Link to={`/solicitudes/${solicitud.id}`} className="panel-aviso-accion" onClick={onIr}>
          Ver solicitud
          <span className="material-symbols-rounded" aria-hidden="true">arrow_forward</span>
        </Link>
      </div>
    </li>
  );
}