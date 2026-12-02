import { useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import Aviso from "../../components/Aviso";
import { Button } from "../../components/buttons";
import Chip from "../../components/chips";
import DateRangePicker from "../../components/filters/dateRangePicker";
import type { DateRangeValue } from "../../components/filters/filterTypes";
import DataTable from "../../components/table";
import type { TableColumn } from "../../components/table";
import { useTitulo } from "../../hooks/useTitulo";
import { formatoDiaCorto } from "../../utils/fechas";
import type { Renta } from "../rentas/estadosRentaTypes";
import { listarRentas } from "../rentas/rentasApi";
import { esGerencia } from "../sesion/sesionUtils";
import { useSesion } from "../sesion/useSesion";
import { obtenerResumenMes } from "./historialRentasApi";
import type { ResumenMes } from "./historialRentasApi";
import { filtrarYOrdenar, nombreCliente, nombreMes, textoPeriodo } from "./historialRentasUtils";
import "../../styles/operacion.css";
// El panel de la derecha es el mismo de Rentas y Equipos
import "../../styles/equipos/consultar-equipos.css";
import "../../styles/historial-rentas/historial-rentas.css";

type Orden = "asc" | "desc";

const ESTADO_CHIP = {
  PROGRAMADA: "programado",
  EN_CURSO: "en-curso",
  CERRADA: "cerrada",
  CANCELADA: "cancelado",
} as const;

// Clase que se pone en <html> solo mientras se imprime, para que los estilos de impresión no afecten otras pantallas
const CLASE_IMPRESION = "imprimiendo-historial";

/** Historial de rentas (OHU-22): tabla filtrable por fechas y ordenable, con el resumen del mes. */
export default function HistorialRentas() {
  useTitulo("Historial de rentas");
  const navigate = useNavigate();
  // Los reportes (OHU-23) son solo de gerencia
  const { sesion } = useSesion();
  const puedeReportes = sesion ? esGerencia(sesion.rol) : false;

  const [rentas, setRentas] = useState<Renta[]>([]);
  const [cargando, setCargando] = useState(true);
  const [error, setError] = useState("");
  const [resumen, setResumen] = useState<ResumenMes | null>(null);
  const [errorResumen, setErrorResumen] = useState(false);

  const [fechas, setFechas] = useState<DateRangeValue>({ from: "", to: "" });
  const [orden, setOrden] = useState<Orden>("asc");
  const [impresoEl, setImpresoEl] = useState("");

  useEffect(() => {
    listarRentas()
      .then(setRentas)
      .catch(() => setError("No fue posible cargar el historial de rentas."))
      .finally(() => setCargando(false));
    obtenerResumenMes()
      .then(setResumen)
      .catch(() => setErrorResumen(true));
  }, []);

  // Al terminar de imprimir se quita la clase de impresión
  useEffect(() => {
    const quitar = () => document.documentElement.classList.remove(CLASE_IMPRESION);
    window.addEventListener("afterprint", quitar);
    return () => {
      window.removeEventListener("afterprint", quitar);
      quitar();
    };
  }, []);

  // Rentas con algún día dentro del periodo elegido, ordenadas por fecha de inicio
  const visibles = useMemo(
    () => filtrarYOrdenar(rentas, fechas.from, fechas.to, orden),
    [rentas, fechas, orden],
  );

  const textoFechas =
    fechas.from && fechas.to
      ? `${formatoDiaCorto(fechas.from)} – ${formatoDiaCorto(fechas.to)}`
      : fechas.from
        ? `Desde ${formatoDiaCorto(fechas.from)}`
        : fechas.to
          ? `Hasta ${formatoDiaCorto(fechas.to)}`
          : "Todas";

  function imprimir() {
    setImpresoEl(new Date().toLocaleDateString("es-MX", { day: "numeric", month: "long", year: "numeric" }));
    document.documentElement.classList.add(CLASE_IMPRESION);
    // Espera a que se pinte la fecha de impresión antes de abrir el diálogo
    requestAnimationFrame(() => window.print());
  }

  const columnas: TableColumn<Renta>[] = [
    {
      header: "Número de renta",
      accessor: (r) => (
        <>
          <span className="celda-principal">{r.folio}</span>
          <span className="historial-estado">
            <Chip category="renta" status={ESTADO_CHIP[r.estado]} />
          </span>
        </>
      ),
    },
    {
      header: "Cliente",
      accessor: (r) => <span className="celda-principal">{nombreCliente(r)}</span>,
    },
    {
      header: "Periodo de renta",
      accessor: (r) => <span className="historial-periodo">{textoPeriodo(r.fechaInicio, r.fechaFin)}</span>,
    },
    {
      header: "Equipos rentados",
      accessor: (r) =>
        r.equipos.length === 0 ? (
          <span className="celda-secundaria">Sin equipos</span>
        ) : (
          <ul className="historial-equipos">
            {r.equipos.map((e) => (
              <li key={e.id}>{e.numeroUnidad}</li>
            ))}
          </ul>
        ),
    },
    {
      header: <span className="sr-only">Acciones</span>,
      className: "celda-accion historial-no-imprimir",
      accessor: (r) => (
        <span className="acciones">
          <Button type="button" variant="primary" className="btn-chico" onClick={() => navigate(`/rentas/${r.id}`)}>
            Ver detalles
            <span className="material-symbols-rounded" aria-hidden="true">
              arrow_forward
            </span>
          </Button>
        </span>
      ),
    },
  ];

  return (
    <div className="equipos-estados historial-rentas">
      <div className="pagina operacion">
        <div className="historial-encabezado">
          <div className="operacion-titulo">
            <h1>Historial de rentas</h1>
            <p className="historial-no-imprimir">
              Consulta las rentas por periodo y abre el detalle de cada una.
            </p>
          </div>

          <div className="operacion-filtros-izquierda historial-filtros historial-no-imprimir">
            <div className="operacion-filtro">
              <span className="operacion-filtro-etiqueta">Fecha:</span>
              <DateRangePicker
                value={fechas}
                onChange={(campo, valor) => setFechas((prev) => ({ ...prev, [campo]: valor }))}
              />
            </div>
            <label className="operacion-filtro">
              <span className="operacion-filtro-etiqueta">Orden:</span>
              <select
                className="campo-input historial-orden"
                value={orden}
                onChange={(e) => setOrden(e.target.value as Orden)}
              >
                <option value="asc">Ascendente (más antiguas primero)</option>
                <option value="desc">Descendente (más recientes primero)</option>
              </select>
            </label>
          </div>
        </div>

        {/* Solo en la hoja impresa: qué se consultó */}
        <p className="historial-solo-impresion">
          Fechas: {textoFechas} · Orden: {orden === "asc" ? "ascendente" : "descendente"} · {visibles.length}{" "}
          {visibles.length === 1 ? "renta" : "rentas"}
          {impresoEl && ` · Impreso el ${impresoEl}`}
        </p>

        {error && <Aviso tipo="error" titulo={error} />}

        <p className="historial-conteo historial-no-imprimir" role="status">
          {cargando ? "" : `${visibles.length} ${visibles.length === 1 ? "renta" : "rentas"}`}
        </p>

        <DataTable
          columns={columnas}
          data={visibles}
          getRowKey={(r) => r.id}
          emptyMessage={cargando ? "Cargando historial…" : "No hay rentas en esas fechas."}
        />
      </div>

      <aside className="equipos-resumen historial-no-imprimir" aria-labelledby="titulo-resumen-historial">
        <div className="equipos-resumen-encabezado">
          <h2 id="titulo-resumen-historial">Resumen</h2>
        </div>
        <div className="equipos-resumen-fechas">
          <span className="material-symbols-rounded" aria-hidden="true">
            schedule
          </span>
          Este mes{resumen ? `: ${nombreMes(resumen.mes)}` : ""}
        </div>

        {errorResumen ? (
          <p className="historial-resumen-error">No fue posible cargar el resumen del mes.</p>
        ) : (
          <>
            <div className="equipos-conteo">
              <span className="equipos-conteo-numero">{resumen ? resumen.enRenta : "–"}</span>
              <span className="equipos-conteo-texto">En renta</span>
            </div>
            <div className="equipos-conteo">
              <span className="equipos-conteo-numero">{resumen ? resumen.disponibles : "–"}</span>
              <span className="equipos-conteo-texto">Disponibles</span>
            </div>
            <p className="historial-resumen-nota">
              Equipos rentados al menos un día del mes, y los que no salieron.
            </p>
          </>
        )}

        <div className="historial-reportes">
          <h3>
            <span className="material-symbols-rounded" aria-hidden="true">
              article
            </span>
            Generar reportes
          </h3>
          {/* Reportes (OHU-23): solo gerencia; al auxiliar se le explica por qué no puede */}
          <Button
            type="button"
            variant="primary"
            disabled={!puedeReportes}
            aria-describedby={puedeReportes ? undefined : "nota-reportes"}
            onClick={() => navigate("/historial-rentas/reportes/rentas")}
          >
            <span className="material-symbols-rounded" aria-hidden="true">
              newspaper
            </span>
            Reporte de rentas
          </Button>
          <Button
            type="button"
            variant="primary"
            disabled={!puedeReportes}
            aria-describedby={puedeReportes ? undefined : "nota-reportes"}
            onClick={() => navigate("/historial-rentas/reportes/equipos")}
          >
            <span className="material-symbols-rounded" aria-hidden="true">
              front_loader
            </span>
            Reporte de equipos
          </Button>
          {!puedeReportes && (
            <p id="nota-reportes" className="historial-resumen-nota">
              Solo gerencia puede generar los reportes de rentas y de equipos.
            </p>
          )}
          <Button type="button" variant="primary" onClick={imprimir} disabled={cargando || visibles.length === 0}>
            <span className="material-symbols-rounded" aria-hidden="true">
              print
            </span>
            Imprimir historial
          </Button>
          <p className="historial-resumen-nota">Imprime la tabla con las fechas y el orden elegidos.</p>
        </div>
      </aside>
    </div>
  );
}
