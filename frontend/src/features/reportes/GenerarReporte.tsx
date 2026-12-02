import { useEffect, useRef, useState } from "react";
import { Link, Navigate, useParams } from "react-router-dom";
import Aviso from "../../components/Aviso";
import { Button } from "../../components/buttons";
import { useTitulo } from "../../hooks/useTitulo";
import { listarCategorias } from "../categorias/categoriasApi";
import type { Categoria } from "../categorias/categoriasApi";
import { rolCorto } from "../sesion/sesionUtils";
import { useSesion } from "../sesion/useSesion";
import type { Atajo, Rango, TipoReporte } from "./reportesUtils";
import { TITULO_REPORTE, errorDeRango, rangoDeAtajo, textoRango, urlPdfReporte } from "./reportesUtils";
import "../../styles/reportes/reportes.css";

const ATAJOS: { valor: Atajo; texto: (anio: number) => string }[] = [
  { valor: "mes", texto: () => "Este mes" },
  { valor: "bimestre", texto: () => "Bimestral" },
  { valor: "anio", texto: (anio) => String(anio) },
];

/**
 * Generar reporte de rentas o de equipos (OHU-23): /historial-rentas/reportes/rentas y …/equipos.
 * Solo gerencia (la ruta va dentro de RutaGerencia). El PDF lo arma el backend; aquí se ve, se descarga o se imprime.
 */
