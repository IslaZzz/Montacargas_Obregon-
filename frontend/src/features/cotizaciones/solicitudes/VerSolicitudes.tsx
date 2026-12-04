import { useEffect, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import Chip from "../../../components/chips";
import DataTable from "../../../components/table";
import type { TableColumn } from "../../../components/table";
import FilterRow from "../../../components/filters/filterRow";
import { useTitulo } from "../../../hooks/useTitulo";
import { formatoFecha } from "../../../utils/formato";
import { listarSolicitudes } from "./solicitudesApi";
import type { EstadoSolicitud, SolicitudResumen } from "./solicitudesTypes";
import { ESTADOS, chipDeEstado, textoLinea } from "./solicitudesUtils";
import "../../../styles/cotizaciones/cotizaciones.css";
import "../../../styles/cotizaciones/solicitudes-bandeja.css";

const fechas = (s: SolicitudResumen) =>
  `${formatoFecha(s.fechaHoraEntrega)} – ${formatoFecha(s.fechaHoraRecoleccion)}`;

// Cada categoría con su cantidad, una por línea
function EquiposPedidos({ solicitud }: { solicitud: SolicitudResumen }) {
  return (
    <>
      {solicitud.equipos.map((e) => (
        <span key={e.categoria} className="celda-linea">
          {textoLinea(e)}
        </span>
      ))}
    </>
  );
}

function BotonVer({ solicitud }: { solicitud: SolicitudResumen }) {
  return (
    <Link
      to={`/solicitudes/${solicitud.id}`}
      className="btn btn-tertiary"
      aria-label={`Ver ${solicitud.folio}`}
    >
      Ver
    </Link>
  );
}

// Columnas de la tabla en laptop
const columnas: TableColumn<SolicitudResumen>[] = [
  { header: "Folio", accessor: (s) => s.folio, className: "celda-folio" },
  {
    header: "Cliente",
    accessor: (s) => (
      <>
        <span className="celda-cliente">{s.nombre}</span>
        <span className="celda-empresa">{s.empresa}</span>
      </>
    ),
  },
  { header: "Fechas", accessor: fechas },
  { header: "Equipos", accessor: (s) => <EquiposPedidos solicitud={s} /> },
  {
    header: "Estado",
    accessor: (s) => <Chip category="solicitud" status={chipDeEstado(s.estado)} />,
  },
  {
    header: "Acciones",
    accessor: (s) => <BotonVer solicitud={s} />,
    className: "celda-acciones",
  },
];

export default function VerSolicitudes() {
  useTitulo("Solicitudes");
  const navigate = useNavigate();

  const [solicitudes, setSolicitudes] = useState<SolicitudResumen[]>([]);
  const [cargando, setCargando] = useState(true);
  const [error, setError] = useState("");

  // Por defecto solo las nuevas
  const [estado, setEstado] = useState<string>("NUEVA");

  useEffect(() => {
    listarSolicitudes()
      .then(setSolicitudes)
      .catch(() => setError("No fue posible cargar las solicitudes."))
      .finally(() => setCargando(false));
  }, []);

  const visibles =
    estado === "all"
      ? solicitudes
      : solicitudes.filter((s) => s.estado === (estado as EstadoSolicitud));

  // Un chip por estado, con cuántas solicitudes tiene
  const filtros = ESTADOS.map((e) => ({
    label: e.etiqueta,
    value: e.valor,
    count: solicitudes.filter((s) => s.estado === e.valor).length,
  }));

  const mensajeVacio = cargando
    ? "Cargando solicitudes…"
    : "No hay solicitudes en este estado.";

  return (
    <div className="pagina cotizaciones">
      <div className="cotizaciones-titulo">
        <div>
          <h1>Solicitudes</h1>
          <p>Lo que piden los clientes desde la página pública. Conviértelo en cotización sin volver a capturarlo.</p>
        </div>
      </div>

      <div className="cotizaciones-filtro">
        <span className="cotizaciones-filtro-etiqueta">Estado:</span>
        <FilterRow
          options={filtros}
          selectedValue={estado}
          allLabel="Todas"
          allCount={solicitudes.length}
          onChange={setEstado}
        />
      </div>

      {error && (
        <div className="aviso-error" role="alert">
          <span className="material-symbols-rounded">error</span>
          <div>
            <strong>{error}</strong>
            <p>Revisa tu conexión y vuelve a abrir la pantalla.</p>
          </div>
        </div>
      )}

      {/* Laptop: tabla */}
      <div className="cotizaciones-tabla">
        <DataTable
          columns={columnas}
          data={visibles}
          getRowKey={(s) => s.id}
          onRowClick={(s) => navigate(`/solicitudes/${s.id}`)}
          emptyMessage={mensajeVacio}
        />
      </div>

      {/* Celular: tarjetas */}
      <ul className="cotizaciones-tarjetas">
        {visibles.map((s) => (
          <li key={s.id} className="cotizacion-tarjeta">
            <div className="cotizacion-tarjeta-fila">
              <strong>{s.folio}</strong>
              <Chip category="solicitud" status={chipDeEstado(s.estado)} />
            </div>
            <p>{[s.nombre, s.empresa].filter(Boolean).join(" · ")}</p>
            <p>{fechas(s)}</p>
            <p className="cotizacion-tarjeta-fecha">{s.equipos.map(textoLinea).join(", ")}</p>
            <BotonVer solicitud={s} />
          </li>
        ))}
        {visibles.length === 0 && (
          <li className="cotizaciones-vacio">{mensajeVacio}</li>
        )}
      </ul>
    </div>
  );
}