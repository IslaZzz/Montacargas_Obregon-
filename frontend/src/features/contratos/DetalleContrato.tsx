import { useEffect, useState } from "react";
import type { ReactNode } from "react";
import { Link, useLocation, useParams } from "react-router-dom";
import Chip from "../../components/chips";
import Modal from "../../components/Modal";
import { useTitulo } from "../../hooks/useTitulo";
import { ErrorApi } from "../../services/apiClient";
import {
  aFecha,
  formatoDireccion,
  formatoFecha,
  formatoMoneda,
  formatoTelefono,
} from "../../utils/formato";
import {
  ESTADOS_RENTA,
  nombreCompleto,
  textoDias,
} from "../cotizaciones/cotizacionesUtils";
import BloqueFacturas from "../facturas/BloqueFacturas";
import RegistrarPagoModal from "./RegistrarPagoModal";
import { cancelarContrato, obtenerContrato } from "./contratosApi";
import type { Contrato } from "./contratosTypes";
import { ESTADOS_CONTRATO, TIPOS_PAGO, textoAnticipacion } from "./contratosUtils";
import "../../styles/cotizaciones/cotizaciones.css";
import "../../styles/contratos/contratos.css";

// "lunes 12/10/2026, 09:00 a. m."
function diaYHora(texto: string) {
  const fecha = aFecha(texto);
  const dia = fecha.toLocaleDateString("es-MX", { weekday: "long" });
  const horas = fecha.getHours();
  const hora = `${String(horas % 12 || 12).padStart(2, "0")}:${String(fecha.getMinutes()).padStart(2, "0")}`;
  return `${dia} ${formatoFecha(texto)}, ${hora} ${horas < 12 ? "a. m." : "p. m."}`;
}

const conMayuscula = (texto: string) =>
  texto.charAt(0).toUpperCase() + texto.slice(1);

