import { useEffect, useState } from "react";
import { useNavigate, useParams } from "react-router-dom";
import Aviso from "../../../components/Aviso";
import { Button } from "../../../components/buttons";
import { useTitulo } from "../../../hooks/useTitulo";
import { ErrorHttp } from "../../../services/apiClient";
import { esGerencia } from "../../sesion/sesionUtils";
import { useSesion } from "../../sesion/useSesion";
import ChipEstadoFicha from "./ChipEstadoFicha";
import { obtenerFichaEquipo } from "./historialEquipoApi";
import type { FichaEquipo as Ficha } from "./historialEquipoApi";
import { diaCorto } from "./historialEquipoUtils";
import "../../../styles/operacion.css";
// El panel de la derecha es el mismo de Equipos
import "../../../styles/equipos/consultar-equipos.css";
import "../../../styles/equipos/historial-equipo.css";

// Las especificaciones con número van en los recuadros grandes, como en el Figma
const NUMERICAS = ["ENTERO", "DECIMAL"];
const MAX_RECUADROS = 3;

// "3000" → "3,000"; si no es número, tal cual
function numero(valor: string) {
  const n = Number(valor);
  return Number.isFinite(n) ? n.toLocaleString("es-MX") : valor;
}

/** Ficha de un equipo (OHU-21): sus datos y, para gerencia, la entrada a su historial. */
export default function FichaEquipo() {
  const { id = "" } = useParams();
  const navigate = useNavigate();
  const { sesion } = useSesion();
  // El historial es solo de gerencia (Figma de OHU-21)
  const puedeHistorial = sesion ? esGerencia(sesion.rol) : false;

  const [ficha, setFicha] = useState<Ficha | null>(null);
  const [error, setError] = useState("");
  useTitulo(ficha ? `Equipo ${ficha.numeroUnidad}` : "Equipo");

  useEffect(() => {
    obtenerFichaEquipo(id)
      .then(setFicha)
      .catch((e) =>
        setError(
          e instanceof ErrorHttp && e.status === 404
            ? "No existe ese equipo."
            : "No fue posible cargar los datos del equipo.",
        ),
      );
  }, [id]);

  const volver = (
    <button type="button" className="ficha-volver" onClick={() => navigate("/equipos")}>
      <span className="material-symbols-rounded" aria-hidden="true">
        arrow_back
      </span>
      Volver a equipos
    </button>
  );

  if (error || !ficha) {
    return (
      <div className="pagina operacion">
        {volver}
        {error ? <Aviso tipo="error" titulo={error} /> : <p role="status">Cargando equipo…</p>}
      </div>
    );
  }

  const recuadros = ficha.especificaciones.filter((e) => NUMERICAS.includes(e.tipo)).slice(0, MAX_RECUADROS);
  const otras = ficha.especificaciones.filter((e) => !recuadros.includes(e));

  return (
    <div className="equipos-estados ficha-equipo">
      <div className="pagina operacion">
        {volver}

        <div className="ficha-titulo">
          <h1>{ficha.numeroUnidad}</h1>
          <ChipEstadoFicha estado={ficha.estado} />
        </div>
        <p className="ficha-subtitulo">
          {ficha.marca} {ficha.modelo}
        </p>

        <p className="ficha-serie">
          <span className="material-symbols-rounded" aria-hidden="true">
            sell
          </span>
          Serie {ficha.numeroSerie}
        </p>

        {recuadros.length > 0 && (
          <ul className="ficha-recuadros" aria-label="Especificaciones principales">
            {recuadros.map((e) => (
              <li key={e.campoId}>
                <span className="ficha-recuadro-valor">
                  {numero(e.valor)}
                  {e.unidad && <span className="ficha-recuadro-unidad"> {e.unidad}</span>}
                </span>
                <span className="ficha-recuadro-nombre">{e.nombre}</span>
              </li>
            ))}
          </ul>
        )}

        <div className="ficha-historial">
          <Button
            type="button"
            variant="primary"
            disabled={!puedeHistorial}
            aria-describedby={puedeHistorial ? undefined : "nota-historial"}
            onClick={() => navigate(`/equipos/${ficha.id}/historial`)}
          >
            <span className="material-symbols-rounded" aria-hidden="true">
              history
            </span>
            Ver historial del equipo
          </Button>
          <p id="nota-historial" className="ficha-nota">
            {puedeHistorial
              ? "Rentas, mantenimientos y daños del equipo."
              : "Solo gerencia puede ver el historial del equipo."}
          </p>
        </div>
      </div>

      <aside className="equipos-resumen ficha-datos" aria-labelledby="titulo-datos-equipo">
        <div className="equipos-resumen-encabezado">
          <h2 id="titulo-datos-equipo">Datos del equipo</h2>
        </div>

        <dl>
          <div className="ficha-dato">
            <dt>Marca y modelo</dt>
            <dd className="ficha-dato-principal">
              {ficha.marca} {ficha.modelo}
            </dd>
            {ficha.anioCompra !== null && <dd>Año {ficha.anioCompra}</dd>}
          </div>

          <div className="ficha-dato">
            <dt>Categoría</dt>
            <dd className="ficha-dato-principal">{ficha.categoria}</dd>
          </div>

          {otras.map((e) => (
            <div className="ficha-dato" key={e.campoId}>
              <dt>{e.nombre}</dt>
              <dd className="ficha-dato-principal">
                {NUMERICAS.includes(e.tipo) ? numero(e.valor) : e.valor}
                {e.unidad && ` ${e.unidad}`}
              </dd>
            </div>
          ))}

          <div className="ficha-dato">
            <dt>Etiquetas</dt>
            <dd>
              {ficha.etiquetas.length === 0 ? (
                "Sin etiquetas"
              ) : (
                <ul className="ficha-etiquetas">
                  {ficha.etiquetas.map((nombre) => (
                    <li key={nombre}>{nombre}</li>
                  ))}
                </ul>
              )}
            </dd>
          </div>

          <div className="ficha-dato">
            <dt>Estado actual</dt>
            <dd>
              <ChipEstadoFicha estado={ficha.estado} />
            </dd>
            {ficha.rentaActual && (
              <dd>
                <button
                  type="button"
                  className="ficha-enlace"
                  onClick={() => navigate(`/rentas/${ficha.rentaActual!.id}`)}
                >
                  Renta {ficha.rentaActual.folio}
                </button>
                , {ficha.rentaActual.cliente}, del {diaCorto(ficha.rentaActual.fechaInicio)} al{" "}
                {diaCorto(ficha.rentaActual.fechaFin)}.
              </dd>
            )}
          </div>
        </dl>
      </aside>
    </div>
  );
}
