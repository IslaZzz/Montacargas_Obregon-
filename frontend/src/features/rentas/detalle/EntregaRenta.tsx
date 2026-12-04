import { useState } from "react";
import { Button } from "../../../components/buttons";
import Campo from "../../../components/CampoForm";
import Modal from "../../../components/Modal";
import { ErrorApi } from "../../../services/apiClient";
import { formatoHora } from "../../../utils/fechas";
import { confirmarEntrega } from "./detalleApi";
import type { DetalleRenta } from "./detalleTypes";
import { diaAnterior, diaDe, diaLargo, diaMes, horaActual, horaDe, hoyTexto } from "./detalleUtils";

interface Props {
  detalle: DetalleRenta;
  onActualizada: (detalle: DetalleRenta, titulo: string, texto: string) => void;
}

/**
 * Bloque de la entrega dentro del detalle de una renta programada.
 * La renta nace con la hora prevista en la cotización; días antes, la oficina la confirma con el cliente.
 * Solo se muestra mientras no esté confirmada: después aparece la carta responsiva.
 */
export default function EntregaRenta({ detalle, onActualizada }: Props) {
  const [modalAbierto, setModalAbierto] = useState(false);
  const prevista = detalle.entregaDesde;

  function guardada(nuevo: DetalleRenta) {
    setModalAbierto(false);
    onActualizada(nuevo, "Entrega confirmada", "Ya puedes generar la carta responsiva.");
  }

  return (
    <section className="recoleccion recoleccion-pendiente">
      <h2 className="recoleccion-titulo">
        <span className="material-symbols-rounded" aria-hidden="true">event_busy</span>
        Falta confirmar la entrega
      </h2>
      <p className="recoleccion-texto">
        Prevista para el {diaLargo(prevista ?? detalle.fechaInicio).toLowerCase()}
        {prevista && `, a las ${formatoHora(prevista)}`}.
      </p>
      <p className="recoleccion-ayuda">
        Acuerda con el cliente el día y la hora. La carta responsiva se genera después de confirmar.
      </p>
      <Button type="button" variant="primary" className="recoleccion-boton" onClick={() => setModalAbierto(true)}>
        <span className="material-symbols-rounded" aria-hidden="true">event_available</span>
        Confirmar fecha y hora
      </Button>
      {modalAbierto && (
        <ModalEntrega detalle={detalle} onCerrar={() => setModalAbierto(false)} onGuardada={guardada} />
      )}
    </section>
  );
}

// Un día antes del fin, para que el cliente use el equipo al menos un día; en una renta de un día, ese día
function ultimoDiaDeEntrega(d: DetalleRenta) {
  const anterior = diaAnterior(d.fechaFin);
  return anterior < d.fechaInicio ? d.fechaInicio : anterior;
}

interface ModalProps {
  detalle: DetalleRenta;
  onCerrar: () => void;
  onGuardada: (detalle: DetalleRenta) => void;
}