export default function DetalleContrato() {
  const { id } = useParams();
  // generado: se acaba de generar al aceptar la cotización (HU-23)
  const recienGenerado = Boolean(
    (useLocation().state as { generado?: boolean } | null)?.generado,
  );

  const [contrato, setContrato] = useState<Contrato | null>(null);
  const [error, setError] = useState("");
  // HU-24: diálogo «Registrar pago» y el aviso después de guardar
  const [registrando, setRegistrando] = useState(false);
  const [avisoPago, setAvisoPago] = useState("");
  // HU-25: correo al que se acaba de enviar una factura
  const [avisoFactura, setAvisoFactura] = useState("");

  // Cancelación (HU-26): la ventana, lo escrito en «Motivo» y sus errores
  const [cancelando, setCancelando] = useState(false);
  const [motivo, setMotivo] = useState("");
  const [errorMotivo, setErrorMotivo] = useState("");
  const [errorCancelar, setErrorCancelar] = useState("");
  const [guardando, setGuardando] = useState(false);

  useTitulo(contrato ? `Contrato ${contrato.folio}` : "Contrato");

  useEffect(() => {
    if (!id) return;
    obtenerContrato(id)
      .then(setContrato)
      .catch(() => setError("No fue posible cargar el contrato."));
  }, [id]);

  if (!contrato) {
    return (
      <div className="pagina detalle-cotizacion">
        <VolverACotizaciones />
        {error ? (
          <div className="aviso-error" role="alert">
            <span className="material-symbols-rounded">error</span>
            <div>
              <strong>{error}</strong>
            </div>
          </div>
        ) : (
          <p>Cargando contrato…</p>
        )}
      </div>
    );
  }

  const k = contrato;
  const c = k.cotizacion;
  const empresa = c.cliente.empresa;
  const vencido = k.estado === "APARTADO_VENCIDO";
  const contratado = k.estado === "CONTRATADO";
  const cancelado = k.estado === "CANCELADO";
  const fechaLimite = formatoFecha(k.fechaLimiteAnticipo);
  // Equipos que ya apartó otro contrato al pagar su anticipo primero; solo llegan en un Apartado (SCRUM-113)
  const bloqueados = c.partidas.filter((p) => p.bloqueado).map((p) => p.unidad);
  // Un Apartado vencido, uno con equipos bloqueados o un Cancelado no aceptan pagos, y sin pendiente no hay
  // nada que registrar
  const aceptaPagos = !vencido && !cancelado && bloqueados.length === 0 && k.pendiente > 0;
  const faltaAnticipo = Math.max(k.anticipo - k.pagado, 0);

  function pagoGuardado(actualizado: Contrato) {
    const recienContratado = k.estado === "APARTADO" && actualizado.estado === "CONTRATADO";
    setContrato(actualizado);
    setRegistrando(false);
    setAvisoPago(
      recienContratado
        ? `Anticipo cubierto: el contrato pasó a Contratado y se creó la renta ${actualizado.renta?.folio ?? ""} en Programada.`
        : "Pago registrado.",
    );
  }

  const subtotalEquipos = c.partidas.reduce((suma, p) => suma + p.importe, 0);
  const traslado = c.trasladoEntrega + c.trasladoRecoleccion;

  // Mientras se guarda, la ventana no se cierra
  const cerrarCancelacion = () => {
    if (!guardando) setCancelando(false);
  };

  const abrirCancelacion = () => {
    setMotivo("");
    setErrorMotivo("");
    setErrorCancelar("");
    setCancelando(true);
  };

  async function confirmarCancelacion() {
    if (!motivo.trim()) {
      setErrorMotivo("Escribe el motivo de la cancelación");
      return;
    }
    setGuardando(true);
    setErrorCancelar("");
    try {
      setContrato(await cancelarContrato(k.id, motivo.trim()));
      setAvisoPago("");
      setAvisoFactura("");
      setCancelando(false);
      window.scrollTo({ top: 0, behavior: "smooth" });
    } catch (err) {
      setErrorCancelar(
        err instanceof ErrorApi
          ? err.message
          : "No se pudo cancelar el contrato. Intenta de nuevo.",
      );
    } finally {
      setGuardando(false);
    }
  }

  return (
    <div className="pagina detalle-cotizacion detalle-contrato">
      <VolverACotizaciones />

      {/* Después de registrar un pago (HU-24) */}
      {avisoPago && (
        <div className="aviso-exito" role="status">
          <span className="material-symbols-rounded">check_circle</span>
          <div>
            <strong>{avisoPago}</strong>
          </div>
        </div>
      )}

      {/* Después de adjuntar y enviar una factura (HU-25, criterio 4) */}
      {avisoFactura && (
        <div className="aviso-exito" role="status">
          <span className="material-symbols-rounded">check_circle</span>
          <div>
            <strong>Factura enviada a {avisoFactura}</strong>
          </div>
        </div>
      )}

      {/* Al aceptar la cotización se abre aquí con este aviso (HU-23) */}
      {recienGenerado && !vencido && !cancelado && !avisoPago && !avisoFactura && (
        <div className="aviso-exito" role="status">
          <span className="material-symbols-rounded">check_circle</span>
          <div>
            <strong>Contrato {k.folio} generado</strong>
            <p>
              La cotización {c.folio} se aceptó. El contrato queda en Apartado
              hasta que se registre el anticipo del 30% (
              {formatoMoneda(k.anticipo)}), a más tardar el {fechaLimite}. Los
              equipos se bloquean al pagar el anticipo.
            </p>
          </div>
        </div>
      )}

      {vencido && (
        <div className="aviso-info" role="status">
          <span className="material-symbols-rounded" aria-hidden="true">
            info
          </span>
          <div>
            <strong>El apartado venció el {fechaLimite}</strong>
            <p>
              No se registró el anticipo en los 3 días. Este contrato ya no se
              puede pagar y los equipos ya no muestran el aviso en otras
              cotizaciones.
            </p>
          </div>
        </div>
      )}

      {/* Otro contrato pagó primero su anticipo y se quedó con equipos de este (SCRUM-113) */}
      {bloqueados.length > 0 && (
        <div className="aviso-error" role="status">
          <span className="material-symbols-rounded" aria-hidden="true">
            lock
          </span>
          <div>
            <strong>Otro contrato ya apartó {bloqueados.join(", ")}</strong>
            <p>
              Pagó su anticipo primero y en estas fechas esos equipos ya son
              suyos. Este contrato ya no se puede pagar; si el cliente sigue
              interesado, cancélalo y haz una cotización nueva con otros
              equipos.
            </p>
          </div>
        </div>
      )}

      {/* Cancelado (HU-26): qué pasa con el anticipo según la anticipación */}
      {cancelado && (
        <div className="aviso-error" role="status">
          <span className="material-symbols-rounded">cancel</span>
          <div>
            <strong>Contrato cancelado</strong>
            <p>
              {textoAnticipacion(k.diasAnticipacion, k.devuelveAnticipo)}.
              {k.renta &&
                ` La renta ${k.renta.folio} quedó cancelada y Operativo ya tiene el aviso.`}
            </p>
          </div>
        </div>
      )}

      {/* Título, estado y botones */}
      <div className="detalle-titulo">
        <div className="detalle-titulo-texto">
          <div className="detalle-titulo-folio">
            <h1>
              <span className="solo-laptop">Contrato </span>
              {k.folio}
            </h1>
            <Chip category="contrato" status={ESTADOS_CONTRATO[k.estado].chip} />
          </div>
          <p>
            {nombreCompleto(c.cliente)}
            {empresa && <span className="solo-laptop"> · {empresa}</span>}
            {" · "}Generado el {formatoFecha(k.fechaGeneracion)} desde la
            cotización <Link to={`/cotizaciones/${c.id}`}>{c.folio}</Link>
            {k.renta && (
              <>
                {" · "}Renta <Link to={`/rentas/${k.renta.id}`}>{k.renta.folio}</Link>
              </>
            )}
            {k.fechaCancelacion &&
              ` · Cancelado el ${formatoFecha(k.fechaCancelacion)}`}
          </p>
        </div>

        <div className="detalle-titulo-botones">
          <Link
            to={`/contratos/${k.id}/pdf`}
            className="btn btn-primary btn-grande"
          >
            <span className="material-symbols-rounded" aria-hidden="true">
              download
            </span>
            Descargar PDF
          </Link>
          {/* Solo un Apartado o un contrato con la renta Programada (HU-26) */}
          {k.puedeCancelarse && (
            <button
              type="button"
              className="btn btn-tertiary btn-grande btn-rojo"
              onClick={abrirCancelacion}
            >
              <span className="material-symbols-rounded" aria-hidden="true">
                block
              </span>
              Cancelar contrato
            </button>
          )}
        </div>
      </div>

      {/* Total, Pagado y Pendiente: se recalculan al registrar un pago (HU-24) */}
      <div className="contrato-saldos">
        <div className="tarjeta contrato-saldo">
          <span>Total</span>
          <strong>{formatoMoneda(k.total)}</strong>
        </div>
        <div className="tarjeta contrato-saldo contrato-saldo-pagado">
          <span>Pagado</span>
          <strong>{formatoMoneda(k.pagado)}</strong>
        </div>
        <div className="tarjeta contrato-saldo contrato-saldo-pendiente">
          <span>Pendiente</span>
          {/* Un contrato cancelado ya no tiene nada por cobrar (HU-26) */}
          <strong>{formatoMoneda(cancelado ? 0 : k.pendiente)}</strong>
        </div>
      </div>

      <div className="detalle-cuerpo">
        {/* Columna izquierda */}
        <div className="detalle-principal">
          <section className="tarjeta detalle-datos">
            <h2>Datos del contrato</h2>
            <dl className="datos">
              <Dato etiqueta="Cliente">
                {[nombreCompleto(c.cliente), empresa].filter(Boolean).join(" · ")}
              </Dato>
              <Dato etiqueta="Se factura a">
                {c.razonSocial.nombre} (RFC: {c.razonSocial.rfc})
              </Dato>
              <Dato etiqueta="Entrega y recolección">
                {conMayuscula(diaYHora(c.fechaEntrega))} →{" "}
                {diaYHora(c.fechaRecoleccion)} ({textoDias(c.dias)})
              </Dato>
              {cancelado ? (
                <>
                  <Dato etiqueta="Fecha de cancelación">
                    {formatoFecha(k.fechaCancelacion!)}
                  </Dato>
                  <Dato etiqueta="Motivo de la cancelación">
                    {k.motivoCancelacion}
                  </Dato>
                  {k.renta && (
                    <Dato etiqueta="Renta">
                      {k.renta.folio} · {ESTADOS_RENTA[k.renta.estado]}
                    </Dato>
                  )}
                </>
              ) : (
                <Dato etiqueta="Estado del apartado">
                  {contratado
                    ? "Contratado: el anticipo está cubierto"
                    : vencido
                      ? `Apartado vencido el ${fechaLimite}: no se registró el anticipo`
                      : `Apartado: si el anticipo no se registra a más tardar el ${fechaLimite}, el apartado vence solo`}
                </Dato>
              )}
              <Dato etiqueta="Lugar de entrega">
                {formatoDireccion(c.direccionObra)}
              </Dato>
              <Dato etiqueta="Contacto en la obra">
                {c.contactoObra} · {formatoTelefono(c.telefonoContacto)}
              </Dato>
            </dl>
          </section>

          <section className="tarjeta detalle-equipos">
            <h2>Equipos ({c.partidas.length})</h2>
            {c.partidas.map((p) => (
              <div key={p.id} className="equipo-cotizado">
                <strong>
                  {p.unidad} · {p.modelo}
                </strong>
                <span>
                  {textoDias(c.dias)} × {formatoMoneda(p.tarifaDia)} ={" "}
                  {formatoMoneda(p.importe)}
                </span>
                {p.bloqueado && (
                  <span className="equipo-aviso equipo-bloqueado">
                    <span className="material-symbols-rounded" aria-hidden="true">
                      lock
                    </span>
                    Bloqueado: ya lo apartó otro contrato en estas fechas
                  </span>
                )}
              </div>
            ))}
            <p className="contrato-nota">
              {cancelado
                ? "El contrato se canceló: estos equipos quedaron libres para esas fechas."
                : contratado
                  ? `El anticipo está cubierto: la renta ${k.renta?.folio ?? ""} está programada con estos equipos y quedaron apartados para estas fechas.`
                  : vencido
                    ? "El apartado venció: estos equipos ya no muestran el aviso en otras cotizaciones."
                    : bloqueados.length > 0
                      ? "Otro contrato pagó su anticipo antes y apartó los equipos marcados en estas fechas."
                      : "Mientras el contrato está en Apartado, estos equipos siguen disponibles para otras cotizaciones, que muestran el aviso «Este equipo está en otra cotización aceptada». Se bloquean al registrar el anticipo."}
            </p>
          </section>
        </div>

        {/* Columna derecha */}
        <div className="detalle-lateral">
          <section className="tarjeta contrato-pagos">
            <div className="contrato-pagos-titulo">
              <h2>Pagos ({k.pagos.length})</h2>
              {aceptaPagos && (
                <button
                  type="button"
                  className="btn btn-primary"
                  onClick={() => {
                    setAvisoPago("");
                    setAvisoFactura("");
                    setRegistrando(true);
                  }}
                >
                  + Registrar pago
                </button>
              )}
            </div>

            {k.pagos.length === 0 ? (
              <div className="pagos-vacio">
                <span className="material-symbols-rounded" aria-hidden="true">
                  receipt_long
                </span>
                <div>
                  <strong>
                    {cancelado ? "No hubo pagos" : "Aún no hay pagos registrados"}
                  </strong>
                  <p>
                    {cancelado
                      ? "El contrato se canceló antes de recibir pagos."
                      : bloqueados.length > 0
                        ? "Ya no se puede pagar: otro contrato apartó sus equipos."
                        : "Registra el anticipo para confirmar la renta."}
                  </p>
                </div>
              </div>
            ) : (
              // En celular cada renglón se ve como tarjeta (contratos.css)
              <table className="pagos-tabla">
                <thead>
                  <tr>
                    <th>Fecha</th>
                    <th>Monto</th>
                    <th>Tipo</th>
                    <th>Nota</th>
                  </tr>
                </thead>
                <tbody>
                  {k.pagos.map((p) => (
                    <tr key={p.id}>
                      <td data-etiqueta="Fecha">{formatoFecha(p.fecha)}</td>
                      <td data-etiqueta="Monto">{formatoMoneda(p.monto)}</td>
                      <td data-etiqueta="Tipo">{TIPOS_PAGO[p.tipo]}</td>
                      <td data-etiqueta="Nota">{p.nota ?? "—"}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}

            <div className="totales-fila">
              <span>Anticipo 30%</span>
              <strong>{formatoMoneda(k.anticipo)}</strong>
            </div>
            {!contratado && !vencido && !cancelado && (
              <div className="totales-fila">
                <span>Falta para el anticipo</span>
                <strong>{formatoMoneda(faltaAnticipo)}</strong>
              </div>
            )}
          </section>

          {/* Facturas (HU-25) */}
          <BloqueFacturas
            ruta={`/contratos/${k.id}`}
            onAbrir={() => {
              setAvisoPago("");
              setAvisoFactura("");
            }}
            onEnviada={(correo) => {
              setAvisoFactura(correo);
              window.scrollTo({ top: 0, behavior: "smooth" });
            }}
          />

          <section className="tarjeta detalle-totales">
            <h2>Totales</h2>
            <div className="totales-fila">
              <span>Equipos ({textoDias(c.dias)})</span>
              <strong>{formatoMoneda(subtotalEquipos)}</strong>
            </div>
            {traslado > 0 && (
              <div className="totales-fila">
                <span>Traslado (ida y regreso)</span>
                <strong>{formatoMoneda(traslado)}</strong>
              </div>
            )}
            <div className="totales-fila">
              <span>Subtotal</span>
              <strong>{formatoMoneda(c.subtotal)}</strong>
            </div>
            {c.descuentoTipo !== "NINGUNO" && (
              <div className="totales-fila totales-descuento">
                <span>
                  Descuento
                  {c.descuentoTipo === "PORCENTAJE" && ` (${c.descuentoValor}%)`}
                </span>
                <strong>−{formatoMoneda(c.descuentoMonto)}</strong>
              </div>
            )}
            <div className="totales-fila">
              <span>IVA (16%)</span>
              <strong>{formatoMoneda(c.iva)}</strong>
            </div>
            <div className="totales-fila totales-total">
              <span>Total con IVA</span>
              <strong>{formatoMoneda(c.total)}</strong>
            </div>
            <div className="totales-fila">
              <span>Anticipo 30%</span>
              <strong>{formatoMoneda(k.anticipo)}</strong>
            </div>
            {!cancelado && (
              <div className="totales-fila">
                <span>Fecha límite de anticipo</span>
                <strong>
                  {contratado
                    ? "Anticipo cubierto"
                    : vencido
                      ? `Venció el ${fechaLimite}`
                      : fechaLimite}
                </strong>
              </div>
            )}
          </section>
        </div>
      </div>

      {registrando && (
        <RegistrarPagoModal
          contrato={k}
          onCerrar={() => setRegistrando(false)}
          onGuardado={pagoGuardado}
        />
      )}

      {/* Confirmar la cancelación (HU-26) */}
      <Modal
        abierto={cancelando}
        titulo="Cancelar contrato"
        subtitulo={`Contrato ${k.folio} · ${empresa || nombreCompleto(c.cliente)}`}
        onCerrar={cerrarCancelacion}
        acciones={
          <div className="confirmacion-botones">
            <button
              type="button"
              className="btn btn-tertiary btn-grande"
              disabled={guardando}
              onClick={cerrarCancelacion}
            >
              Volver
            </button>
            <button
              type="button"
              className="btn btn-peligro btn-grande"
              disabled={guardando}
              onClick={confirmarCancelacion}
            >
              {guardando ? "Cancelando…" : "Cancelar contrato"}
            </button>
          </div>
        }
      >
        <p className="cancelacion-calculo">
          {textoAnticipacion(k.diasAnticipacion, k.devuelveAnticipo)}
        </p>
        <p className="confirmacion-punto confirmacion-advertencia">
          <span className="material-symbols-rounded" aria-hidden="true">
            warning
          </span>
          {k.renta
            ? `La renta ${k.renta.folio} también se cancela y los equipos quedan libres. Este paso no se puede deshacer.`
            : "Los equipos quedan libres para esas fechas. Este paso no se puede deshacer."}
        </p>
        <div className="cancelacion-motivo">
          <label htmlFor="motivo-cancelacion">
            Motivo <span>(obligatorio)</span>
          </label>
          <textarea
            id="motivo-cancelacion"
            rows={3}
            maxLength={500}
            value={motivo}
            aria-invalid={errorMotivo ? true : undefined}
            onChange={(e) => {
              setMotivo(e.target.value);
              setErrorMotivo("");
            }}
          />
          {(errorMotivo || errorCancelar) && (
            <p className="campo-error" role="alert">
              {errorMotivo || errorCancelar}
            </p>
          )}
        </div>
      </Modal>
    </div>
  );
}

function VolverACotizaciones() {
  return (
    <Link to="/cotizaciones" className="detalle-volver">
      <span className="material-symbols-rounded" aria-hidden="true">
        arrow_back
      </span>
      Volver a cotizaciones
    </Link>
  );
}

function Dato({ etiqueta, children }: { etiqueta: string; children: ReactNode }) {
  return (
    <div className="dato">
      <dt>{etiqueta}</dt>
      <dd>{children}</dd>
    </div>
  );
}
