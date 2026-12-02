import { useRef, useState } from "react";
import type { FormEvent } from "react";
import Modal from "../../components/Modal";
import { ErrorApi } from "../../services/apiClient";
import { formatoFecha, formatoMoneda } from "../../utils/formato";
import { enviarPorCorreo } from "./cotizacionesApi";
import type { Cotizacion } from "./cotizacionesTypes";
import { nombreCompleto } from "./cotizacionesUtils";
import "../../styles/cotizaciones/enviar-cotizacion.css";

type CampoCorreo = "para" | "asunto" | "mensaje";
type Errores = Partial<Record<CampoCorreo, string>>;

const CORREO_VALIDO = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

// Asunto y mensaje precargados (HU-19, criterio 4); se pueden editar
const asuntoCorreo = (c: Cotizacion) => `Cotización ${c.folio} · Montacargas Obregón`;

const mensajeCorreo = (c: Cotizacion) =>
  [
    `Hola ${c.cliente.nombre.trim()},`,
    "",
    `Te comparto la cotización ${c.folio} por ${formatoMoneda(c.total)} con IVA. ` +
      `Va adjunta en PDF y es válida hasta el ${formatoFecha(c.validaHasta)}.`,
    "",
    "Para confirmar la renta se pide un anticipo del 30%. Cualquier duda, con gusto la resolvemos.",
    "",
    "Saludos,",
    "Montacargas Obregón",
  ].join("\n");

function errorPara(para: string) {
  const correo = para.trim();
  if (!correo) return "Captura un correo";
  if (!CORREO_VALIDO.test(correo)) return "Escribe un correo válido";
  return undefined;
}

function errorCampo(campo: CampoCorreo, valor: string) {
  if (campo === "para") return errorPara(valor);
  if (valor.trim()) return undefined;
  return campo === "asunto" ? "Captura el asunto" : "Captura el mensaje";
}

type Props = {
  cotizacion: Cotizacion;
  onCerrar: () => void;
  // Regresa la cotización actualizada y el correo al que se mandó
  onEnviado: (actualizada: Cotizacion, para: string) => void;
};

