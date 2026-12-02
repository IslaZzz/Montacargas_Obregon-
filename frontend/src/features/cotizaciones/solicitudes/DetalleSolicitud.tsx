import { useEffect, useState } from "react";
import type { ReactNode } from "react";
import { Link, useLocation, useNavigate, useParams } from "react-router-dom";
import Chip from "../../../components/chips";
import { useTitulo } from "../../../hooks/useTitulo";
import {
  aFecha,
  formatoDireccion,
  formatoFechaHora,
  formatoTelefono,
} from "../../../utils/formato";
import type { Cliente } from "../../clientes/clientesTypes";
import { textoDias } from "../cotizacionesUtils";
import ModalDescartarSolicitud from "./ModalDescartarSolicitud";
import ModalElegirCliente from "./ModalElegirCliente";
import { descartarSolicitud, obtenerSolicitud } from "./solicitudesApi";
import type { MotivoDescarte, SolicitudDetalle } from "./solicitudesTypes";
import { chipDeEstado, etiquetaMotivo, nombreSolicitante, textoLinea } from "./solicitudesUtils";
import "../../../styles/cotizaciones/cotizaciones.css";
import "../../../styles/cotizaciones/solicitudes-bandeja.css";

const MS_POR_DIA = 86_400_000;

// Días de renta, contando el de entrega y el de recolección
const diasDeRenta = (s: SolicitudDetalle) =>
  Math.round(
    (aFecha(s.fechaHoraRecoleccion.slice(0, 10)).getTime() -
      aFecha(s.fechaHoraEntrega.slice(0, 10)).getTime()) /
      MS_POR_DIA,
  ) + 1;

