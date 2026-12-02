import { useEffect, useMemo, useState } from "react";
import Modal from "../../../components/Modal";
import { formatoTelefono } from "../../../utils/formato";
import type { Cliente } from "../../clientes/clientesTypes";
import { nombreCompleto } from "../cotizacionesUtils";
import { candidatosDeSolicitud } from "./solicitudesApi";
import type { ClienteCandidato, SolicitudDetalle } from "./solicitudesTypes";

interface Props {
  solicitud: SolicitudDetalle;
  // Cliente que se acaba de registrar desde esta solicitud; ya viene elegido
  clienteRegistrado: Cliente | null;
  onCerrar: () => void;
  onRegistrarNuevo: () => void;
  onContinuar: (cliente: Cliente, razonSocialId: number) => void;
}

export default function ModalElegirCliente({
  solicitud,
  clienteRegistrado,
  onCerrar,
  onRegistrarNuevo,
  onContinuar,
}: Props) {
  const [candidatos, setCandidatos] = useState<ClienteCandidato[] | null>(null);
  const [error, setError] = useState("");
  const [clienteId, setClienteId] = useState<number | null>(clienteRegistrado?.id ?? null);
  const [razonId, setRazonId] = useState<number | null>(
    clienteRegistrado?.razonesSociales.length === 1 ? clienteRegistrado.razonesSociales[0].id : null,
  );
  const [intentado, setIntentado] = useState(false);

  useEffect(() => {
    let vigente = true;
    candidatosDeSolicitud(solicitud.id)
      .then((lista) => vigente && setCandidatos(lista))
      .catch(() => vigente && setError("No se pudieron buscar clientes parecidos."));
    return () => {
      vigente = false;
    };
  }, [solicitud.id]);

  // El cliente recién registrado siempre aparece, aunque la búsqueda todavía no lo traiga
  const lista = useMemo(() => {
    const base = candidatos ?? [];
    if (!clienteRegistrado || base.some((c) => c.cliente.id === clienteRegistrado.id)) return base;
    return [{ cliente: clienteRegistrado, coincidencias: [] }, ...base];
  }, [candidatos, clienteRegistrado]);

  const elegido = lista.find((c) => c.cliente.id === clienteId)?.cliente ?? null;
  const cargando = candidatos === null && !error;

  const elegir = (cliente: Cliente) => {
    setClienteId(cliente.id);
    setRazonId(cliente.razonesSociales.length === 1 ? cliente.razonesSociales[0].id : null);
  };

  const continuar = () => {
    setIntentado(true);
    if (elegido && razonId !== null) onContinuar(elegido, razonId);
  };

  const sinCoincidencias = !cargando && lista.length === 0;

  return (
    <Modal
      abierto
      titulo={`Convertir ${solicitud.folio} en cotización`}
      subtitulo={
        sinCoincidencias
          ? "No encontramos clientes registrados con estos datos."
          : "Estos clientes se parecen a quien mandó la solicitud. Elige uno; nunca se enlaza solo. Si ninguno es el cliente, puedes registrar uno nuevo."
      }
      onCerrar={onCerrar}
      acciones={
        <div className="confirmacion-botones">
          <button type="button" className="btn btn-tertiary btn-grande" onClick={onCerrar}>
            Cancelar
          </button>
          <button
            type="button"
            className={"btn btn-grande " + (sinCoincidencias ? "btn-primary" : "btn-tertiary")}
            onClick={onRegistrarNuevo}
          >
            <span className="material-symbols-rounded" aria-hidden="true">person_add</span>
            Registrar cliente nuevo
          </button>
          {!sinCoincidencias && (
            <button type="button" className="btn btn-primary btn-grande" disabled={cargando} onClick={continuar}>
              Continuar
            </button>
          )}
        </div>
      }
    >
      {clienteRegistrado && (
        <div className="aviso-exito" role="status">
          <span className="material-symbols-rounded">check_circle</span>
          <div>
            <strong>Cliente registrado</strong>
            <p>Ya está elegido para esta solicitud.</p>
          </div>
        </div>
      )}

      {sinCoincidencias && (
        <div className="aviso-info" role="note">
          <span className="material-symbols-rounded">info</span>
          <div>
            <strong>Este cliente aún no está registrado</strong>
            <p>
              Pulsa «Registrar cliente nuevo»: el nombre, los apellidos, la
              empresa, el teléfono y el correo de la solicitud se cargarán
              solos. Lo que falte, como la razón social, la dirección fiscal y el contacto de obra,
              pídelo al cliente por teléfono al{" "}
              {formatoTelefono(solicitud.telefono)} o por correo a{" "}
              {solicitud.correo}.
            </p>
          </div>
        </div>
      )}

      {cargando && <p>Buscando clientes parecidos…</p>}
      {error && <p className="campo-error" role="alert">{error}</p>}

      {lista.length > 0 && (
        <fieldset className="solicitud-opciones">
          <legend className="campo-etiqueta">Clientes registrados</legend>
          {lista.map(({ cliente, coincidencias }) => {
            const marcado = clienteId === cliente.id;
            return (
              <label key={cliente.id} className={"solicitud-opcion" + (marcado ? " solicitud-opcion-elegida" : "")}>
                <input type="radio" name="clienteCandidato" checked={marcado} onChange={() => elegir(cliente)} />
                <span>
                  <strong>{nombreCompleto(cliente)}</strong>
                  <span>
                    {[cliente.empresa, formatoTelefono(cliente.telefono), cliente.correo].filter(Boolean).join(" · ")}
                  </span>
                  {coincidencias.length > 0 && (
                    <span className="solicitud-coincidencias">
                      {coincidencias.map((c) => (
                        <span key={c} className="solicitud-coincidencia">Coincide por {c}</span>
                      ))}
                    </span>
                  )}
                </span>
              </label>
            );
          })}
        </fieldset>
      )}

      {intentado && !elegido && (
        <p className="campo-error" role="alert">Elige un cliente o registra uno nuevo.</p>
      )}

      {elegido && (
        <fieldset className="solicitud-opciones">
          <legend className="campo-etiqueta">Razón social a facturar</legend>
          {elegido.razonesSociales.length === 0 && <p>Este cliente no tiene razones sociales registradas.</p>}
          {elegido.razonesSociales.map((razon) => {
            const marcada = razonId === razon.id;
            return (
              <label key={razon.id} className={"solicitud-opcion" + (marcada ? " solicitud-opcion-elegida" : "")}>
                <input type="radio" name="razonSocial" checked={marcada} onChange={() => setRazonId(razon.id)} />
                <span>
                  <strong>{razon.nombre}</strong>
                  <span>RFC: {razon.rfc}</span>
                </span>
              </label>
            );
          })}
          {intentado && razonId === null && (
            <span className="campo-error" role="alert">Elige la razón social que se va a facturar.</span>
          )}
        </fieldset>
      )}
    </Modal>
  );
}