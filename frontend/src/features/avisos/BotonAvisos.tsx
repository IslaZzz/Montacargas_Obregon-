import { useEffect, useRef, useState } from "react";
import type { ReactNode } from "react";
import { Link } from "react-router-dom";
import type { ApartadoProximo, AvisoDescuento } from "./avisosTypes";
import {
  accionCarta,
  claveAviso,
  nombreCarta,
  rutaCarta,
  textoInicio,
  unidades,
} from "./avisosUtils";
import { useApartadosProximos } from "./useApartadosProximos";
import { useAvisosDescuento } from "./useAvisosDescuento";
import { useAvisosOperacion } from "./useAvisosOperacion";
import { useAvisosSolicitudes } from "./useAvisosSolicitudes";
import ItemAvisoOperacion from "./ItemAvisoOperacion";
import ItemAvisoSolicitud from "./ItemAvisoSolicitud";
import ItemRecoleccionProxima from "./ItemRecoleccionProxima";
import { claveRecoleccion, useRecoleccionesProximas } from "./useRecoleccionesProximas";
import "../../styles/apartados/panel-avisos.css";

interface ItemAvisoProps {
  aviso: ApartadoProximo;
  nuevo: boolean;
  onIr: () => void; // Cierra la lista al ir a la carta
}

function ItemAviso({ aviso, nuevo, onIr }: ItemAvisoProps) {
  const accion = accionCarta(aviso);
  const inicio = textoInicio(aviso).replace(",", ""); // "Inicia mañana jue 8 oct"
  return (
    <li className={`panel-aviso${nuevo ? " panel-aviso-nuevo" : ""}`}>
      <span
        className="panel-aviso-icono material-symbols-rounded"
        aria-hidden="true"
      >
        event_upcoming
      </span>
      <div className="panel-aviso-cuerpo">
        <p className="panel-aviso-titulo">
          Apartado próximo: Renta {aviso.folio}
          {nuevo && <span className="avisos-oculto"> (nuevo)</span>}
        </p>
        <p>
          {aviso.cliente}
          {aviso.equipos.length > 0 && `, ${unidades(aviso)}`}
        </p>
        <p>
          {inicio}, carta {nombreCarta(aviso).toLowerCase()}
        </p>
        <Link
          to={rutaCarta(aviso)}
          className="panel-aviso-accion"
          onClick={onIr}
        >
          {accion.texto}
          <span className="material-symbols-rounded" aria-hidden="true">
            arrow_forward
          </span>
        </Link>
      </div>
    </li>
  );
}

interface ItemAvisoDescuentoProps {
  aviso: AvisoDescuento;
  onIr: () => void; // Cierra la lista al ir a la cotización
}

// Respuesta de gerencia a un descuento: autorizado o rechazado
function ItemAvisoDescuento({ aviso, onIr }: ItemAvisoDescuentoProps) {
  const autorizado = aviso.resultado === "AUTORIZADA";
  const nuevo = !aviso.leido;
  return (
    <li className={`panel-aviso${nuevo ? " panel-aviso-nuevo" : ""}`}>
      <span
        className="panel-aviso-icono material-symbols-rounded"
        aria-hidden="true"
      >
        {autorizado ? "check_circle" : "cancel"}
      </span>
      <div className="panel-aviso-cuerpo">
        <p className="panel-aviso-titulo">
          {autorizado ? "Descuento autorizado" : "Descuento rechazado"}:
          Cotización {aviso.folio}
          {nuevo && <span className="avisos-oculto"> (nuevo)</span>}
        </p>
        <p>{aviso.cliente}</p>
        <p>
          {aviso.respondidaPor}
          {aviso.comentario
            ? `: «${aviso.comentario}»`
            : autorizado
              ? " lo autorizó"
              : " lo rechazó"}
        </p>
        <Link
          to={`/cotizaciones/${aviso.cotizacionId}`}
          className="panel-aviso-accion"
          onClick={onIr}
        >
          Ver cotización
          <span className="material-symbols-rounded" aria-hidden="true">
            arrow_forward
          </span>
        </Link>
      </div>
    </li>
  );
}

// Los avisos sin leer van arriba; dentro de cada grupo se respeta el orden por tipo
function sinLeerPrimero(items: { nuevo: boolean; elemento: ReactNode }[]) {
  return [...items.filter((i) => i.nuevo), ...items.filter((i) => !i.nuevo)].map((i) => i.elemento);
}

