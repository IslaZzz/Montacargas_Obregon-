import { Navigate, useLocation, useNavigate } from "react-router-dom";
import { Button } from "../../../components/buttons";
import { useTitulo } from "../../../hooks/useTitulo";
import { formatoFechaHora } from "../../../utils/formato";
import type { Solicitud } from "./solicitudesApi";
import {
  RUTA_CONSULTA,
  TELEFONO_OFICINA,
  telefonoConEspacios,
  textoDireccion,
  textoLinea,
} from "./solicitudesUtils";
import "../../../styles/cotizaciones/solicitudes.css";

export default function SolicitudRegistrada() {
  useTitulo("Solicitud registrada");
  const navigate = useNavigate();

  // La solicitud llega al navegar; si se abre la dirección directo no hay nada que mostrar
  const solicitud = (useLocation().state as { solicitud: Solicitud } | null)?.solicitud;
  if (!solicitud) return <Navigate to={RUTA_CONSULTA} replace />;

  return (
    <div className="pagina-form">
      <div className="pagina">
        <h1>Tu solicitud quedó registrada</h1>
        <p>La oficina la revisa y te manda la cotización por correo o por teléfono.</p>

        <div className="solicitud-cuerpo">
          <section className="tarjeta">
            <h2>Folio de tu solicitud</h2>
            <p className="solicitud-folio">{solicitud.folio}</p>
            <p className="nota">Con este folio te atendemos si llamas al {TELEFONO_OFICINA}.</p>

            <div className="solicitud-botones">
              <Button type="button" variant="primary" onClick={() => navigate(RUTA_CONSULTA)}>
                Consultar otras fechas
              </Button>
            </div>
          </section>

          <section className="tarjeta">
            <h2>Lo que enviaste</h2>
            <dl className="solicitud-datos">
              <div>
                <dt>Contacto</dt>
                <dd>
                  {solicitud.nombre} · {solicitud.empresa}
                </dd>
              </div>
              <div>
                <dt>Teléfono y correo</dt>
                <dd>
                  {telefonoConEspacios(solicitud.telefono)} · {solicitud.correo}
                </dd>
              </div>
              <div>
                <dt>Lugar de entrega</dt>
                <dd>{textoDireccion(solicitud.direccionEntrega)}</dd>
              </div>
              <div>
                <dt>Equipos</dt>
                {solicitud.equipos.map((l) => (
                  <dd key={l.categoriaId}>{textoLinea(l)}</dd>
                ))}
              </div>
              <div>
                <dt>Fechas</dt>
                <dd>
                  Entrega {formatoFechaHora(solicitud.fechaHoraEntrega)} · Recolección{" "}
                  {formatoFechaHora(solicitud.fechaHoraRecoleccion)}
                </dd>
              </div>
            </dl>
            <p className="nota">
              La solicitud no aparta el equipo: queda apartado cuando aceptes la cotización y pagues el anticipo.
            </p>
          </section>
        </div>

        <div className="aviso-info">
          <span className="material-symbols-rounded">info</span>
          <div>
            <strong>Enviar la solicitud no aparta el equipo</strong>
            <p>La oficina revisa tu solicitud y te manda la cotización por correo o por teléfono.</p>
          </div>
        </div>
      </div>
    </div>
  );
}