import { useId, useState } from "react";
import type { FormEvent } from "react";
import Campo from "../../components/CampoForm";
import Modal from "../../components/Modal";
import { Button } from "../../components/buttons";
import { ErrorApi } from "../../services/apiClient";
import { formatoMoneda } from "../../utils/formato";
import { registrarPago } from "./contratosApi";
import type { Contrato, TipoPago } from "./contratosTypes";
import { TIPOS_PAGO, hoyISO } from "./contratosUtils";

const MONTO_SUPERA = "El monto supera lo pendiente";

// Hasta 10 enteros, un punto y hasta 2 decimales; acepta valores a medias como "25."
const FORMATO_MONTO = /^\d{0,10}(\.\d{0,2})?$/;

interface Props {
  contrato: Contrato;
  onCerrar: () => void;
  // Recibe el contrato con el pago y los totales recalculados
  onGuardado: (contrato: Contrato) => void;
}

type Errores = Partial<Record<"monto" | "fecha" | "tipo" | "nota", string>>;

// Diálogo «Registrar pago» (HU-24)
export default function RegistrarPagoModal({ contrato, onCerrar, onGuardado }: Props) {
  const idFormulario = useId();

  const [monto, setMonto] = useState("");
  const [fecha, setFecha] = useState(hoyISO());
  // Mientras está Apartado lo normal es abonar al anticipo; después, al resto
  const [tipo, setTipo] = useState<TipoPago>(
    contrato.estado === "APARTADO" ? "ANTICIPO" : "PAGO",
  );
  const [nota, setNota] = useState("");
  const [errores, setErrores] = useState<Errores>({});
  const [errorGeneral, setErrorGeneral] = useState("");
  const [guardando, setGuardando] = useState(false);

  function validar(): Errores {
    const e: Errores = {};
    const valor = Number(monto);
    if (monto === "" || monto === "." || !(valor > 0)) {
      e.monto = "Escribe un monto mayor a cero";
    } else if (valor > contrato.pendiente) {
      e.monto = MONTO_SUPERA;
    }
    if (!fecha) e.fecha = "Elige la fecha";
    return e;
  }

  async function guardar(ev: FormEvent) {
    ev.preventDefault();
    if (guardando) return;

    const encontrados = validar();
    setErrores(encontrados);
    setErrorGeneral("");
    if (Object.keys(encontrados).length > 0) return;

    setGuardando(true);
    try {
      onGuardado(
        await registrarPago(contrato.id, {
          monto: Number(monto),
          fecha,
          tipo,
          nota: nota.trim(),
        }),
      );
    } catch (err) {
      // El backend vuelve a revisar todo: si el monto pasa de lo pendiente, el error va en el campo
      if (err instanceof ErrorApi) {
        if (err.message === MONTO_SUPERA) {
          setErrores({ monto: MONTO_SUPERA });
        } else if (Object.keys(err.errores).length > 0) {
          setErrores(err.errores);
        } else {
          setErrorGeneral(err.message);
        }
      } else {
        setErrorGeneral("No fue posible registrar el pago.");
      }
      setGuardando(false);
    }
  }

  return (
    <Modal
      abierto
      titulo="Registrar pago"
      subtitulo={`Contrato ${contrato.folio} · Pendiente ${formatoMoneda(contrato.pendiente)}`}
      onCerrar={onCerrar}
      acciones={
        <>
          <Button type="button" variant="secondary" onClick={onCerrar}>
            Cancelar
          </Button>
          <Button type="submit" variant="primary" form={idFormulario} disabled={guardando}>
            {guardando ? "Guardando..." : "Guardar"}
          </Button>
        </>
      }
    >
      <form id={idFormulario} onSubmit={guardar} noValidate className="pago-formulario">
        {errorGeneral && (
          <div className="aviso-error" role="alert">
            <span className="material-symbols-rounded">error</span>
            <div>
              <strong>{errorGeneral}</strong>
            </div>
          </div>
        )}

        <Campo
          etiqueta="Monto (MXN)"
          obligatorio
          inputMode="decimal"
          placeholder="0.00"
          value={monto}
          error={errores.monto}
          onChange={(v) => {
            // Quita comas y letras; si no cumple el formato, el campo se queda como estaba
            const limpio = v.replace(/[^\d.]/g, "");
            if (!FORMATO_MONTO.test(limpio)) return;
            setMonto(limpio);
            setErrores((e) => ({ ...e, monto: undefined }));
          }}
        />

        <Campo
          etiqueta="Fecha"
          obligatorio
          type="date"
          value={fecha}
          error={errores.fecha}
          onChange={(v) => {
            setFecha(v);
            setErrores((e) => ({ ...e, fecha: undefined }));
          }}
        />

        <label className="campo">
          <span className="campo-etiqueta">
            Tipo <small>(obligatorio)</small>
          </span>
          <select
            className="campo-input"
            value={tipo}
            onChange={(e) => setTipo(e.target.value as TipoPago)}
          >
            {(Object.keys(TIPOS_PAGO) as TipoPago[]).map((t) => (
              <option key={t} value={t}>
                {TIPOS_PAGO[t]}
              </option>
            ))}
          </select>
        </label>

        <Campo
          etiqueta="Nota"
          opcional
          maxLength={200}
          placeholder="Ej. Transferencia BBVA"
          value={nota}
          error={errores.nota}
          onChange={setNota}
        />
      </form>
    </Modal>
  );
}
