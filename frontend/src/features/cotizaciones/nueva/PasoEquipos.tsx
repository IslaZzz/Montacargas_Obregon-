import { useEffect, useMemo, useState } from "react";
import { Button } from "../../../components/buttons";
import { formatoFechaHora } from "../../../utils/formato";
import { textoDias } from "../cotizacionesUtils";
import { listarEquiposEnRenta, listarEquiposOperativos } from "./nuevaCotizacionApi";
import type { BorradorCotizacion, EquipoCatalogo, PedidoSolicitud } from "./nuevaCotizacionTypes";
import { aCentavos, calcularDias, calcularTotales, enPesos, fechaHoraIso, importeCentavos } from "./calculo";
import "../../../styles/cotizaciones/solicitudes-bandeja.css";

interface Props {
  borrador: BorradorCotizacion;
  cambiar: (cambios: Partial<BorradorCotizacion>) => void;
}

const TODAS = "Todas";

function useEquiposOperativos(desde: string, hasta: string) {
  const [equipos, setEquipos] = useState<EquipoCatalogo[]>([]);
  const [enRenta, setEnRenta] = useState<Set<number>>(new Set());
  const [estado, setEstado] = useState<"cargando" | "listo" | "error">("cargando");

  useEffect(() => {
    let vigente = true;
    Promise.all([listarEquiposOperativos(), listarEquiposEnRenta(desde, hasta)])
      .then(([lista, ocupados]) => {
        if (!vigente) return;
        setEquipos(lista);
        setEnRenta(new Set(ocupados));
        setEstado("listo");
      })
      .catch(() => vigente && setEstado("error"));
    return () => {
      vigente = false;
    };
  }, [desde, hasta]);

  return { equipos, enRenta, estado };
}

const tarifaPorDia = (e: EquipoCatalogo) => enPesos(aCentavos(e.modelo.tarifaDia));

// Lo que pidió el cliente y cuántos van elegidos de cada categoría
function PedidoDeLaSolicitud({ pedido, elegidos }: { pedido: PedidoSolicitud; elegidos: EquipoCatalogo[] }) {
  return (
    <div className="nc-pedido">
      <strong>Pedido en {pedido.folio}</strong>
      <span className="nc-secundario">Elige las unidades de cada categoría.</span>
      <ul>
        {pedido.equipos.map((p) => {
          const n = elegidos.filter((e) => e.modelo.categoria === p.categoria).length;
          return (
            <li key={p.categoria}>
              <span>{p.categoria} × {p.cantidad}</span>
              <span className={"nc-pedido-estado" + (n >= p.cantidad ? " nc-pedido-completo" : "")}>
                {n === 0 ? "Falta elegir" : `${n} de ${p.cantidad} elegidos`}
              </span>
            </li>
          );
        })}
      </ul>
    </div>
  );
}

export default function PasoEquipos({ borrador, cambiar }: Props) {
  const { equipos, enRenta, estado } = useEquiposOperativos(borrador.fechaEntrega, borrador.fechaRecoleccion);
  const [categoria, setCategoria] = useState(TODAS);
  const pedido = borrador.pedido;

  const libres = useMemo(() => equipos.filter((e) => !enRenta.has(e.id)), [equipos, enRenta]);
  // Con solicitud, solo se ofrecen las categorías que pidió el cliente
  const ofrecidos = useMemo(
    () => (pedido ? libres.filter((e) => pedido.equipos.some((p) => p.categoria === e.modelo.categoria)) : libres),
    [libres, pedido],
  );
  const categorias = useMemo(() => [TODAS, ...new Set(ofrecidos.map((e) => e.modelo.categoria))], [ofrecidos]);
  const visibles = categoria === TODAS ? ofrecidos : ofrecidos.filter((e) => e.modelo.categoria === categoria);
  const elegidos = new Set(borrador.equipos.map((e) => e.id));

  const dias = calcularDias(borrador.fechaEntrega, borrador.fechaRecoleccion) ?? 0;
  const importes = borrador.equipos.map((e) => importeCentavos(dias, e.modelo.tarifaDia));
  const { subtotal } = calcularTotales(importes);

  const agregar = (equipo: EquipoCatalogo) => cambiar({ equipos: [...borrador.equipos, equipo] });
  const quitar = (id: number) => cambiar({ equipos: borrador.equipos.filter((e) => e.id !== id) });

  return (
    <div className="secciones">
      <section className="tarjeta nc-disponibles">
        <h2>Equipos disponibles</h2>
        <p>
          {pedido && `Solicitud ${pedido.folio}. `}
          Del {formatoFechaHora(fechaHoraIso(borrador.fechaEntrega, borrador.horaEntrega))} al{" "}
          {formatoFechaHora(fechaHoraIso(borrador.fechaRecoleccion, borrador.horaRecoleccion))} ({textoDias(dias)}).
        </p>

        <div className="filters-row" role="group" aria-label="Filtrar por categoría">
          {categorias.map((c) => (
            <button key={c} type="button" aria-pressed={categoria === c}
              className={categoria === c ? "filter-chip active" : "filter-chip"} onClick={() => setCategoria(c)}>
              {c}
            </button>
          ))}
        </div>

        {estado === "cargando" && <p>Cargando equipos…</p>}
        {estado === "error" && <p className="campo-error" role="alert">No se pudieron cargar los equipos.</p>}
        {estado === "listo" && visibles.length === 0 && <p>No hay equipos disponibles en esta categoría.</p>}

        <ul className="nc-lista-equipos">
          {visibles.map((e) => (
            <li key={e.id}>
              <span>
                <strong>{e.numeroUnidad} · {e.modelo.nombre}</strong>
                <span className="nc-secundario">{e.modelo.categoria} · {e.modelo.marca} {e.modelo.codigo}</span>
              </span>
              <span className="nc-tarifa">
                <span className="nc-secundario">Tarifa vigente</span>
                {tarifaPorDia(e)} por día
              </span>
              <Button type="button" variant={elegidos.has(e.id) ? "secondary" : "primary"}
                disabled={elegidos.has(e.id)} onClick={() => agregar(e)}>
                {elegidos.has(e.id) ? "Agregado" : "Agregar"}
              </Button>
            </li>
          ))}
        </ul>
      </section>

      <section className="tarjeta">
        <h2>En esta cotización ({borrador.equipos.length})</h2>
        {pedido && <PedidoDeLaSolicitud pedido={pedido} elegidos={borrador.equipos} />}
        {borrador.equipos.length === 0 && <p>Todavía no agregas equipos.</p>}
        {borrador.equipos.map((e, i) => (
          <div key={e.id} className="equipo-cotizado nc-equipo-elegido">
            <div>
              <strong>{e.numeroUnidad} · {e.modelo.nombre}</strong>
              <span>{textoDias(dias)} × {tarifaPorDia(e)} = {enPesos(importes[i])}</span>
              {enRenta.has(e.id) && (
                <span className="equipo-aviso equipo-bloqueado">
                  <span className="material-symbols-rounded" aria-hidden="true">lock</span>
                  Bloqueado: ya lo apartó otro contrato en estas fechas
                </span>
              )}
            </div>
            <Button type="button" variant="tertiary" onClick={() => quitar(e.id)}
              aria-label={`Quitar ${e.numeroUnidad}`}>
              Quitar
            </Button>
          </div>
        ))}
        {borrador.equipos.length > 0 && (
          <div className="totales-fila totales-total">
            <span>Subtotal de equipos</span>
            <strong>{enPesos(subtotal)}</strong>
          </div>
        )}
      </section>
    </div>
  );
}