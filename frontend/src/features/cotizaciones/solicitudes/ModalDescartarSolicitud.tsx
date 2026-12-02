import { useState } from "react";
import Modal from "../../../components/Modal";
import { MOTIVOS } from "./solicitudesUtils";
import type { MotivoDescarte } from "./solicitudesTypes";

interface Props {
  folio: string;
  guardando: boolean;
  error: string;
  onConfirmar: (motivo: MotivoDescarte) => void;
  onCerrar: () => void;
}

export default function ModalDescartarSolicitud({ folio, guardando, error, onConfirmar, onCerrar }: Props) {
  const [motivo, setMotivo] = useState<MotivoDescarte | null>(null);
  const [intentado, setIntentado] = useState(false);

  const confirmar = () => {
    setIntentado(true);
    if (motivo) onConfirmar(motivo);
  };

  return (
    <Modal
      abierto
      titulo={`Descartar ${folio}`}
      subtitulo="La solicitud pasa a «Descartada» y ya no se podrá convertir."
      onCerrar={() => !guardando && onCerrar()}
      acciones={
        <div className="confirmacion-botones">
          <button type="button" className="btn btn-tertiary btn-grande" disabled={guardando} onClick={onCerrar}>
            Cancelar
          </button>
          <button type="button" className="btn btn-peligro btn-grande" disabled={guardando} onClick={confirmar}>
            <span className="material-symbols-rounded" aria-hidden="true">close</span>
            Descartar solicitud
          </button>
        </div>
      }
    >
      <fieldset className="solicitud-opciones">
        <legend className="campo-etiqueta">Motivo (obligatorio)</legend>
        {MOTIVOS.map((m) => (
          <label
            key={m.valor}
            className={"solicitud-opcion" + (motivo === m.valor ? " solicitud-opcion-elegida" : "")}
          >
            <input type="radio" name="motivo" checked={motivo === m.valor} onChange={() => setMotivo(m.valor)} />
            <span>{m.etiqueta}</span>
          </label>
        ))}
        {intentado && !motivo && (
          <span className="campo-error" role="alert">Elige el motivo.</span>
        )}
      </fieldset>
      {error && <p className="autorizacion-error" role="alert">{error}</p>}
    </Modal>
  );
}