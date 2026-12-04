import { useEffect, useState } from "react";
import type { FormEvent } from "react";
import { useNavigate } from "react-router-dom";
import Campo from "../../../components/CampoForm";
import { Button } from "../../../components/buttons";
import { useTitulo } from "../../../hooks/useTitulo";
import { textoDias } from "../cotizacionesUtils";
import { calcularDias } from "../nueva/calculo";
import { hoyIso } from "../nueva/validacion";
import { consultarDisponibilidad, listarCategoriasPublicas } from "./solicitudesApi";
import type { CategoriaLibre, CategoriaPublica, ConsultaCliente, LineaSolicitud } from "./solicitudesTypes";
import { diaLargo, textoLinea } from "./solicitudesUtils";
import "../../../styles/cotizaciones/solicitudes.css";
import "../../../styles/cotizaciones/consulta-disponibilidad.css";

interface Resultado {
  desde: string;
  hasta: string;
  categorias: CategoriaLibre[];
}

type ErroresFechas = { desde?: string; hasta?: string };

const textoLibres = (libres: number) => `${libres} ${libres === 1 ? "libre" : "libres"}`;

export default function ConsultarDisponibilidadCliente() {
  useTitulo("Consulta disponibilidad");
  const navigate = useNavigate();
  const hoy = hoyIso();

  const [categorias, setCategorias] = useState<CategoriaPublica[]>([]);
  const [errorCategorias, setErrorCategorias] = useState(false);
  const [elegidas, setElegidas] = useState<number[]>([]);
  const [desde, setDesde] = useState("");
  const [hasta, setHasta] = useState("");
  const [errores, setErrores] = useState<ErroresFechas>({});
  const [buscando, setBuscando] = useState(false);
  const [errorBusqueda, setErrorBusqueda] = useState(false);
  const [resultado, setResultado] = useState<Resultado | null>(null);
  const [lineas, setLineas] = useState<LineaSolicitud[]>([]);

  useEffect(() => {
    listarCategoriasPublicas()
      .then(setCategorias)
      .catch(() => setErrorCategorias(true));
  }, []);

  function validar() {
    const e: ErroresFechas = {};
    if (!desde) e.desde = "Elige la fecha de entrega";
    else if (desde < hoy) e.desde = "La entrega no puede ser antes de hoy";
    if (!hasta) e.hasta = "Elige la fecha de recolección";
    else if (desde && hasta <= desde) e.hasta = "La recolección debe ser después de la entrega";
    return e;
  }

  async function buscar(e: FormEvent) {
    e.preventDefault();
    const encontrados = validar();
    setErrores(encontrados);
    if (Object.keys(encontrados).length > 0) return;

    setLineas([]);
    setErrorBusqueda(false);
    setBuscando(true);
    try {
      setResultado({ desde, hasta, categorias: await consultarDisponibilidad(desde, hasta, elegidas) });
      window.scrollTo({ top: 0 });
    } catch {
      setErrorBusqueda(true);
    } finally {
      setBuscando(false);
    }
  }

  function cambiarFechas() {
    setResultado(null);
    setLineas([]);
    window.scrollTo({ top: 0 });
  }

  const alternar = (id: number) =>
    setElegidas((actuales) => (actuales.includes(id) ? actuales.filter((x) => x !== id) : [...actuales, id]));

  const textoCategorias =
    elegidas.length === 0
      ? "Todas"
      : categorias.filter((c) => elegidas.includes(c.id)).map((c) => c.nombre).join(", ");

  if (!resultado) {
    const dias = desde && hasta > desde ? calcularDias(desde, hasta) : null;
    return (
      <form className="pagina" onSubmit={buscar} noValidate>
        <h1>Consulta disponibilidad</h1>
        <p>Elige el día de entrega y el de recolección. Es gratis: no necesitas cuenta ni instalar nada.</p>

        {(errorCategorias || errorBusqueda) && (
          <div className="aviso-error" role="alert">
            <span className="material-symbols-rounded">error</span>
            <div>
              <strong>
                {errorBusqueda ? "No se pudo consultar la disponibilidad" : "No se pudieron cargar las categorías"}
              </strong>
              <p>Intenta de nuevo en un momento o llámanos.</p>
            </div>
          </div>
        )}

        <section className="tarjeta consulta-filtros">
          <h2>Elige tus fechas</h2>

          <div className="campo">
            <span className="campo-etiqueta" id="consulta-categoria">Categoría</span>
            <details className="consulta-categorias">
              <summary className="campo-input" aria-labelledby="consulta-categoria consulta-categoria-elegida">
                <span id="consulta-categoria-elegida">{textoCategorias}</span>
                <span className="material-symbols-rounded" aria-hidden="true">expand_more</span>
              </summary>
              <fieldset>
                <legend className="sr-only">Categorías</legend>
                <label>
                  <input type="checkbox" checked={elegidas.length === 0} onChange={() => setElegidas([])} />
                  Todas
                </label>
                {categorias.map((c) => (
                  <label key={c.id}>
                    <input type="checkbox" checked={elegidas.includes(c.id)} onChange={() => alternar(c.id)} />
                    {c.nombre}
                  </label>
                ))}
              </fieldset>
            </details>
          </div>

          <div className="solicitud-fila">
            <Campo
              etiqueta="Fecha de entrega"
              type="date"
              min={hoy}
              value={desde}
              error={errores.desde}
              onChange={(v) => {
                setDesde(v);
                setErrores((actuales) => ({ ...actuales, desde: undefined }));
              }}
            />
            <Campo
              etiqueta="Fecha de recolección"
              type="date"
              min={desde || hoy}
              value={hasta}
              error={errores.hasta}
              onChange={(v) => {
                setHasta(v);
                setErrores((actuales) => ({ ...actuales, hasta: undefined }));
              }}
            />
          </div>

          {dias !== null && (
            <div className="aviso-info">
              <span className="material-symbols-rounded" aria-hidden="true">event</span>
              <p>
                <strong>
                  Son {textoDias(dias)}: del {diaLargo(desde)} al {diaLargo(hasta)}.
                </strong>
              </p>
            </div>
          )}

          <Button type="submit" disabled={buscando}>
            <span className="material-symbols-rounded" aria-hidden="true">search</span>
            {buscando ? "Buscando…" : "Buscar"}
          </Button>
        </section>

        <div className="aviso-info">
          <span className="material-symbols-rounded" aria-hidden="true">info</span>
          <div>
            <strong>Consultar disponibilidad no aparta el equipo</strong>
            <p>Para rentarlo, incluye las categorías que necesitas y pide una cotización desde los resultados.</p>
          </div>
        </div>
      </form>
    );
  }

  const conLibres = resultado.categorias.some((c) => c.libres > 0);
  const libresDe = (id: number) => resultado.categorias.find((c) => c.categoriaId === id)?.libres ?? 0;
  const incluida = (id: number) => lineas.some((l) => l.categoriaId === id);

  const incluir = (c: CategoriaLibre) =>
    setLineas((actuales) => [...actuales, { categoriaId: c.categoriaId, categoria: c.categoria, cantidad: 1 }]);
  const cambiarCantidad = (id: number, cantidad: number) =>
    setLineas((actuales) => actuales.map((l) => (l.categoriaId === id ? { ...l, cantidad } : l)));
  const quitar = (id: number) => setLineas((actuales) => actuales.filter((l) => l.categoriaId !== id));

  const solicitar = () => {
    const consulta: ConsultaCliente = { lineas, desde: resultado.desde, hasta: resultado.hasta };
    navigate("/solicitud", { state: consulta });
  };

  return (
    <div className="pagina">
      <h1>Equipos disponibles en tus fechas</h1>
      <p>Cuántos equipos de cada categoría puedes rentar. Incluye los que necesitas en tu cotización.</p>

      <section className="tarjeta consulta-fechas">
        <div>
          <span>Entrega</span>
          <strong>{diaLargo(resultado.desde)}</strong>
        </div>
        <div>
          <span>Recolección</span>
          <strong>{diaLargo(resultado.hasta)}</strong>
        </div>
        <div>
          <span>Duración</span>
          <strong>{textoDias(calcularDias(resultado.desde, resultado.hasta) ?? 0)}</strong>
        </div>
        <Button type="button" variant="secondary" onClick={cambiarFechas}>
          <span className="material-symbols-rounded" aria-hidden="true">edit</span>
          Cambiar fechas
        </Button>
      </section>

      {conLibres ? (
        <div className="consulta-cuerpo">
          <div className="consulta-resultados">
            {resultado.categorias.map((c) => (
              <section key={c.categoriaId} className={"tarjeta consulta-categoria" + (c.libres === 0 ? " sin-libres" : "")}>
                <h2>{c.categoria}</h2>
                <p className="consulta-libres">
                  <strong>{c.libres}</strong>
                  <span>{c.libres === 0 ? "Ninguno libre en esas fechas" : `${c.libres === 1 ? "libre" : "libres"} en tus fechas`}</span>
                </p>
                {c.libres > 0 &&
                  (incluida(c.categoriaId) ? (
                    <Button type="button" variant="secondary" disabled>
                      <span className="material-symbols-rounded" aria-hidden="true">check</span>
                      Incluida en la cotización
                    </Button>
                  ) : (
                    <Button type="button" onClick={() => incluir(c)}>
                      Incluir en la cotización
                    </Button>
                  ))}
              </section>
            ))}
          </div>

          <aside className="tarjeta consulta-cotizacion">
            <h2>Tu cotización</h2>
            {lineas.length === 0 && <p>Todavía no incluyes ninguna categoría.</p>}
            {lineas.map((l) => {
              const libres = libresDe(l.categoriaId);
              return (
                <div key={l.categoriaId} className="consulta-linea">
                  <div>
                    <strong>{textoLinea(l)}</strong>
                    <span>{textoLibres(libres)} en tus fechas</span>
                  </div>
                  <div className="consulta-cantidad">
                    <button type="button" aria-label={`Uno menos de ${l.categoria}`} disabled={l.cantidad <= 1}
                      onClick={() => cambiarCantidad(l.categoriaId, l.cantidad - 1)}>
                      −
                    </button>
                    <span aria-live="polite">{l.cantidad}</span>
                    <button type="button" aria-label={`Uno más de ${l.categoria}`} disabled={l.cantidad >= libres}
                      onClick={() => cambiarCantidad(l.categoriaId, l.cantidad + 1)}>
                      +
                    </button>
                    <button type="button" className="solicitud-enlace" aria-label={`Quitar ${l.categoria}`}
                      onClick={() => quitar(l.categoriaId)}>
                      Quitar
                    </button>
                  </div>
                </div>
              );
            })}
            {lineas.length > 0 && (
              <Button type="button" onClick={solicitar}>
                Solicitar cotización
                <span className="material-symbols-rounded" aria-hidden="true">arrow_forward</span>
              </Button>
            )}
            <p className="nota">Incluir una categoría no aparta el equipo. El precio te lo manda la oficina en la cotización.</p>
          </aside>
        </div>
      ) : (
        <div className="aviso-info" role="status">
          <span className="material-symbols-rounded" aria-hidden="true">event_busy</span>
          <div>
            <strong>No hay equipos disponibles en esas fechas</strong>
            <p>Prueba con otras fechas o llámanos.</p>
          </div>
        </div>
      )}

      <div className="aviso-info">
        <span className="material-symbols-rounded" aria-hidden="true">info</span>
        <div>
          <strong>Consultar o incluir una categoría no aparta el equipo</strong>
          <p>La cantidad puede cambiar si alguien más renta antes; se confirma en tu cotización.</p>
        </div>
      </div>
    </div>
  );
}
