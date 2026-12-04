import { useEffect, useState } from "react";
import type { ReactNode } from "react";
import { useLocation, useNavigate, useParams } from "react-router-dom";
import Aviso from "../../../components/Aviso";
import Chip from "../../../components/chips";
import FilterRow from "../../../components/filters/filterRow";
import { useTitulo } from "../../../hooks/useTitulo";
import { ErrorHttp } from "../../../services/apiClient";
import { ESTADOS as ESTADOS_MANTENIMIENTO } from "../../mantenimientos/mantenimientosUtils";
import ChipEstadoFicha from "./ChipEstadoFicha";
import { obtenerHistorialEquipo } from "./historialEquipoApi";
import type {
  Evento,
  EventoDano,
  EventoMantenimiento,
  EventoRenta,
  HistorialEquipo as Historial,
  ResultadoRevision,
  TipoEvento,
} from "./historialEquipoApi";
import {
  CHIP_RESULTADO,
  CLASE_TIPO,
  ETIQUETA_TIPO,
  EVENTOS_POR_PAGINA,
  NOMBRE_RESULTADO,
  NOMBRE_TIPO,
  SIN_EVENTOS,
  fechaEvento,
  filtrarEventos,
  periodoCorto,
} from "./historialEquipoUtils";
import type { Filtro } from "./historialEquipoUtils";
import "../../../styles/operacion.css";
// El panel de la derecha es el mismo de Equipos
import "../../../styles/equipos/consultar-equipos.css";
import "../../../styles/equipos/historial-equipo.css";

const TIPOS: TipoEvento[] = ["RENTA", "MANTENIMIENTO", "DANO"];

const ESTADO_RENTA = {
  PROGRAMADA: <Chip category="renta" status="programado" />,
  EN_CURSO: <Chip category="renta" status="en-curso" />,
  CERRADA: <Chip category="renta" status="cerrada" />,
} as const;

// Un dato de la tarjeta: "Quién  Manuel Romo"
function Dato({ etiqueta, children }: { etiqueta: string; children: ReactNode }) {
  return (
    <div className="evento-dato">
      <dt>{etiqueta}</dt>
      <dd>{children}</dd>
    </div>
  );
}

// "Salida: Sin novedad"; sin revisión, pendiente (o sin registro si la renta ya se cerró)
function ChipRevision({ nombre, resultado, cerrada }: { nombre: string; resultado: ResultadoRevision | null; cerrada: boolean }) {
  if (resultado) {
    return (
      <Chip category="revision" status={CHIP_RESULTADO[resultado]}>
        {nombre}: {NOMBRE_RESULTADO[resultado]}
      </Chip>
    );
  }
  return (
    <Chip category="traslado" status="pendiente">
      {nombre}: {cerrada ? "Sin registro" : "Pendiente"}
    </Chip>
  );
}

// Cambio de estado del equipo por el mantenimiento. Lo deja en mantenimiento la revisión que lo pide,
// y al terminarlo el equipo vuelve a Disponible.
function CambioDeEstado({ mantenimiento: m }: { mantenimiento: EventoMantenimiento }) {
  const terminado = m.estado === "COMPLETADO";
  if (!m.revision && !terminado) return null;
  return (
    <div className="evento-chips evento-cambio-estado">
      <span className="evento-cambio-etiqueta">Equipo:</span>
      {m.revision && (
        <Chip category="equipo" status="mantenimiento">
          En mantenimiento
        </Chip>
      )}
      {m.revision && terminado && (
        <>
          <span className="material-symbols-rounded" aria-hidden="true">
            arrow_forward
          </span>
          <span className="sr-only">pasó a</span>
        </>
      )}
      {!m.revision && terminado && <span className="evento-cambio-etiqueta">al terminar quedó</span>}
      {terminado && <Chip category="equipo" status="disponible" />}
    </div>
  );
}

