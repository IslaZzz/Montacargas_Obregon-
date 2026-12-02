import { useState } from "react";
import type { FormEvent } from "react";
import { Navigate, useLocation, useNavigate } from "react-router-dom";
import Campo from "../../../components/CampoForm";
import CamposCodigoPostal from "../../../components/CamposCodigoPostal";
import { Button } from "../../../components/buttons";
import { useTitulo } from "../../../hooks/useTitulo";
import { ErrorApi } from "../../../services/apiClient";
import { textoDias } from "../cotizacionesUtils";
import { calcularDias } from "../nueva/calculo";
import { enviarSolicitud } from "./solicitudesApi";
import type { ConsultaCliente } from "./solicitudesApi";
import {
  DATOS_CONTACTO_VACIOS,
  RUTA_CONSULTA,
  borrarDatosGuardados,
  diaLargo,
  guardarDatos,
  leerDatosGuardados,
  textoLinea,
} from "./solicitudesUtils";
import "../../../styles/cotizaciones/solicitudes.css";

const OBLIGATORIO = "Este dato es obligatorio";
const CORREO_VALIDO = /^[^@\s]+@[^@\s]+\.[^@\s]+$/;
const CAMPOS_DIRECCION = ["calle", "numero", "codigoPostal", "colonia", "ciudad", "estado"] as const;

// Deja solo dígitos y corta al máximo
const soloDigitos = (valor: string, max: number) =>
  valor.replace(/\D/g, "").slice(0, max);

export default function SolicitarCotizacion() {
  useTitulo("Pide tu cotización");

  // Los datos de la consulta llegan al navegar; sin ellos no hay qué solicitar
  const consulta = useLocation().state as ConsultaCliente | null;
  if (!consulta || consulta.lineas.length === 0) return <Navigate to={RUTA_CONSULTA} replace />;

  return <Formulario consulta={consulta} />;
}

