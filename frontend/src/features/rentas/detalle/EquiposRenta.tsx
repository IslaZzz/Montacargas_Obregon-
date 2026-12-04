import { useEffect, useState } from "react";
import { useNavigate, useParams } from "react-router-dom";
import Aviso from "../../../components/Aviso";
import { Button } from "../../../components/buttons";
import Chip from "../../../components/chips";
import { useTitulo } from "../../../hooks/useTitulo";
import { ErrorHttp } from "../../../services/apiClient";
import { ChipRenta } from "./DetalleRenta";
import { obtenerDetalleRenta } from "./detalleApi";
import type { DetalleRenta, FaseEquipoRenta } from "./detalleTypes";
import { diasDeRenta, periodo } from "./detalleUtils";
import "../../../styles/operacion.css";
// El panel de la derecha y el enlace de volver son los de Equipos y la ficha del equipo
import "../../../styles/equipos/consultar-equipos.css";
import "../../../styles/equipos/historial-equipo.css";
import "../../../styles/rentas/equipos-renta.css";

/** Lo que la ficha del equipo necesita para regresar a esta pantalla. */
export interface DesdeRenta {
  rentaId: number;
  folio: string;
}

// En qué paso va cada equipo dentro de la renta
function ChipFase({ fase }: { fase: FaseEquipoRenta }) {
  switch (fase) {
    case "RESERVADO":
      return <Chip category="equipo" status="preparacion">Reservado</Chip>;
    case "EN_REVISION_SALIDA":
      return <Chip category="equipo" status="preparacion">En revisión de salida</Chip>;
    case "LISTO_ENTREGA":
      return <Chip category="equipo" status="preparacion">Listo para entrega</Chip>;
    case "EN_TRASLADO":
      return <Chip category="traslado" status="translado">En traslado</Chip>;
    case "EN_OPERACION":
      return <Chip category="renta" status="en-curso">En renta</Chip>;
    case "EN_REVISION_ENTRADA":
      return <Chip category="equipo" status="preparacion">En revisión de entrada</Chip>;
    case "COMPLETADO":
      return <Chip category="renta" status="cerrada">Devuelto</Chip>;
    case "CANCELADO":
      return <Chip category="mantenimiento" status="cancelado">Cancelado</Chip>;
  }
}

/** Equipos de una renta (Figma): se abre desde «Equipos» en el detalle de la renta. */
export default function EquiposRenta() {
  const { id = "" } = useParams();
  const navigate = useNavigate();
  const [detalle, setDetalle] = useState<DetalleRenta | null>(null);
  const [error, setError] = useState("");
  useTitulo(detalle ? `Equipos de la renta ${detalle.folio}` : "Equipos de la renta");

  useEffect(() => {
    obtenerDetalleRenta(id)
      .then(setDetalle)
      .catch((e) =>
        setError(
          e instanceof ErrorHttp && e.status === 404
            ? "No existe esa renta."
            : "No fue posible cargar los equipos de la renta.",
        ),
      );
  }, [id]);

  const volver = (
    <button type="button" className="ficha-volver" onClick={() => navigate(`/rentas/${id}`)}>
      <span className="material-symbols-rounded" aria-hidden="true">
        arrow_back
      </span>
      Volver a la renta{detalle ? ` ${detalle.folio}` : ""}
    </button>
  );

  if (error || !detalle) {
    return (
      <div className="pagina operacion">
        {volver}
        {error ? <Aviso tipo="error" titulo={error} /> : <p role="status">Cargando equipos…</p>}
      </div>
    );
  }

  const total = detalle.equipos.length;
  const textoEquipos = `${total} ${total === 1 ? "equipo" : "equipos"}`;
  const dias = diasDeRenta(detalle.fechaInicio, detalle.fechaFin);
  const desdeRenta: DesdeRenta = { rentaId: detalle.id, folio: detalle.folio };

  return (
    <div className="equipos-estados equipos-renta">
      <div className="pagina operacion">
        {volver}

        <h1 className="historial-equipo-titulo">Equipos de la renta.</h1>
        <div className="historial-equipo-subtitulo">
          <ChipRenta estado={detalle.estado} />
          <span>
            {detalle.cliente} · {textoEquipos}
          </span>
        </div>

        {total === 0 ? (
          <p className="historial-equipo-vacio">Esta renta no tiene equipos.</p>
        ) : (
          <ul className="equipos-renta-lista">
            {detalle.equipos.map((e) => (
              <li key={e.id} className="equipos-renta-tarjeta">
                <span className="equipos-renta-miniatura" aria-hidden="true">
                  <span className="material-symbols-rounded">forklift</span>
                </span>
                <div className="equipos-renta-datos">
                  <div className="equipos-renta-unidad">
                    <h2>{e.numeroUnidad}</h2>
                    <ChipFase fase={e.fase} />
                  </div>
                  <p>
                    {e.equipo} · Serie {e.numeroSerie}
                  </p>
                </div>
                <Button
                  type="button"
                  variant="primary"
                  className="btn-chico"
                  aria-label={`Ver ficha de ${e.numeroUnidad}`}
                  onClick={() => navigate(`/equipos/${e.id}`, { state: { desdeRenta } })}
                >
                  Ver ficha
                  <span className="material-symbols-rounded" aria-hidden="true">
                    arrow_forward
                  </span>
                </Button>
              </li>
            ))}
          </ul>
        )}
      </div>

      <aside className="equipos-resumen ficha-datos" aria-labelledby="titulo-resumen-equipos-renta">
        <div className="equipos-resumen-encabezado">
          <h2 id="titulo-resumen-equipos-renta">Resumen</h2>
        </div>
        <div className="equipos-conteo">
          <span className="equipos-conteo-numero">{total}</span>
          <span className="equipos-conteo-texto">
            {detalle.estado === "EN_CURSO" ? "Equipos en renta" : total === 1 ? "Equipo" : "Equipos"}
          </span>
        </div>
        <dl>
          <div className="ficha-dato">
            <dt>Periodo de renta</dt>
            <dd className="ficha-dato-principal">{periodo(detalle.fechaInicio, detalle.fechaFin)}</dd>
            <dd>
              {dias} {dias === 1 ? "día" : "días"}
            </dd>
          </div>
          <div className="ficha-dato">
            <dt>Cliente</dt>
            <dd className="ficha-dato-principal">{detalle.cliente}</dd>
            {detalle.direccion && <dd>{detalle.direccion}</dd>}
          </div>
        </dl>
      </aside>
    </div>
  );
}
