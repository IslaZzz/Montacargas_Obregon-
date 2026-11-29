import { useEffect, useState } from "react";
import Modal from "../../components/Modal";
import { formatoTelefono } from "../../utils/formato";
import { obtenerPdf } from "./cotizacionesApi";
import type { Cotizacion } from "./cotizacionesTypes";
import { nombreCompleto } from "./cotizacionesUtils";
import {
  celularWhatsApp,
  descargarArchivo,
  esCelular,
  mensajeWhatsApp,
  puedeCompartirArchivo,
  urlWaMe,
  urlWhatsAppWeb,
} from "./envioWhatsApp";
import "../../styles/cotizaciones/enviar-cotizacion.css";

// compartido: se usó el menú del teléfono · descargado: se abrió WhatsApp y se descargó el PDF
export type ResultadoWhatsApp = "compartido" | "descargado";

type Props = {
  cotizacion: Cotizacion;
  onCerrar: () => void;
  onWhatsApp: (resultado: ResultadoWhatsApp) => void;
  onCorreo: () => void;
};

export default function ModalEnviarCotizacion({
  cotizacion: c,
  onCerrar,
  onWhatsApp,
  onCorreo,
}: Props) {
  const [archivo, setArchivo] = useState<File | null>(null);
  const [error, setError] = useState("");
  const [compartiendo, setCompartiendo] = useState(false);

  // El PDF se prepara al abrir el diálogo. El menú de compartir y las ventanas nuevas
  // solo se permiten justo al hacer clic; si se esperara la descarga, el navegador los bloquearía
  useEffect(() => {
    let vigente = true;
    obtenerPdf(c.id, `${c.folio}.pdf`)
      .then((pdf) => {
        if (vigente) setArchivo(pdf);
      })
      .catch(() => {
        if (vigente) setError("No se pudo preparar el PDF. Cierra y vuelve a intentarlo.");
      });
    return () => {
      vigente = false;
    };
  }, [c.id, c.folio]);

  const celular = celularWhatsApp(c.cliente.telefono);
  const mensaje = mensajeWhatsApp(c);

  // Laptop (o celular sin menú de compartir): abre WhatsApp y descarga el PDF para adjuntarlo a mano
  function abrirWhatsApp(pdf: File) {
    const url = esCelular() ? urlWaMe(celular, mensaje) : urlWhatsAppWeb(celular, mensaje);
    window.open(url, "_blank", "noopener,noreferrer");
    descargarArchivo(pdf);
    onWhatsApp("descargado");
  }

  async function enviarPorWhatsApp() {
    if (!archivo) return;

    // Celular: menú de compartir con el PDF y el mensaje (TC-19-02)
    if (esCelular() && puedeCompartirArchivo(archivo)) {
      setCompartiendo(true);
      try {
        await navigator.share({ files: [archivo], text: mensaje });
        onWhatsApp("compartido");
      } catch (e) {
        // Si cerró el menú sin elegir nada, no pasa nada
        if (!(e instanceof DOMException && e.name === "AbortError")) {
          setError("No se pudo abrir el menú de compartir. Intenta de nuevo.");
        }
      } finally {
        setCompartiendo(false);
      }
      return;
    }

    abrirWhatsApp(archivo);
  }

  const textoWhatsApp = error
    ? "No disponible por ahora."
    : !archivo
      ? "Preparando el PDF…"
      : celular
        ? `Al ${formatoTelefono(c.cliente.telefono)}, con el PDF.`
        : "Eliges el contacto en WhatsApp.";

  return (
    <Modal
      abierto
      titulo="Enviar cotización"
      onCerrar={onCerrar}
      acciones={
        <button type="button" className="btn btn-tertiary btn-grande" onClick={onCerrar}>
          Cancelar
        </button>
      }
    >
      <p className="enviar-subtitulo">
        Cotización {c.folio} · {nombreCompleto(c.cliente)}
      </p>
      <p className="enviar-pregunta">¿Cómo quieres compartir la cotización con el cliente?</p>

      {error && (
        <div className="aviso-error" role="alert">
          <span className="material-symbols-rounded">error</span>
          <div>
            <strong>{error}</strong>
          </div>
        </div>
      )}

      <div className="enviar-opciones">
        <button
          type="button"
          className="enviar-opcion"
          disabled={!archivo || compartiendo}
          onClick={enviarPorWhatsApp}
        >
          <span className="material-symbols-rounded enviar-opcion-icono" aria-hidden="true">
            chat
          </span>
          <span className="enviar-opcion-texto">
            <strong>WhatsApp</strong>
            <span>{textoWhatsApp}</span>
          </span>
          <span className="material-symbols-rounded enviar-opcion-flecha" aria-hidden="true">
            chevron_right
          </span>
        </button>

        <button type="button" className="enviar-opcion" onClick={onCorreo}>
          <span className="material-symbols-rounded enviar-opcion-icono" aria-hidden="true">
            mail
          </span>
          <span className="enviar-opcion-texto">
            <strong>Correo electrónico</strong>
            <span>
              {c.cliente.correo
                ? `A ${c.cliente.correo}, con el PDF adjunto.`
                : "El cliente no tiene correo: lo capturas antes de enviar."}
            </span>
          </span>
          <span className="material-symbols-rounded enviar-opcion-flecha" aria-hidden="true">
            chevron_right
          </span>
        </button>
      </div>

      {/* Sin celular, WhatsApp se abre para elegir el contacto (HU-19, criterio 3) */}
      {!celular && (
        <p className="enviar-nota">
          <span className="material-symbols-rounded" aria-hidden="true">
            info
          </span>
          El cliente no tiene celular registrado. WhatsApp se abrirá sin chat elegido para que
          escojas el contacto.
        </p>
      )}
    </Modal>
  );
}