export default function DetalleSolicitud() {
  const { id } = useParams();
  const navigate = useNavigate();
  const location = useLocation();

  // Si venimos de registrar un cliente nuevo, la ventana de elegir cliente se abre con él elegido
  const [clienteRegistrado] = useState<Cliente | null>(
    () => (location.state as { clienteRegistrado?: Cliente } | null)?.clienteRegistrado ?? null,
  );
  const [eligiendo, setEligiendo] = useState(clienteRegistrado !== null);
  const [descartando, setDescartando] = useState(false);

  const [solicitud, setSolicitud] = useState<SolicitudDetalle | null>(null);
  const [error, setError] = useState("");
  const [guardando, setGuardando] = useState(false);
  const [errorDescartar, setErrorDescartar] = useState("");

  useTitulo(solicitud ? `Solicitud ${solicitud.folio}` : "Solicitud");

  // Se limpia el estado del historial para que al recargar no se vuelva a abrir la ventana
  useEffect(() => {
    if (clienteRegistrado) navigate(location.pathname, { replace: true, state: null });
  }, [clienteRegistrado, navigate, location.pathname]);

  useEffect(() => {
    if (!id) return;
    obtenerSolicitud(id)
      .then(setSolicitud)
      .catch(() => setError("No fue posible cargar la solicitud."));
  }, [id]);

  async function descartar(motivo: MotivoDescarte) {
    if (!solicitud) return;
    setGuardando(true);
    setErrorDescartar("");
    try {
      setSolicitud(await descartarSolicitud(solicitud.id, motivo));
      setDescartando(false);
    } catch (e) {
      setErrorDescartar(e instanceof Error ? e.message : "No se pudo descartar la solicitud.");
    } finally {
      setGuardando(false);
    }
  }

  if (!solicitud) {
    return (
      <div className="pagina detalle-cotizacion">
        <VolverASolicitudes />
        {error ? (
          <div className="aviso-error" role="alert">
            <span className="material-symbols-rounded">error</span>
            <div><strong>{error}</strong></div>
          </div>
        ) : (
          <p>Cargando solicitud…</p>
        )}
      </div>
    );
  }

  const s = solicitud;
  const esNueva = s.estado === "NUEVA";

  return (
    <div className="pagina detalle-cotizacion">
      <VolverASolicitudes />

      <div className="detalle-titulo">
        <div className="detalle-titulo-texto">
          <div className="detalle-titulo-folio">
            <h1>
              <span className="solo-laptop">Solicitud </span>
              {s.folio}
            </h1>
            <Chip category="solicitud" status={chipDeEstado(s.estado)} />
          </div>
          <p>{[nombreSolicitante(s), s.empresa].filter(Boolean).join(" · ")}</p>
        </div>

        {esNueva && (
          <div className="detalle-titulo-botones">
            <button
              type="button"
              className="btn btn-tertiary btn-grande"
              onClick={() => {
                setErrorDescartar("");
                setDescartando(true);
              }}
            >
              Descartar
            </button>
            <button type="button" className="btn btn-primary btn-grande" onClick={() => setEligiendo(true)}>
              Convertir en cotización
              <span className="material-symbols-rounded" aria-hidden="true">arrow_forward</span>
            </button>
          </div>
        )}
      </div>

      {esNueva ? (
        <div className="aviso-info">
          <span className="material-symbols-rounded" aria-hidden="true">info</span>
          <p>
            Al convertir, eliges al cliente y su razón social. Se abre una cotización nueva con estos datos y la
            solicitud pasa a «Convertida» cuando guardas la cotización.
          </p>
        </div>
      ) : (
        <div className="aviso-info">
          <span className="material-symbols-rounded" aria-hidden="true">lock</span>
          <p>
            {s.estado === "CONVERTIDA"
              ? "Esta solicitud ya se convirtió en cotización y no se puede convertir ni descartar de nuevo."
              : "Esta solicitud ya se descartó y no se puede convertir ni descartar de nuevo."}
          </p>
        </div>
      )}

      <div className="detalle-cuerpo">
        <div className="detalle-principal">
          <section className="tarjeta detalle-datos">
            <h2>Contacto y empresa</h2>
            <dl className="datos">
              <Dato etiqueta="Nombre">{nombreSolicitante(s)}</Dato>
              <Dato etiqueta="Empresa">{s.empresa}</Dato>
              <Dato etiqueta="Teléfono">{formatoTelefono(s.telefono)}</Dato>
              <Dato etiqueta="Correo">{s.correo}</Dato>
            </dl>
          </section>

          <section className="tarjeta detalle-datos">
            <h2>Entrega</h2>
            <dl className="datos">
              <Dato etiqueta="Dirección de entrega">{formatoDireccion(s.direccionEntrega)}</Dato>
              <Dato etiqueta="Entrega">{formatoFechaHora(s.fechaHoraEntrega)}</Dato>
              <Dato etiqueta="Recolección">{formatoFechaHora(s.fechaHoraRecoleccion)}</Dato>
            </dl>
          </section>
        </div>

        <div className="detalle-lateral">
          <section className="tarjeta detalle-equipos">
            <h2>Equipos solicitados</h2>
            {s.equipos.map((e) => (
              <div key={e.categoriaId} className="equipo-cotizado">
                <strong>{textoLinea(e)}</strong>
                <span>{e.categoria} · {textoDias(diasDeRenta(s))}</span>
              </div>
            ))}
          </section>

          {s.estado === "CONVERTIDA" && s.cotizacionId && (
            <section className="tarjeta detalle-datos">
              <h2>Cotización creada</h2>
              <dl className="datos">
                <Dato etiqueta="Folio">
                  <Link to={`/cotizaciones/${s.cotizacionId}`} className="dato-enlace">
                    {s.cotizacionFolio}
                  </Link>
                </Dato>
              </dl>
            </section>
          )}

          {s.estado === "DESCARTADA" && s.motivoDescarte && (
            <section className="tarjeta detalle-datos">
              <h2>Descartada</h2>
              <dl className="datos">
                <Dato etiqueta="Motivo">{etiquetaMotivo(s.motivoDescarte)}</Dato>
              </dl>
            </section>
          )}
        </div>
      </div>

      {eligiendo && (
        <ModalElegirCliente
          solicitud={s}
          clienteRegistrado={clienteRegistrado}
          onCerrar={() => setEligiendo(false)}
          onRegistrarNuevo={() =>
            navigate("/clientes/registrar", {
              state: {
                solicitud: {
                  id: s.id,
                  folio: s.folio,
                  nombre: s.nombre,
                  apellidoPaterno: s.apellidoPaterno,
                  apellidoMaterno: s.apellidoMaterno,
                  empresa: s.empresa,
                  telefono: s.telefono,
                  correo: s.correo,
                },
              },
            })
          }
          onContinuar={(cliente, razonSocialId) =>
            navigate("/cotizaciones/nueva", { state: { cliente, razonSocialId, solicitud: s } })
          }
        />
      )}

      {descartando && (
        <ModalDescartarSolicitud
          folio={s.folio}
          guardando={guardando}
          error={errorDescartar}
          onConfirmar={descartar}
          onCerrar={() => setDescartando(false)}
        />
      )}
    </div>
  );
}

function VolverASolicitudes() {
  return (
    <Link to="/solicitudes" className="detalle-volver">
      <span className="material-symbols-rounded" aria-hidden="true">arrow_back</span>
      Volver a solicitudes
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