export default function GenerarReporte() {
  const { tipo } = useParams();
  const { sesion } = useSesion();
  const valido = tipo === "rentas" || tipo === "equipos";
  useTitulo(valido ? TITULO_REPORTE[tipo] : "Reportes");

  const [hoy] = useState(() => new Date());
  const [atajo, setAtajo] = useState<Atajo | null>("mes");
  const [rango, setRango] = useState<Rango>(() => rangoDeAtajo("mes", hoy));
  const [categorias, setCategorias] = useState<Categoria[]>([]);
  const [categoriaId, setCategoriaId] = useState("");
  const visor = useRef<HTMLIFrameElement>(null);

  useEffect(() => {
    if (tipo !== "equipos") return;
    listarCategorias()
      .then(setCategorias)
      .catch(() => setCategorias([]));
  }, [tipo]);

  if (!valido) return <Navigate to="/historial-rentas" replace />;
  const tipoReporte: TipoReporte = tipo;

  const error = errorDeRango(rango);
  const pdf = error ? "" : urlPdfReporte(tipoReporte, rango, categoriaId);
  const nombreArchivo = `Reporte_${tipoReporte === "rentas" ? "Rentas" : "Equipos"}.pdf`;

  function elegirAtajo(valor: Atajo) {
    setAtajo(valor);
    setRango(rangoDeAtajo(valor, hoy));
  }

  function cambiarFecha(campo: keyof Rango, valor: string) {
    setAtajo(null);
    setRango((r) => ({ ...r, [campo]: valor }));
  }

  function limpiar() {
    elegirAtajo("mes");
    setCategoriaId("");
  }

  return (
    <div className="pagina reporte">
      <div className="reporte-encabezado">
        <div>
          <h1>{TITULO_REPORTE[tipoReporte]}</h1>
          <p>Selecciona un rango de fechas para el reporte.</p>
        </div>
        <Link to="/historial-rentas" className="btn btn-secondary reporte-volver">
          <span className="material-symbols-rounded" aria-hidden="true">
            arrow_back
          </span>
          Volver al historial
        </Link>
      </div>

      <div className="reporte-cuerpo">
        <section className="reporte-visor" aria-label="Vista previa del reporte">
          <div className="reporte-visor-barra">
            <span className="material-symbols-rounded" aria-hidden="true">
              picture_as_pdf
            </span>
            {nombreArchivo}
            {pdf && (
              <a href={pdf} target="_blank" rel="noopener noreferrer" className="reporte-visor-abrir">
                Abrir en otra pestaña
                <span className="material-symbols-rounded" aria-hidden="true">
                  open_in_new
                </span>
              </a>
            )}
          </div>
          {pdf ? (
            // key: al cambiar un filtro se vuelve a pedir el PDF
            <iframe key={pdf} ref={visor} src={`${pdf}#navpanes=0&view=FitH`} title={TITULO_REPORTE[tipoReporte]} />
          ) : (
            <div className="reporte-visor-vacio">
              <Aviso tipo="error" titulo={error} />
            </div>
          )}
        </section>

        <aside className="reporte-filtros" aria-labelledby="titulo-filtros-reporte">
          <h2 id="titulo-filtros-reporte">Selección de filtros</h2>

          <div className="reporte-filtros-cuerpo">
            <div className="reporte-atajos" role="group" aria-label="Filtrar por">
              <span className="reporte-etiqueta">Filtrar por:</span>
              {ATAJOS.map((a) => (
                <button
                  key={a.valor}
                  type="button"
                  className={`reporte-atajo${atajo === a.valor ? " activo" : ""}`}
                  aria-pressed={atajo === a.valor}
                  onClick={() => elegirAtajo(a.valor)}
                >
                  {a.texto(hoy.getFullYear())}
                </button>
              ))}
            </div>

            <div className="reporte-fechas">
              <label>
                <span className="reporte-etiqueta">Desde</span>
                <input
                  type="date"
                  className="campo-input"
                  value={rango.desde}
                  max={rango.hasta || undefined}
                  onChange={(e) => cambiarFecha("desde", e.target.value)}
                />
              </label>
              <label>
                <span className="reporte-etiqueta">Hasta</span>
                <input
                  type="date"
                  className="campo-input"
                  value={rango.hasta}
                  min={rango.desde || undefined}
                  onChange={(e) => cambiarFecha("hasta", e.target.value)}
                />
              </label>
              <button type="button" className="reporte-limpiar" onClick={limpiar} aria-label="Limpiar filtros">
                <span className="material-symbols-rounded" aria-hidden="true">
                  close
                </span>
              </button>
            </div>

            {tipoReporte === "equipos" && (
              <label className="reporte-categoria">
                <span className="material-symbols-rounded" aria-hidden="true">
                  category
                </span>
                <span className="reporte-etiqueta">Categoría:</span>
                <select className="campo-input" value={categoriaId} onChange={(e) => setCategoriaId(e.target.value)}>
                  <option value="">Todas</option>
                  {categorias.map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.nombre}
                    </option>
                  ))}
                </select>
              </label>
            )}

            <dl className="reporte-datos">
              <div>
                <span className="material-symbols-rounded" aria-hidden="true">
                  description
                </span>
                <dt>Rango de fechas:</dt>
                <dd>{error ? "Sin rango válido" : textoRango(rango)}</dd>
              </div>
              <div>
                <span className="material-symbols-rounded" aria-hidden="true">
                  person
                </span>
                <dt>Generada por</dt>
                <dd>{sesion ? `${sesion.nombre} · ${rolCorto(sesion.rol)}` : "—"}</dd>
              </div>
            </dl>

            <div className="reporte-acciones">
              <a
                className={`btn btn-primary${pdf ? "" : " deshabilitado"}`}
                href={pdf ? urlPdfReporte(tipoReporte, rango, categoriaId, true) : undefined}
                aria-disabled={!pdf}
              >
                <span className="material-symbols-rounded" aria-hidden="true">
                  download
                </span>
                Descargar
              </a>
              <Button
                type="button"
                variant="secondary"
                disabled={!pdf}
                onClick={() => visor.current?.contentWindow?.print()}
              >
                <span className="material-symbols-rounded" aria-hidden="true">
                  print
                </span>
                Imprimir
              </Button>
            </div>
          </div>
        </aside>
      </div>
    </div>
  );
}
