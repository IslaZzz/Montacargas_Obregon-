import { useEffect, useState } from "react";
import { Button } from "../../components/buttons";
import Chip from "../../components/chips";
import { formatoDiaCorto } from "../../utils/fechas";
import { formatoMoneda } from "../../utils/formato";
import type { DanoReportado, EquipoDeRenta, EstadoRenta } from "../rentas/detalle/detalleTypes";
import { rolCorto } from "../sesion/sesionUtils";
import { useSesion } from "../sesion/useSesion";
import { listarCobros } from "./cobrosApi";
import type { Cobro } from "./cobrosTypes";
import RegistrarCobroModal from "./RegistrarCobroModal";
import "../../styles/cobros/cobros.css";

interface Props {
  rentaId: number;
  folio: string;
  cliente: string;
  estadoRenta: EstadoRenta;
  equipos: EquipoDeRenta[];
  danosReportados: DanoReportado[];
  onAbrir?: () => void;
  onRegistrado: (cobro: Cobro) => void;
}

/** Bloque de cobros por daños o reparaciones en el detalle de una renta (HU17). */
export default function BloqueCobros({
  rentaId,
  folio,
  cliente,
  estadoRenta,
  equipos,
  danosReportados,
  onAbrir,
  onRegistrado,
}: Props) {
  const { sesion } = useSesion();
  const [cobros, setCobros] = useState<Cobro[]>([]);
  const [cargando, setCargando] = useState(true);
  const [error, setError] = useState("");
  const [abierto, setAbierto] = useState(false);

  useEffect(() => {
    let vigente = true;
    listarCobros(rentaId)
      .then((res) => {
        if (vigente) setCobros(res.cobros);
      })
      .catch(() => {
        if (vigente) setError("No fue posible cargar los cobros.");
      })
      .finally(() => {
        if (vigente) setCargando(false);
      });
    return () => {
      vigente = false;
    };
  }, [rentaId]);

  const tienePermiso = sesion?.rol === "GERENTE" || sesion?.rol === "AUXILIAR";
  const estadoPermitido = estadoRenta === "EN_CURSO" || estadoRenta === "CERRADA";
  const puedeRegistrar = tienePermiso && estadoPermitido && equipos.length > 0;
  const conRegistros = cobros.length > 0;

  function abrirModal() {
    onAbrir?.();
    setAbierto(true);
  }

  return (
    <section
      className={`cobros ${conRegistros ? "cobros-con-registros" : "cobros-vacio"}`}
      aria-labelledby="titulo-cobros-renta"
    >
      <div className="cobros-encabezado">
        <div className="cobros-titulo">
          <span className="cobros-icono" aria-hidden="true">
            <span className="material-symbols-rounded">payments</span>
          </span>
          <h2 id="titulo-cobros-renta">Cobros por daños o reparaciones</h2>
        </div>
        {conRegistros && <Chip category="renta" status="cobro-registrado" />}
      </div>

      {error ? (
        <p className="cobros-error">{error}</p>
      ) : cargando ? (
        <p className="cobros-texto">Cargando cobros…</p>
      ) : !conRegistros ? (
        <>
          <p className="cobros-texto">Aún no hay cobros registrados en esta renta.</p>

          {danosReportados.length > 0 && (
            <div className="cobros-danos-lista">
              {danosReportados.map((d, idx) => (
                <div key={`${d.equipoId}-${idx}`} className="cobros-dano-aviso">
                  <span className="material-symbols-rounded" aria-hidden="true">
                    warning
                  </span>
                  <span>
                    Daño reportado: <strong>{d.descripcion}</strong> en {d.numeroUnidad}
                  </span>
                </div>
              ))}
            </div>
          )}

          {puedeRegistrar && (
            <Button
              type="button"
              variant="primary"
              className="cobros-boton-principal"
              onClick={abrirModal}
            >
              <span className="material-symbols-rounded" aria-hidden="true">
                add_card
              </span>
              Registrar cobro
            </Button>
          )}

          <p className="cobros-nota">
            Solo gerencia y auxiliar pueden registrar cobros. Se puede hacer aunque la renta esté cerrada.
          </p>
        </>
      ) : (
        <>
          <div className="cobros-lista">
            {cobros.map((c) => (
              <div key={c.id} className="cobros-fila">
                <div className="cobros-fila-info">
                  <strong>{c.concepto}</strong>
                  <span>
                    {c.numeroUnidad} · {formatoDiaCorto(c.fecha)} · registró {c.registradoPor},{" "}
                    {rolCorto(c.rolRegistradoPor).toLowerCase()}
                  </span>
                </div>
                <strong className="cobro-monto">{formatoMoneda(c.monto)}</strong>
              </div>
            ))}
          </div>

          {puedeRegistrar && (
            <Button
              type="button"
              variant="tertiary"
              className="cobros-otro"
              onClick={abrirModal}
            >
              + Registrar otro cobro
            </Button>
          )}

          <p className="cobros-nota">Cada cobro queda vinculado a la renta y al equipo dañado.</p>
        </>
      )}

      {abierto && (
        <RegistrarCobroModal
          rentaId={rentaId}
          folio={folio}
          cliente={cliente}
          equipos={equipos}
          danosReportados={danosReportados}
          onCerrar={() => setAbierto(false)}
          onRegistrado={(nuevo) => {
            setCobros((prev) => [nuevo, ...prev]);
            setAbierto(false);
            onRegistrado(nuevo);
          }}
        />
      )}
    </section>
  );
}