// Botón "Avisos" del encabezado con la lista desplegable
export default function BotonAvisos() {
  const { apartados, error, noLeidos, marcarComoLeidos } =
    useApartadosProximos();
  const descuentos = useAvisosDescuento();
  const operacion = useAvisosOperacion();
  const recolecciones = useRecoleccionesProximas();
  const solicitudes = useAvisosSolicitudes();
  const [abierto, setAbierto] = useState(false);
  const contenedor = useRef<HTMLDivElement>(null);

  // Se cierra al tocar fuera o con Escape
  useEffect(() => {
    if (!abierto) return;
    const alTocar = (e: MouseEvent) => {
      if (!contenedor.current?.contains(e.target as Node)) setAbierto(false);
    };
    const alTeclear = (e: KeyboardEvent) => {
      if (e.key === "Escape") setAbierto(false);
    };
    document.addEventListener("mousedown", alTocar);
    document.addEventListener("keydown", alTeclear);
    return () => {
      document.removeEventListener("mousedown", alTocar);
      document.removeEventListener("keydown", alTeclear);
    };
  }, [abierto]);

  const nuevos = new Set(noLeidos.map(claveAviso));
  const cantidad =
    noLeidos.length +
    descuentos.noLeidos +
    operacion.noLeidos +
    recolecciones.noLeidos +
    solicitudes.noLeidos;

  const marcarTodos = () => {
    marcarComoLeidos();
    descuentos.marcarComoLeidos();
    operacion.marcarComoLeidos();
    recolecciones.marcarComoLeidos();
    solicitudes.marcarComoLeidos();
  };

  return (
    <div className="avisos-contenedor" ref={contenedor}>
      <button
        type="button"
        className="encabezado-btn"
        aria-expanded={abierto}
        aria-controls="panel-avisos"
        aria-label={cantidad > 0 ? `Avisos, ${cantidad} sin leer` : "Avisos"}
        onClick={() => setAbierto(!abierto)}
      >
        <span className="avisos-campana">
          <span className="material-symbols-rounded" aria-hidden="true">
            {cantidad > 0 ? "notification_important" : "notifications"}
          </span>
          {cantidad > 0 && (
            <span className="avisos-contador" aria-hidden="true">
              {cantidad > 9 ? "9+" : cantidad}
            </span>
          )}
        </span>
        <span className="encabezado-texto">Avisos</span>
      </button>

      {abierto && (
        <section id="panel-avisos" className="panel-avisos" aria-label="Avisos">
          <header className="panel-avisos-encabezado">
            <h2>Avisos</h2>
            <button
              type="button"
              className="panel-avisos-marcar"
              onClick={marcarTodos}
              disabled={cantidad === 0}
            >
              Marcar como leídos
            </button>
          </header>

          {error && apartados === null ? (
            <p className="panel-avisos-mensaje">
              No se pudieron cargar los avisos.
            </p>
          ) : apartados === null ? (
            <p className="panel-avisos-mensaje">Cargando avisos…</p>
          ) : apartados.length === 0 &&
            descuentos.avisos.length === 0 &&
            operacion.avisos.length === 0 &&
            recolecciones.recolecciones.length === 0 &&
            solicitudes.avisos.length === 0 ? (
            <p className="panel-avisos-mensaje">
              <span className="material-symbols-rounded" aria-hidden="true">
                check_circle
              </span>
              Todo listo: no hay avisos pendientes.
            </p>
          ) : (
            <ul className="panel-avisos-lista">
              {sinLeerPrimero([
                ...solicitudes.avisos.map((s) => ({
                  nuevo: solicitudes.esNuevo(s.id),
                  elemento: (
                    <ItemAvisoSolicitud
                      key={`solicitud-${s.id}`}
                      solicitud={s}
                      nuevo={solicitudes.esNuevo(s.id)}
                      onIr={() => {
                        solicitudes.marcarLeido(s.id);
                        setAbierto(false);
                      }}
                    />
                  ),
                })),
                ...recolecciones.recolecciones.map((r) => ({
                  nuevo: recolecciones.nuevas.has(claveRecoleccion(r)),
                  elemento: (
                    <ItemRecoleccionProxima
                      key={`recoleccion-${r.rentaId}`}
                      recoleccion={r}
                      nuevo={recolecciones.nuevas.has(claveRecoleccion(r))}
                      onIr={() => setAbierto(false)}
                    />
                  ),
                })),
                ...operacion.avisos.map((a) => ({
                  nuevo: !a.leido,
                  elemento: (
                    <ItemAvisoOperacion
                      key={`operacion-${a.id}`}
                      aviso={a}
                      onIr={() => {
                        operacion.marcarLeido(a.id);
                        setAbierto(false);
                      }}
                    />
                  ),
                })),
                ...descuentos.avisos.map((a) => ({
                  nuevo: !a.leido,
                  elemento: (
                    <ItemAvisoDescuento
                      key={`descuento-${a.id}`}
                      aviso={a}
                      onIr={() => {
                        descuentos.marcarLeido(a.id);
                        setAbierto(false);
                      }}
                    />
                  ),
                })),
                ...apartados.map((a) => ({
                  nuevo: nuevos.has(claveAviso(a)),
                  elemento: (
                    <ItemAviso
                      key={a.rentaId}
                      aviso={a}
                      nuevo={nuevos.has(claveAviso(a))}
                      onIr={() => setAbierto(false)}
                    />
                  ),
                })),
              ])}
            </ul>
          )}

          <Link
            to="/apartados-proximos"
            className="panel-avisos-todos"
            onClick={() => setAbierto(false)}
          >
            Ver todos los apartados próximos
            <span className="material-symbols-rounded" aria-hidden="true">
              arrow_forward
            </span>
          </Link>
        </section>
      )}
    </div>
  );
}