export default function ModalCorreoCotizacion({ cotizacion: c, onCerrar, onEnviado }: Props) {
  const correoCliente = c.cliente.correo ?? "";

  const [datos, setDatos] = useState<Record<CampoCorreo, string>>({
    para: correoCliente,
    asunto: asuntoCorreo(c),
    mensaje: mensajeCorreo(c),
  });
  // Sin correo registrado, «Para» se abre vacío y en rojo (TC-19-08)
  const [errores, setErrores] = useState<Errores>(() => {
    const error = errorPara(correoCliente);
    return error ? { para: error } : {};
  });
  const [errorGeneral, setErrorGeneral] = useState("");
  const [enviando, setEnviando] = useState(false);
  const [confirmando, setConfirmando] = useState(false);

  const refPara = useRef<HTMLInputElement>(null);
  const refAsunto = useRef<HTMLInputElement>(null);
  const refMensaje = useRef<HTMLTextAreaElement>(null);

  // Pone el cursor en el primer campo con error (solo se llama al enviar, no al dibujar)
  function enfocar(campo: CampoCorreo) {
    if (campo === "para") refPara.current?.focus();
    else if (campo === "asunto") refAsunto.current?.focus();
    else refMensaje.current?.focus();
  }

  function cambiar(campo: CampoCorreo, valor: string) {
    setDatos((d) => ({ ...d, [campo]: valor }));
    // El error se actualiza mientras se escribe
    setErrores((e) => {
      const siguiente = { ...e };
      const error = errorCampo(campo, valor);
      if (error) siguiente[campo] = error;
      else delete siguiente[campo];
      return siguiente;
    });
  }

  async function enviar(evento: FormEvent) {
    evento.preventDefault();
    setErrorGeneral("");

    // Sin destinatario no se envía y «Para» sigue en rojo (TC-19-09)
    const campos: CampoCorreo[] = ["para", "asunto", "mensaje"];
    const encontrados: Errores = {};
    for (const campo of campos) {
      const error = errorCampo(campo, datos[campo]);
      if (error) encontrados[campo] = error;
    }
    setErrores(encontrados);
    const primero = campos.find((campo) => encontrados[campo]);
    if (primero) {
      enfocar(primero);
      return;
    }

    setConfirmando(true);
  }

  async function mandar() {
    setEnviando(true);
    const para = datos.para.trim();
    try {
      const actualizada = await enviarPorCorreo(c.id, {
        para,
        asunto: datos.asunto.trim(),
        mensaje: datos.mensaje,
      });
      onEnviado(actualizada, para);
    } catch (e) {
      setConfirmando(false);
      if (e instanceof ErrorApi && e.errores && Object.keys(e.errores).length > 0) {
        setErrores(e.errores as Errores);
      } else {
        setErrorGeneral(
          e instanceof ErrorApi && e.message
            ? e.message
            : "No se pudo enviar el correo. Intenta de nuevo.",
        );
      }
    } finally {
      setEnviando(false);
    }
  }

  const cerrar = () => {
    if (!enviando) onCerrar();
  };

  const regresar = () => {
    if (!enviando) setConfirmando(false);
  };

  if (confirmando) {
    return (
      <Modal
        abierto
        titulo={`¿Enviar la cotización ${c.folio} a ${datos.para.trim()}?`}
        className="correo-confirmacion"
        onCerrar={regresar}
        acciones={
          <div className="confirmacion-botones">
            <button
              type="button"
              className="btn btn-tertiary btn-grande"
              disabled={enviando}
              onClick={regresar}
            >
              Cancelar
            </button>
            <button
              type="button"
              className="btn btn-primary btn-grande"
              disabled={enviando}
              onClick={mandar}
            >
              <span className="material-symbols-rounded" aria-hidden="true">
                send
              </span>
              {enviando ? "Enviando…" : "Enviar"}
            </button>
          </div>
        }
      >
        <p>
          Se manda con {c.folio}.pdf adjunto
          {c.estado === "BORRADOR" && " y la cotización pasa a «Enviada»"}.
        </p>
      </Modal>
    );
  }

  return (
    <Modal
      abierto
      titulo="Enviar por correo"
      onCerrar={cerrar}
      acciones={
        <div className="confirmacion-botones">
          <button type="button" className="btn btn-tertiary btn-grande" onClick={cerrar}>
            Cancelar
          </button>
          <button
            type="submit"
            form="form-correo-cotizacion"
            className="btn btn-primary btn-grande"
          >
            <span className="material-symbols-rounded" aria-hidden="true">
              send
            </span>
            Enviar
          </button>
        </div>
      }
    >
      <p className="enviar-subtitulo">
        Cotización {c.folio} · {nombreCompleto(c.cliente)}
      </p>

      {errorGeneral && (
        <div className="aviso-error" role="alert">
          <span className="material-symbols-rounded">error</span>
          <div>
            <strong>{errorGeneral}</strong>
          </div>
        </div>
      )}

      <form id="form-correo-cotizacion" className="correo-form" onSubmit={enviar} noValidate>
        <div className={`correo-campo${errores.para ? " con-error" : ""}`}>
          <label htmlFor="correo-para">Para</label>
          <input
            id="correo-para"
            ref={refPara}
            type="email"
            inputMode="email"
            autoComplete="email"
            placeholder="correo@empresa.com"
            value={datos.para}
            maxLength={150}
            aria-invalid={Boolean(errores.para)}
            aria-describedby={errores.para ? "correo-para-error" : undefined}
            onChange={(e) => cambiar("para", e.target.value)}
          />
          {errores.para && (
            <span id="correo-para-error" className="correo-campo-error">
              {errores.para}
            </span>
          )}
        </div>

        <div className={`correo-campo${errores.asunto ? " con-error" : ""}`}>
          <label htmlFor="correo-asunto">Asunto</label>
          <input
            id="correo-asunto"
            ref={refAsunto}
            type="text"
            value={datos.asunto}
            maxLength={150}
            aria-invalid={Boolean(errores.asunto)}
            onChange={(e) => cambiar("asunto", e.target.value)}
          />
          {errores.asunto && <span className="correo-campo-error">{errores.asunto}</span>}
        </div>

        <div className={`correo-campo${errores.mensaje ? " con-error" : ""}`}>
          <label htmlFor="correo-mensaje">Mensaje</label>
          <textarea
            id="correo-mensaje"
            ref={refMensaje}
            rows={8}
            value={datos.mensaje}
            maxLength={2000}
            aria-invalid={Boolean(errores.mensaje)}
            onChange={(e) => cambiar("mensaje", e.target.value)}
          />
          {errores.mensaje && <span className="correo-campo-error">{errores.mensaje}</span>}
        </div>

        {/* El PDF va adjunto (TC-19-06) */}
        <div className="correo-adjunto">
          <span className="material-symbols-rounded" aria-hidden="true">
            picture_as_pdf
          </span>
          <span>{c.folio}.pdf</span>
          <span className="correo-adjunto-nota">Adjunto</span>
        </div>
      </form>
    </Modal>
  );
}