function Formulario({ consulta }: { consulta: ConsultaCliente }) {
  const navigate = useNavigate();
  const { lineas, desde, hasta } = consulta;
  const dias = calcularDias(desde, hasta);

  // Los datos de contacto vienen de la última solicitud, si el cliente lo permitió;
  // las fechas son las de la consulta y la hora empieza en horario de oficina
  const [datos, setDatos] = useState(() => ({
    ...leerDatosGuardados(),
    fechaHoraEntrega: `${desde}T09:00`,
    fechaHoraRecoleccion: `${hasta}T17:00`,
  }));

  // Casilla «Recordar mis datos» y enlace para borrarlos
  const [recordar, setRecordar] = useState(true);
  const [hayGuardados, setHayGuardados] = useState(() =>
    Object.values(leerDatosGuardados()).some((valor) => valor),
  );

  // True después de pulsar Enviar solicitud
  const [enviado, setEnviado] = useState(false);
  const [enviando, setEnviando] = useState(false);

  // Errores del backend: los de cada campo van debajo de él; los demás, en el aviso
  const [erroresServidor, setErroresServidor] = useState<Record<string, string>>({});
  const [mensajeServidor, setMensajeServidor] = useState("");

  // Revisa los datos antes de enviar
  function validar() {
    const e: Record<string, string> = {};
    const vacio = (valor: string) => !valor.trim();

    if (vacio(datos.nombre)) e.nombre = OBLIGATORIO;
    if (vacio(datos.apellidoPaterno)) e.apellidoPaterno = OBLIGATORIO;
    if (vacio(datos.empresa)) e.empresa = OBLIGATORIO;

    if (vacio(datos.telefono)) e.telefono = OBLIGATORIO;
    else if (datos.telefono.length !== 10) e.telefono = "Escribe un teléfono de 10 dígitos";

    if (vacio(datos.correo)) e.correo = OBLIGATORIO;
    else if (!CORREO_VALIDO.test(datos.correo.trim()))
      e.correo = "Escribe un correo válido, por ejemplo nombre@empresa.com";

    for (const campo of CAMPOS_DIRECCION) {
      if (vacio(datos[campo])) e[campo] = OBLIGATORIO;
    }

    // Solo se puede cambiar la hora: el día es el que se consultó
    if (!datos.fechaHoraEntrega) e.fechaHoraEntrega = OBLIGATORIO;
    else if (!datos.fechaHoraEntrega.startsWith(desde))
      e.fechaHoraEntrega = `La entrega debe ser el ${diaLargo(desde)}`;

    if (!datos.fechaHoraRecoleccion) e.fechaHoraRecoleccion = OBLIGATORIO;
    else if (!datos.fechaHoraRecoleccion.startsWith(hasta))
      e.fechaHoraRecoleccion = `La recolección debe ser el ${diaLargo(hasta)}`;
    else if (datos.fechaHoraEntrega && datos.fechaHoraRecoleccion <= datos.fechaHoraEntrega)
      e.fechaHoraRecoleccion = "La recolección debe ser después de la entrega";

    return e;
  }

  // Los errores se muestran solo después de intentar enviar
  const errores = enviado ? { ...erroresServidor, ...validar() } : {};
  const total = Object.keys(errores).length;

  const quitarErrorServidor = (campo: string) =>
    setErroresServidor((actuales) => {
      if (!(campo in actuales)) return actuales;
      const resto = { ...actuales };
      delete resto[campo];
      return resto;
    });

  // Cambia un dato y quita el error que el backend marcó en él
  const cambiar = (campo: keyof typeof datos, valor: string) => {
    setDatos({ ...datos, [campo]: valor });
    quitarErrorServidor(campo);
  };

  // El código postal llena colonia, ciudad y estado
  const llenarDireccion = (encontrado: { colonia: string; ciudad: string; estado: string }) => {
    setDatos((actuales) => ({ ...actuales, ...encontrado }));
    quitarErrorServidor("colonia");
    quitarErrorServidor("ciudad");
    quitarErrorServidor("estado");
  };

  // Quita lo guardado y deja vacíos los campos de contacto
  const borrarMisDatos = () => {
    borrarDatosGuardados();
    setHayGuardados(false);
    setDatos((actuales) => ({ ...actuales, ...DATOS_CONTACTO_VACIOS }));
  };

  async function enviar(e: FormEvent) {
    e.preventDefault();
    setEnviado(true);
    setErroresServidor({});
    setMensajeServidor("");

    // Si falta algo o tiene mal formato no se envía
    if (Object.keys(validar()).length > 0) {
      window.scrollTo({ top: 0, behavior: "smooth" });
      return;
    }

    setEnviando(true);
    try {
      const solicitud = await enviarSolicitud({
        nombre: datos.nombre.trim(),
        apellidoPaterno: datos.apellidoPaterno.trim(),
        apellidoMaterno: datos.apellidoMaterno.trim() || null,
        empresa: datos.empresa.trim(),
        telefono: datos.telefono,
        correo: datos.correo.trim(),
        direccionEntrega: {
          calle: datos.calle.trim(),
          numero: datos.numero.trim(),
          colonia: datos.colonia.trim(),
          ciudad: datos.ciudad.trim(),
          estado: datos.estado.trim(),
          codigoPostal: datos.codigoPostal.trim(),
        },
        equipos: lineas.map((l) => ({ categoriaId: l.categoriaId, cantidad: l.cantidad })),
        fechaHoraEntrega: datos.fechaHoraEntrega,
        fechaHoraRecoleccion: datos.fechaHoraRecoleccion,
      });

      // Con la casilla marcada se recuerdan los datos; sin ella se borra lo anterior
      if (recordar) {
        guardarDatos({
          nombre: datos.nombre.trim(),
          apellidoPaterno: datos.apellidoPaterno.trim(),
          apellidoMaterno: datos.apellidoMaterno.trim(),
          empresa: datos.empresa.trim(),
          telefono: datos.telefono,
          correo: datos.correo.trim(),
          calle: datos.calle.trim(),
          numero: datos.numero.trim(),
          codigoPostal: datos.codigoPostal.trim(),
          colonia: datos.colonia.trim(),
          ciudad: datos.ciudad.trim(),
          estado: datos.estado.trim(),
        });
      } else {
        borrarDatosGuardados();
      }

      // replace: al regresar no se vuelve al formulario ya enviado
      navigate("/solicitud/registrada", { replace: true, state: { solicitud } });
    } catch (err) {
      // Cada error del backend se marca en su campo; si no es de un campo, va al aviso
      const porCampo: Record<string, string> = {};
      if (err instanceof ErrorApi) {
        for (const [campo, texto] of Object.entries(err.errores)) {
          const llave = campo.replace(/^direccionEntrega\./, "");
          if (llave in datos) porCampo[llave] = texto;
        }
      }
      setErroresServidor(porCampo);
      if (Object.keys(porCampo).length === 0) {
        setMensajeServidor(
          err instanceof Error ? err.message : "No fue posible enviar la solicitud.",
        );
      }
      window.scrollTo({ top: 0, behavior: "smooth" });
    } finally {
      setEnviando(false);
    }
  }

  return (
    <form className="pagina-form" onSubmit={enviar} noValidate>
      <div className="pagina">
        <h1>Pide tu cotización</h1>
        <p>
          {lineas.map(textoLinea).join(", ")}. Déjanos tus datos; no necesitas cuenta.
        </p>

        {/* Aviso de error */}
        {(total > 0 || mensajeServidor) && (
          <div className="aviso-error" role="alert">
            <span className="material-symbols-rounded">error</span>
            <div>
              <strong>
                {total > 0
                  ? `No se pudo enviar: hay ${total} ${total === 1 ? "dato" : "datos"} por corregir`
                  : "No se pudo enviar la solicitud"}
              </strong>
              {total > 0 ? (
                <p>Revisa los campos marcados en rojo y vuelve a presionar "Enviar solicitud".</p>
              ) : (
                <p>{mensajeServidor}</p>
              )}
            </div>
          </div>
        )}

        <div className="solicitud-cuerpo">
          {/* Datos del cliente */}
          <section className="tarjeta">
            <h2>Tus datos</h2>
            <p className="nota">
              Todos los datos son obligatorios, excepto el apellido materno. Las fechas vienen de tu consulta; puedes cambiar la hora.
            </p>

            <div className="solicitud-campos">
              <div className="solicitud-fila">
                <Campo
                  etiqueta="Nombre(s)"
                  autoComplete="given-name"
                  placeholder="Raúl"
                  maxLength={50}
                  value={datos.nombre}
                  error={errores.nombre}
                  onChange={(v) => cambiar("nombre", v)}
                />
                <Campo
                  etiqueta="Apellido paterno"
                  autoComplete="family-name"
                  placeholder="Soto"
                  maxLength={50}
                  value={datos.apellidoPaterno}
                  error={errores.apellidoPaterno}
                  onChange={(v) => cambiar("apellidoPaterno", v)}
                />
              </div>

              <div className="solicitud-fila">
                <Campo
                  etiqueta="Apellido materno (opcional)"
                  maxLength={50}
                  placeholder="Pérez"
                  value={datos.apellidoMaterno}
                  error={errores.apellidoMaterno}
                  onChange={(v) => cambiar("apellidoMaterno", v)}
                />
                <Campo
                  etiqueta="Empresa"
                  autoComplete="organization"
                  placeholder="Constructora del Valle de Guasave"
                  maxLength={150}
                  value={datos.empresa}
                  error={errores.empresa}
                  onChange={(v) => cambiar("empresa", v)}
                />
              </div>

              <div className="solicitud-fila">
                <Campo
                  etiqueta="Teléfono"
                  type="tel"
                  inputMode="numeric"
                  autoComplete="tel"
                  maxLength={10}
                  placeholder="6872104455"
                  value={datos.telefono}
                  error={errores.telefono}
                  onChange={(v) => cambiar("telefono", soloDigitos(v, 10))}
                />
                <Campo
                  etiqueta="Correo"
                  type="email"
                  autoComplete="email"
                  placeholder="nombre@empresa.com"
                  maxLength={150}
                  value={datos.correo}
                  error={errores.correo}
                  onChange={(v) => cambiar("correo", v)}
                />
              </div>

              {/* Lugar de entrega, por partes como en la cotización */}
              <p className="campo-etiqueta">Lugar de entrega</p>
              <div className="solicitud-fila">
                <Campo
                  etiqueta="Calle"
                  maxLength={100}
                  value={datos.calle}
                  error={errores.calle}
                  onChange={(v) => cambiar("calle", v)}
                />
                <Campo
                  etiqueta="Número"
                  maxLength={10}
                  value={datos.numero}
                  error={errores.numero}
                  onChange={(v) => cambiar("numero", v)}
                />
              </div>
              <div className="solicitud-fila">
                <CamposCodigoPostal
                  codigoPostal={datos.codigoPostal}
                  colonia={datos.colonia}
                  errorCodigoPostal={errores.codigoPostal}
                  errorColonia={errores.colonia}
                  onCambiarCodigoPostal={(v) => cambiar("codigoPostal", v)}
                  onCambiarColonia={(v) => cambiar("colonia", v)}
                  onEncontrado={llenarDireccion}
                />
              </div>
              <div className="solicitud-fila">
                <Campo
                  etiqueta="Ciudad"
                  maxLength={100}
                  value={datos.ciudad}
                  error={errores.ciudad}
                  onChange={(v) => cambiar("ciudad", v)}
                />
                <Campo
                  etiqueta="Estado"
                  maxLength={50}
                  value={datos.estado}
                  error={errores.estado}
                  onChange={(v) => cambiar("estado", v)}
                />
              </div>

              {/* El navegador solo deja elegir hora dentro del día consultado */}
              <div className="solicitud-fila">
                <Campo
                  etiqueta="Fecha y hora de entrega"
                  type="datetime-local"
                  min={`${desde}T00:00`}
                  max={`${desde}T23:59`}
                  value={datos.fechaHoraEntrega}
                  error={errores.fechaHoraEntrega}
                  onChange={(v) => cambiar("fechaHoraEntrega", v)}
                />
                <Campo
                  etiqueta="Fecha y hora de recolección"
                  type="datetime-local"
                  min={`${hasta}T00:00`}
                  max={`${hasta}T23:59`}
                  value={datos.fechaHoraRecoleccion}
                  error={errores.fechaHoraRecoleccion}
                  onChange={(v) => cambiar("fechaHoraRecoleccion", v)}
                />
              </div>

              {/* Recordar los datos de contacto en este navegador */}
              <label className="solicitud-recordar">
                <input
                  type="checkbox"
                  checked={recordar}
                  onChange={(e) => setRecordar(e.target.checked)}
                />
                Recordar mis datos en este equipo
              </label>
              {hayGuardados && (
                <button type="button" className="solicitud-enlace" onClick={borrarMisDatos}>
                  Borrar mis datos
                </button>
              )}

              <div className="solicitud-botones">
                <Button type="button" variant="secondary" disabled={enviando} onClick={() => navigate(RUTA_CONSULTA)}>
                  Cancelar
                </Button>
                <Button type="submit" variant="primary" disabled={enviando}>
                  {enviando ? "Enviando…" : "Enviar solicitud"}
                </Button>
              </div>
            </div>
          </section>

          {/* Resumen de lo que se consultó */}
          <section className="tarjeta">
            <h2>Tu solicitud</h2>
            <dl className="solicitud-datos">
              <div>
                <dt>Equipos</dt>
                {lineas.map((l) => (
                  <dd key={l.categoriaId}>{textoLinea(l)}</dd>
                ))}
              </div>
              <div>
                <dt>Entrega</dt>
                <dd>{diaLargo(desde)}</dd>
              </div>
              <div>
                <dt>Recolección</dt>
                <dd>{diaLargo(hasta)}</dd>
              </div>
              {dias !== null && (
                <div>
                  <dt>Duración</dt>
                  <dd>{textoDias(dias)}</dd>
                </div>
              )}
            </dl>
            <p className="nota">
              El precio te lo manda la oficina en la cotización. Pedirla no te compromete a rentar.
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
    </form>
  );
}