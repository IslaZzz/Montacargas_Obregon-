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
  cobros: Cobro[]; // Los ya registrados, para no repetir el mismo concepto en el mismo equipo
  fechaInicio: string; // Inicio de la renta: el cobro no puede ser anterior
  onCerrar: () => void;
  onRegistrado: (cobro: Cobro) => void;
}

function fechaHoyHermosillo(): string {
  return new Intl.DateTimeFormat("en-CA", {
    timeZone: "America/Hermosillo",
  }).format(new Date());
}

// "Reparación: Horquilla derecha doblada" a partir de "Mástil y horquillas: Horquilla derecha doblada"
function conceptoDeDano(descripcion: string): string {
  const separador = descripcion.indexOf(": ");
  return "Reparación: " + (separador >= 0 ? descripcion.slice(separador + 2) : descripcion);
}

const mismoTexto = (a: string, b: string) => a.trim().toLowerCase() === b.trim().toLowerCase();

/**
 * Modal centrado para registrar un cobro administrativo por daños o reparaciones (HU17).
 * F-64 a F-68: el equipo se preselecciona solo si la renta tiene uno; el concepto empieza vacío y
 * abajo se sugieren los daños reportados de ese equipo que todavía no se cobran.
 */
export default function RegistrarCobroModal({
  rentaId,
  folio,
  cliente,
  equipos,
  danosReportados,
  cobros,
  fechaInicio,
  onCerrar,
  onRegistrado,
}: Props) {
  const idFormulario = useId();
  const idEquipo = useId();
  const idMonto = useId();
  const hoy = fechaHoyHermosillo();

  const [equipoId, setEquipoId] = useState(equipos.length === 1 ? String(equipos[0].id) : "");
  const [concepto, setConcepto] = useState("");
  const [monto, setMonto] = useState("");
  const [fecha, setFecha] = useState(hoy);

  const [errores, setErrores] = useState<Record<string, string>>({});
  const [errorGeneral, setErrorGeneral] = useState("");
  const [enviando, setEnviando] = useState(false);

  // Ya hay un cobro de ese equipo con ese concepto
  const yaCobrado = (idEquipo: string, texto: string) =>
    cobros.some((c) => String(c.equipoId) === idEquipo && mismoTexto(c.concepto, texto));

  // Daños reportados del equipo elegido que todavía no se cobran
  const sugerencias = danosReportados
    .filter((d) => String(d.equipoId) === equipoId)
    .map((d) => conceptoDeDano(d.descripcion))
    .filter((texto) => !yaCobrado(equipoId, texto));

  function cambiarEquipo(nuevoId: string) {
    setEquipoId(nuevoId);
    setErrores((prev) => ({ ...prev, equipoId: "", concepto: "" }));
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
    } else if (equipoId && yaCobrado(equipoId, conceptoLimpio)) {
      const unidad = equipos.find((e) => String(e.id) === equipoId)?.numeroUnidad ?? "este equipo";
      siguientes.concepto = `Ya hay un cobro de ${unidad} con ese concepto en esta renta.`;
    }

    const numeroMonto = Number(monto);
    if (!monto.trim() || !Number.isFinite(numeroMonto) || numeroMonto <= 0) {
      siguientes.monto = "Captura un monto mayor a cero.";
    } else if (!/^\d+(\.\d{1,2})?$/.test(monto.trim())) {
      // E-09: máximo dos decimales; no se redondea sin avisar
      siguientes.monto = "Captura el monto con máximo dos decimales.";
    }

    // E-13: del inicio de la renta a hoy (las fechas "aaaa-mm-dd" se comparan como texto)
    if (!fecha) {
      siguientes.fecha = "La fecha del cobro es obligatoria.";
    } else if (fecha > hoy) {
      siguientes.fecha = "La fecha del cobro no puede ser futura.";
    } else if (fecha < fechaInicio) {
      siguientes.fecha = "La fecha del cobro no puede ser anterior al inicio de la renta.";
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
            {equipos.length > 1 && <option value="">Selecciona un equipo</option>}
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
            setErrores((prev) => ({ ...prev, concepto: "" }));
          }}
        />

        {sugerencias.length > 0 && (
          <div className="cobro-sugerencias">
            <span className="cobro-sugerencias-titulo">Daños reportados sin cobrar:</span>
            {sugerencias.map((texto) => (
              <button
                key={texto}
                type="button"
                className="cobro-sugerencia"
                onClick={() => {
                  setConcepto(texto);
                  setErrores((prev) => ({ ...prev, concepto: "" }));
                }}
              >
                {texto}
              </button>
            ))}
          </div>
        )}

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
            min={fechaInicio}
            max={hoy}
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