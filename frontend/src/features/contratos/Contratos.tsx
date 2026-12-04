import { useEffect, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import Chip from "../../components/chips";
import DataTable from "../../components/table";
import type { TableColumn } from "../../components/table";
import { useTitulo } from "../../hooks/useTitulo";
import { formatoFecha, formatoMoneda } from "../../utils/formato";
import { ESTADOS_RENTA } from "../cotizaciones/cotizacionesUtils";
import { listarContratos } from "./contratosApi";
import type { ContratoResumen, EstadoContrato } from "./contratosTypes";
import { ESTADOS_CONTRATO } from "./contratosUtils";
import "../../styles/cotizaciones/cotizaciones.css";
import "../../styles/contratos/contratos.css";

type FiltroEstado = "TODOS" | EstadoContrato;

// Opciones del filtro «Estado» en el orden de la HU-34: Apartado, Apartado vencido, Contratado, Cancelado
const ESTADOS_FILTRO = Object.keys(ESTADOS_CONTRATO) as EstadoContrato[];

// Sin acentos y en minúsculas, para que "guasave" encuentre "Guasave" y "grua" encuentre "Grúas"
const normalizar = (texto: string) =>
  texto
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .toLowerCase();

// La empresa, o el nombre si el cliente no tiene empresa
const nombreCliente = (k: ContratoResumen) => k.empresa || k.cliente;

// Columna «Renta»: Programada, En curso, Cerrada o «—» si todavía no hay (HU-34, criterio 2)
function EstadoDeRenta({ contrato: k }: { contrato: ContratoResumen }) {
  if (!k.rentaEstado) {
    return <span className="contrato-renta contrato-renta-sin">—</span>;
  }
  return (
    <span className={`contrato-renta contrato-renta-${k.rentaEstado.toLowerCase().replace("_", "-")}`}>
      {ESTADOS_RENTA[k.rentaEstado]}
    </span>
  );
}

const columnas: TableColumn<ContratoResumen>[] = [
  {
    header: "Folio",
    // También es enlace, para quien usa el teclado; toda la fila abre el detalle
    accessor: (k) => (
      <Link to={`/contratos/${k.id}`} className="contrato-folio">
        {k.folio}
      </Link>
    ),
    className: "celda-folio",
  },
  { header: "Cliente", accessor: nombreCliente },
  { header: "Entrega", accessor: (k) => formatoFecha(k.fechaEntrega) },
  { header: "Monto", accessor: (k) => formatoMoneda(k.total), className: "celda-monto" },
  {
    header: "Estado",
    accessor: (k) => <Chip category="contrato" status={ESTADOS_CONTRATO[k.estado].chip} />,
  },
  { header: "Renta", accessor: (k) => <EstadoDeRenta contrato={k} /> },
];

// «Contratos y rentas» (HU-34): para encontrar un contrato y dar seguimiento al anticipo
export default function Contratos() {
  useTitulo("Contratos y rentas");
  const navigate = useNavigate();

  const [contratos, setContratos] = useState<ContratoResumen[]>([]);
  const [cargando, setCargando] = useState(true);
  const [error, setError] = useState("");

  const [texto, setTexto] = useState("");
  const [estado, setEstado] = useState<FiltroEstado>("TODOS");

  useEffect(() => {
    listarContratos()
      .then(setContratos)
      .catch(() => setError("No fue posible cargar los contratos."))
      .finally(() => setCargando(false));
  }, []);

  // Búsqueda por folio o cliente (nombre o empresa) y filtro por estado (HU-34, criterios 1 y 3)
  const buscado = normalizar(texto.trim());
  const visibles = contratos.filter(
    (k) =>
      (estado === "TODOS" || k.estado === estado) &&
      (!buscado || normalizar(`${k.folio} ${k.cliente} ${k.empresa ?? ""}`).includes(buscado)),
  );

  const mensajeVacio = cargando
    ? "Cargando contratos…"
    : contratos.length === 0
      ? "Todavía no hay contratos."
      : "No hay contratos con esa búsqueda o ese estado.";

  return (
    <div className="pagina cotizaciones contratos">
      <div className="cotizaciones-titulo">
        <div>
          <h1>Contratos y rentas</h1>
          <p>Consulta los contratos, su estado y la renta asociada.</p>
        </div>
      </div>

      {/* Buscador y filtro «Estado» */}
      <div className="contratos-herramientas">
        <label className="contratos-buscador">
          <span className="material-symbols-rounded" aria-hidden="true">
            search
          </span>
          <input
            type="search"
            placeholder="Buscar por folio o cliente"
            aria-label="Buscar por folio o cliente"
            value={texto}
            onChange={(e) => setTexto(e.target.value)}
          />
        </label>

        <label className="contratos-estado">
          <span className="material-symbols-rounded" aria-hidden="true">
            filter_alt
          </span>
          Estado:
          <select value={estado} onChange={(e) => setEstado(e.target.value as FiltroEstado)}>
            <option value="TODOS">Todos</option>
            {ESTADOS_FILTRO.map((e) => (
              <option key={e} value={e}>
                {ESTADOS_CONTRATO[e].etiqueta}
              </option>
            ))}
          </select>
        </label>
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

      {/* Laptop: tabla; cada fila abre el detalle (HU-34, criterio 4) */}
      <div className="cotizaciones-tabla contratos-tabla">
        <DataTable
          columns={columnas}
          data={visibles}
          getRowKey={(k) => k.id}
          onRowClick={(k) => navigate(`/contratos/${k.id}`)}
          emptyMessage={mensajeVacio}
        />
      </div>

      {/* Celular: tarjetas con folio, cliente, estado y monto (HU-34, criterio 5) */}
      <ul className="cotizaciones-tarjetas">
        {visibles.map((k) => (
          <li key={k.id} className="cotizacion-tarjeta">
            <div className="cotizacion-tarjeta-fila">
              <strong>{k.folio}</strong>
              <strong>{formatoMoneda(k.total)}</strong>
            </div>
            <p className="contrato-tarjeta-cliente">{nombreCliente(k)}</p>
            <Chip category="contrato" status={ESTADOS_CONTRATO[k.estado].chip} />
            <p className="cotizacion-tarjeta-fecha">
              Entrega el {formatoFecha(k.fechaEntrega)} · Renta: <EstadoDeRenta contrato={k} />
            </p>
            <Link to={`/contratos/${k.id}`} className="btn btn-tertiary">
              Ver contrato
            </Link>
          </li>
        ))}
        {visibles.length === 0 && <li className="cotizaciones-vacio">{mensajeVacio}</li>}
      </ul>

      <p className="contratos-nota">
        Cada contrato se genera a partir de una cotización aceptada. Las rentas se administran en
        Operativo.
      </p>
    </div>
  );
}