// Fecha y rango de horas de la entrega
function ModalEntrega({ detalle, onCerrar, onGuardada }: ModalProps) {
  const hoy = hoyTexto();
  const prevista = detalle.entregaDesde;
  const primerDia = detalle.fechaInicio > hoy ? detalle.fechaInicio : hoy;
  const ultimoDia = ultimoDiaDeEntrega(detalle);

  const [dia, setDia] = useState(() => {
    const propuesto = prevista ? diaDe(prevista) : detalle.fechaInicio;
    return propuesto >= primerDia ? propuesto : primerDia;
  });
  // Propone la hora de la cotización; si es hoy y esa hora ya pasó, la siguiente hora completa
  const [desde, setDesde] = useState(() => horaPropuesta(dia, prevista ? horaDe(prevista) : "08:00", hoy));
  const [hasta, setHasta] = useState(() => dosHorasDespues(desde));

  const [guardando, setGuardando] = useState(false);
  const [error, setError] = useState("");

  const sinDias = primerDia > ultimoDia;
  const antesDeLaCotizacion = dia !== "" && dia < detalle.fechaInicio;
  const fechaPasada = dia !== "" && !antesDeLaCotizacion && dia < hoy;
  const despuesDelLimite = dia !== "" && dia > ultimoDia;
  const horaPasada = dia === hoy && desde !== "" && desde <= horaActual();
  const horasAlReves = desde !== "" && hasta !== "" && hasta <= desde;
  const despuesDeLoPrevisto = dia !== "" && dia > detalle.fechaInicio && !despuesDelLimite;
  const valido =
    dia !== "" &&
    desde !== "" &&
    hasta !== "" &&
    !antesDeLaCotizacion &&
    !fechaPasada &&
    !despuesDelLimite &&
    !horaPasada &&
    !horasAlReves;

  let errorFecha: string | undefined;
  if (antesDeLaCotizacion) errorFecha = `No puede ser antes del ${diaMes(detalle.fechaInicio)}, el día de la cotización.`;
  else if (fechaPasada) errorFecha = "Esa fecha ya pasó. Elige una a partir de hoy.";
  else if (despuesDelLimite) errorFecha = `Debe ser a más tardar el ${diaMes(ultimoDia)}, un día antes del fin de la renta.`;

  async function guardar() {
    if (!valido) return;
    setGuardando(true);
    setError("");
    try {
      const nuevo = await confirmarEntrega(detalle.id, {
        desde: `${dia}T${desde}:00`,
        hasta: `${dia}T${hasta}:00`,
      });
      onGuardada(nuevo);
    } catch (err) {
      setError(err instanceof ErrorApi ? err.message : "No fue posible guardar. Revisa tu conexión.");
    } finally {
      setGuardando(false);
    }
  }

  function cerrar() {
    if (!guardando) onCerrar();
  }

  return (
    <Modal
      abierto
      titulo="Confirmar entrega"
      subtitulo={`Renta ${detalle.folio}, ${detalle.cliente}`}
      onCerrar={cerrar}
      acciones={
        <>
          <Button type="button" variant="tertiary" onClick={cerrar} disabled={guardando}>
            Cancelar
          </Button>
          <Button type="button" variant="primary" onClick={guardar} disabled={!valido || guardando || sinDias}>
            <span className="material-symbols-rounded" aria-hidden="true">event_available</span>
            {guardando ? "Guardando…" : "Confirmar entrega"}
          </Button>
        </>
      }
    >
      <div className="recoleccion-modal">
        {sinDias ? (
          <p className="campo-error" role="alert">
            Ya no hay días para entregar dentro de la renta. Habla con Comercial.
          </p>
        ) : (
          <>
            <Campo
              etiqueta="Fecha"
              type="date"
              min={primerDia}
              max={ultimoDia}
              value={dia}
              error={errorFecha}
              onChange={setDia}
            />
            <div className="recoleccion-modal-horas">
              <Campo
                etiqueta="Desde"
                type="time"
                value={desde}
                error={horaPasada ? "Esa hora ya pasó." : undefined}
                onChange={setDesde}
              />
              <Campo
                etiqueta="Hasta"
                type="time"
                value={hasta}
                error={horasAlReves ? "Debe ser después de la hora de inicio." : undefined}
                onChange={setHasta}
              />
            </div>

            {despuesDeLoPrevisto && (
              <div className="recoleccion-modal-aviso" role="status">
                <span className="material-symbols-rounded" aria-hidden="true">info</span>
                <div>
                  <strong>Después de lo previsto</strong>
                  <span>Se cobra el periodo completo de la renta, desde el {diaMes(detalle.fechaInicio)}.</span>
                </div>
              </div>
            )}

            <p className="recoleccion-ayuda">
              La entrega queda por asignar en Traslados cuando los equipos pasen su revisión de salida.
            </p>
          </>
        )}

        {error && (
          <p className="campo-error" role="alert">
            {error}
          </p>
        )}
      </div>
    </Modal>
  );
}

// "12:10" de hoy con la cotización a las "08:00" → "13:00"
function horaPropuesta(dia: string, hora: string, hoy: string) {
  if (dia !== hoy || hora > horaActual()) return hora;
  const siguiente = new Date().getHours() + 1;
  return siguiente > 23 ? "23:00" : `${String(siguiente).padStart(2, "0")}:00`;
}

// "16:00" a "18:00"; no pasa de las 23:59
function dosHorasDespues(hora: string) {
  const [h, m] = hora.split(":").map(Number);
  if (h >= 22) return "23:59";
  return `${String(h + 2).padStart(2, "0")}:${String(m).padStart(2, "0")}`;
}