/** Historial de un equipo (OHU-21): sus rentas, mantenimientos y daños. */
export default function HistorialEquipo() {
  const { id = "" } = useParams();
  const navigate = useNavigate();
  const location = useLocation();
  const [historial, setHistorial] = useState<Historial | null>(null);
  const [error, setError] = useState("");
  const [filtro, setFiltro] = useState<Filtro>("all");
  const [mostrados, setMostrados] = useState(EVENTOS_POR_PAGINA);
  useTitulo(historial ? `Historial de ${historial.numeroUnidad}` : "Historial del equipo");

  useEffect(() => {
    obtenerHistorialEquipo(id)
      .then(setHistorial)
      .catch((e) =>
        setError(
          e instanceof ErrorHttp && e.status === 404
            ? "No existe ese equipo."
            : "No fue posible cargar el historial del equipo.",
        ),
      );
  }, [id]);

  const volver = (
    // Conserva de dónde se abrió la ficha, para que su «Volver» siga llevando ahí
    <button
      type="button"
      className="ficha-volver"
      onClick={() => navigate(`/equipos/${id}`, { state: location.state })}
    >
      <span className="material-symbols-rounded" aria-hidden="true">
        arrow_back
      </span>
      Volver a la ficha{historial ? ` de ${historial.numeroUnidad}` : ""}
    </button>
  );

  if (error || !historial) {
    return (
      <div className="pagina operacion">
        {volver}
        {error ? <Aviso tipo="error" titulo={error} /> : <p role="status">Cargando historial…</p>}
      </div>
    );
  }

  const conteo: Record<TipoEvento, number> = {
    RENTA: historial.rentas,
    MANTENIMIENTO: historial.mantenimientos,
    DANO: historial.danos,
  };
  const visibles = filtrarEventos(historial.eventos, filtro);
  const enPantalla = visibles.slice(0, mostrados);

  function cambiarFiltro(valor: string) {
    setFiltro(valor as Filtro);
    setMostrados(EVENTOS_POR_PAGINA);
  }

  const verRenta = (rentaId: number, folio: string) => (
    <button type="button" className="ficha-enlace" onClick={() => navigate(`/rentas/${rentaId}`)}>
      renta {folio}
    </button>
  );

  function tarjetaRenta(r: EventoRenta) {
    const cerrada = r.estado === "CERRADA";
    return (
      <>
        <div className="evento-encabezado">
          <h3>{periodoCorto(r.fechaInicio, r.fechaFin)}</h3>
          {ESTADO_RENTA[r.estado]}
        </div>
        <p className="evento-titulo">
          {r.cliente}, {verRenta(r.rentaId, r.folio)}
        </p>
        <div className="evento-chips">
          <ChipRevision nombre="Salida" resultado={r.salida} cerrada={cerrada} />
          <ChipRevision nombre="Devolución" resultado={r.devolucion} cerrada={cerrada} />
        </div>
        <dl className="evento-datos">
          <Dato etiqueta="Entregó">{r.entrego ?? (cerrada ? "Sin registro" : "Pendiente")}</Dato>
          <Dato etiqueta="Recibió">{r.recibio ?? (cerrada ? "Sin registro" : "Pendiente")}</Dato>
        </dl>
      </>
    );
  }

  function tarjetaMantenimiento(m: EventoMantenimiento, fecha: string) {
    const estado = ESTADOS_MANTENIMIENTO.find((e) => e.valor === m.estado);
    return (
      <>
        <div className="evento-encabezado">
          <h3>{fechaEvento(fecha)}</h3>
          {estado && (
            <Chip category="mantenimiento" status={estado.chip}>
              {estado.etiqueta}
            </Chip>
          )}
        </div>
        <p className="evento-titulo">Mantenimiento {m.tipo === "PREVENTIVO" ? "preventivo" : "correctivo"}</p>
        <CambioDeEstado mantenimiento={m} />
        <dl className="evento-datos">
          <Dato etiqueta="Mecánico">{m.mecanico ?? "Sin asignar"}</Dato>
          <Dato etiqueta="Origen">
            {m.revision && m.rentaId !== null && m.rentaFolio ? (
              <>
                Revisión de {m.revision === "SALIDA" ? "salida" : "devolución"} de la {verRenta(m.rentaId, m.rentaFolio)}
              </>
            ) : m.reportadoPor ? (
              `Reportado por ${m.reportadoPor}`
            ) : (
              "Registrado en Mantenimientos"
            )}
          </Dato>
          <Dato etiqueta="Motivo">{m.motivo}</Dato>
          {m.trabajo && <Dato etiqueta="Trabajo">{m.trabajo}</Dato>}
          {m.terminado && <Dato etiqueta="Terminó">{fechaEvento(m.terminado)}</Dato>}
        </dl>
      </>
    );
  }

  function tarjetaDano(d: EventoDano, fecha: string) {
    const deRevision = d.origen === "REVISION";
    return (
      <>
        <div className="evento-encabezado">
          <h3>{fechaEvento(fecha)}</h3>
          {deRevision && d.resultado && (
            <Chip category="revision" status={CHIP_RESULTADO[d.resultado]}>
              {NOMBRE_RESULTADO[d.resultado]}
            </Chip>
          )}
        </div>
        {/* F-69: el daño y el cobro se distinguen por su ícono y su título */}
        <p className={`evento-titulo evento-dano-${deRevision ? "reportado" : "cobro"}`}>
          <span className="material-symbols-rounded" aria-hidden="true">
            {deRevision ? "warning" : "payments"}
          </span>
          {deRevision ? "Daño reportado en devolución" : `Cobro por daño: ${d.titulo}`}
        </p>
        <dl className="evento-datos">
          <Dato etiqueta="Quién">
            {d.quien ? `${d.quien}, ${deRevision ? "mecánico" : "registró el cobro"}` : "Sin registro"}
          </Dato>
          <Dato etiqueta="Desde">{deRevision ? "App móvil, revisión de devolución" : "Web, cobro por daños"}</Dato>
          <Dato etiqueta="Renta">{verRenta(d.rentaId, d.rentaFolio)}</Dato>
          {d.detalle && (
            <Dato etiqueta="Lo que anotó">
              {/* Un renglón por punto que no salió bien */}
              <span className="evento-renglones">{d.detalle}</span>
            </Dato>
          )}
        </dl>
      </>
    );
  }

  function tarjeta(evento: Evento) {
    if (evento.renta) return tarjetaRenta(evento.renta);
    if (evento.mantenimiento) return tarjetaMantenimiento(evento.mantenimiento, evento.fecha);
    if (evento.dano) return tarjetaDano(evento.dano, evento.fecha);
    return null;
  }

  return (
    <div className="equipos-estados historial-equipo">
      <div className="pagina operacion">
        {volver}

        <h1 className="historial-equipo-titulo">Historial de {historial.numeroUnidad}</h1>
        <div className="historial-equipo-subtitulo">
          <ChipEstadoFicha estado={historial.estado} />
          <span>{historial.equipo}</span>
        </div>

        <div className="historial-equipo-filtros">
          <span className="operacion-filtro-etiqueta">Mostrar:</span>
          {/* La cantidad va entre paréntesis: "Rentas (4)" */}
          <FilterRow
            options={TIPOS.map((tipo) => ({
              label: `${NOMBRE_TIPO[tipo]} (${conteo[tipo]})`,
              value: tipo,
              dotClassName: `punto-${CLASE_TIPO[tipo]}`,
            }))}
            selectedValue={filtro}
            allLabel={`Todo (${historial.eventos.length})`}
            onChange={cambiarFiltro}
          />
        </div>
        <p className="ficha-nota">
          <span className="material-symbols-rounded" aria-hidden="true">
            swap_vert
          </span>
          Del más reciente al más antiguo.
        </p>

        {visibles.length === 0 ? (
          <p className="historial-equipo-vacio">
            {filtro === "all"
              ? "Este equipo todavía no tiene rentas, mantenimientos ni daños registrados."
              : SIN_EVENTOS[filtro as TipoEvento]}
          </p>
        ) : (
          <ol className="historial-equipo-eventos">
            {enPantalla.map((evento, i) => (
              <li key={`${evento.tipo}-${evento.fecha}-${i}`} className={`evento ${CLASE_TIPO[evento.tipo]}`}>
                <span className="evento-tipo">{ETIQUETA_TIPO[evento.tipo]}</span>
                {tarjeta(evento)}
              </li>
            ))}
          </ol>
        )}

        {visibles.length > mostrados && (
          <button
            type="button"
            className="ficha-volver historial-equipo-mas"
            onClick={() => setMostrados((n) => n + EVENTOS_POR_PAGINA)}
          >
            <span className="material-symbols-rounded" aria-hidden="true">
              expand_more
            </span>
            Ver eventos más antiguos ({visibles.length - mostrados})
          </button>
        )}
      </div>

      <aside className="equipos-resumen" aria-labelledby="titulo-resumen-equipo">
        <div className="equipos-resumen-encabezado">
          <h2 id="titulo-resumen-equipo">Resumen</h2>
        </div>
        {TIPOS.map((tipo) => (
          <div className="equipos-conteo" key={tipo}>
            <span className="equipos-conteo-numero">{conteo[tipo]}</span>
            <span className="equipos-conteo-texto">
              <span className={`filter-chip-dot punto-${CLASE_TIPO[tipo]}`} aria-hidden="true" />
              {NOMBRE_TIPO[tipo]}
            </span>
          </div>
        ))}
      </aside>
    </div>
  );
}