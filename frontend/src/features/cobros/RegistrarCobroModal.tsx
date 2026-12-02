import { useId, useState } from "react";
import type { FormEvent } from "react";
import Aviso from "../../components/Aviso";
import Campo from "../../components/CampoForm";
import Modal from "../../components/Modal";
import { Button } from "../../components/buttons";
import { ErrorApi } from "../../services/apiClient";
import type { DanoReportado, EquipoDeRenta } from "../rentas/detalle/detalleTypes";
import { registrarCobro } from "./cobrosApi";
import type { Cobro } from "./cobrosTypes";

interface Props {
  rentaId: number;
  folio: string;
  cliente: string;
  equipos: EquipoDeRenta[];
  danosReportados: DanoReportado[];
  onCerrar: () => void;
  onRegistrado: (cobro: Cobro) => void;
}

function fechaHoyHermosillo(): string {
  return new Intl.DateTimeFormat("en-CA", {
    timeZone: "America/Hermosillo",
  }).format(new Date());
}

/** Modal centrado para registrar un cobro administrativo por daños o reparaciones (HU17). */
export default function RegistrarCobroModal({
  rentaId,
  folio,
  cliente,
  equipos,
  danosReportados,
  onCerrar,
  onRegistrado,
}: Props) {
  const idFormulario = useId();
  const idEquipo = useId();
  const idMonto = useId();

  const primerDano = danosReportados[0] ?? null;
  const equipoInicial = primerDano
    ? String(primerDano.equipoId)
    : equipos.length === 1
      ? String(equipos[0].id)
      : "";
  const conceptoInicial = primerDano ? primerDano.descripcion : "";

  const [equipoId, setEquipoId] = useState(equipoInicial);
  const [concepto, setConcepto] = useState(conceptoInicial);
  const [conceptoEditado, setConceptoEditado] = useState(false);
  const [monto, setMonto] = useState("");
  const [fecha, setFecha] = useState(fechaHoyHermosillo);

  const [errores, setErrores] = useState<Record<string, string>>({});
  const [errorGeneral, setErrorGeneral] = useState("");
  const [enviando, setEnviando] = useState(false);

  function cambiarEquipo(nuevoId: string) {
    setEquipoId(nuevoId);
    setErrores((prev) => ({ ...prev, equipoId: "" }));
    if (!conceptoEditado) {
      const danoEquipo = danosReportados.find((d) => String(d.equipoId) === nuevoId);
      setConcepto(danoEquipo ? danoEquipo.descripcion : "");
      setErrores((prev) => ({ ...prev, concepto: "" }));
    }
  }

  function validar(): Record<string, string> {
    const siguientes: Record<string, string> = {};
    if (!equipoId) {
      siguientes.equipoId = "Selecciona el equipo dañado.";
    }
    const conceptoLimpio = concepto.trim();
    if (!conceptoLimpio) {
      siguientes.concepto = "El concepto es obligatorio.";
    } else if (conceptoLimpio.length > 250) {
      siguientes.concepto = "El concepto no puede exceder 250 caracteres.";
    }

    const numeroMonto = Number(monto);
    if (!monto.trim() || !Number.isFinite(numeroMonto) || numeroMonto <= 0) {
      siguientes.monto = "Captura un monto mayor a cero.";
    }

    if (!fecha) {
      siguientes.fecha = "La fecha del cobro es obligatoria.";
    }
    return siguientes;
  }

  async function enviar(evento: FormEvent) {
    evento.preventDefault();
    if (enviando) return;

    const hallazgos = validar();
    setErrores(hallazgos);
    setErrorGeneral("");
    if (Object.keys(hallazgos).length > 0) return;

    setEnviando(true);
    try {
      const creado = await registrarCobro(rentaId, {
        equipoId: Number(equipoId),
        concepto: concepto.trim(),
        monto: Number(monto),
        fecha,
      });
      onRegistrado(creado);
    } catch (err) {
      if (err instanceof ErrorApi) {
        const camposApi = err.errores ?? {};
        setErrores(camposApi);
        if (Object.keys(camposApi).length === 0) {
          setErrorGeneral(err.message);
        }
      } else {
        setErrorGeneral("No fue posible registrar el cobro.");
      }
      setEnviando(false);
    }
  }

  const cerrar = () => {
    if (!enviando) onCerrar();
  };

  return (
    <Modal
      abierto
      titulo="Registrar cobro"
      subtitulo={`${folio}, ${cliente}`}
      onCerrar={cerrar}
      acciones={
        <>
          <Button type="button" variant="secondary" onClick={cerrar} disabled={enviando}>
            Cancelar
          </Button>
          <Button type="submit" variant="primary" form={idFormulario} disabled={enviando}>
            {enviando ? "Registrando…" : "Registrar cobro"}
          </Button>
        </>
      }
    >
      <form id={idFormulario} onSubmit={enviar} noValidate className="cobro-formulario">
        <div className="cobro-modal-encabezado">
          <span className="cobro-modal-icono" aria-hidden="true">
            <span className="material-symbols-rounded">payments</span>
          </span>
          <div className="cobro-modal-encabezado-texto">
            <strong>Cargo por daños o reparaciones</strong>
            <span>Se registra en la cuenta del cliente sin alterar el estado de la renta.</span>
          </div>
        </div>

        {errorGeneral && <Aviso tipo="error" titulo={errorGeneral} />}

        <div className="campo">
          <label htmlFor={idEquipo} className="campo-etiqueta">
            Equipo dañado <small>(obligatorio)</small>
          </label>
          <select
            id={idEquipo}
            className={`campo-input${errores.equipoId ? " con-error" : ""}`}
            aria-invalid={errores.equipoId ? true : undefined}
            value={equipoId}
            onChange={(e) => cambiarEquipo(e.target.value)}
          >
            {equipos.length > 1 && !primerDano && (
              <option value="">Selecciona un equipo</option>
            )}
            {equipos.map((eq) => (
              <option key={eq.id} value={eq.id}>
                {eq.numeroUnidad}, {eq.equipo}
              </option>
            ))}
          </select>
          {errores.equipoId && (
            <span className="campo-error" role="alert">
              <span className="material-symbols-rounded">error</span>
              {errores.equipoId}
            </span>
          )}
        </div>

        <Campo
          etiqueta="Concepto"
          obligatorio
          type="text"
          maxLength={250}
          placeholder="Ej. Reposición o reparación por daño en equipo"
          value={concepto}
          error={errores.concepto}
          onChange={(valor) => {
            setConcepto(valor);
            setConceptoEditado(true);
            setErrores((prev) => ({ ...prev, concepto: "" }));
          }}
        />

        <div className="cobro-modal-fila">
          <div className="campo">
            <label htmlFor={idMonto} className="campo-etiqueta">
              Monto <small>(obligatorio)</small>
            </label>
            <div className={`cobro-monto-envoltura${errores.monto ? " con-error" : ""}`}>
              <span className="cobro-monto-prefijo" aria-hidden="true">
                $
              </span>
              <input
                id={idMonto}
                type="number"
                step="0.01"
                min="0.01"
                inputMode="decimal"
                placeholder="0.00"
                className="cobro-monto-input"
                aria-invalid={errores.monto ? true : undefined}
                value={monto}
                onChange={(e) => {
                  setMonto(e.target.value);
                  setErrores((prev) => ({ ...prev, monto: "" }));
                }}
              />
            </div>
            {errores.monto && (
              <span className="campo-error" role="alert">
                <span className="material-symbols-rounded">error</span>
                {errores.monto}
              </span>
            )}
          </div>

          <Campo
            etiqueta="Fecha del cobro"
            obligatorio
            type="date"
            value={fecha}
            error={errores.fecha}
            onChange={(valor) => {
              setFecha(valor);
              setErrores((prev) => ({ ...prev, fecha: "" }));
            }}
          />
        </div>

        <p className="cobro-modal-nota">
          El cobro queda vinculado a la renta {folio} y al equipo elegido.
        </p>
      </form>
    </Modal>
  );
}
