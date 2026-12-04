import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import Aviso from "../../components/Aviso";
import BarraAccion from "../../components/BarraAccion";
import BarraSuperior from "../../components/BarraSuperior";
import Boton from "../../components/Boton";
import Cargando from "../../components/Cargando";
import Chip from "../../components/Chip";
import { Dato, ListaDatos } from "../../components/Datos";
import Encabezado from "../../components/Encabezado";
import Icono from "../../components/Icono";
import { conNotificacion } from "../../components/Notificacion";
import Pantalla from "../../components/Pantalla";
import { Tarjeta } from "../../components/Tarjeta";
import CampoFotos from "../../components/formulario/CampoFotos";
import CampoNota from "../../components/formulario/CampoNota";
import CampoTexto from "../../components/formulario/CampoTexto";
import { mensajeDeError } from "../../services/api";
import { listarFotos, subirFoto } from "../../services/fotosApi";
import type { Foto } from "../../services/fotosApi";
import { atenderTarea } from "./mantenimientosApi";
import { NOMBRE_ESTADO, TONO_ESTADO, posicionDeTarea } from "./mantenimientosTypes";
import { useMantenimiento } from "./useMantenimiento";

// Lo escrito en la tarea se guarda en el celular hasta que se guarda la atención; las fotos ya quedan en el servidor
type Borrador = { trabajo: string; refacciones: string; tiempo: string; observaciones: string };
const claveBorrador = (tareaId: number) => `borrador-tarea-${tareaId}`;

function leerBorrador(tareaId: number): Borrador | null {
  try {
    const texto = localStorage.getItem(claveBorrador(tareaId));
    return texto ? (JSON.parse(texto) as Borrador) : null;
  } catch {
    return null;
  }
}

function guardarBorrador(tareaId: number, borrador: Borrador) {
  try {
    localStorage.setItem(claveBorrador(tareaId), JSON.stringify(borrador));
  } catch {
    // Sin almacenamiento la tarea sigue funcionando, solo sin borrador
  }
}

function borrarBorrador(tareaId: number) {
  try {
    localStorage.removeItem(claveBorrador(tareaId));
  } catch {
    // Nada que hacer
  }
}

/**
 * OHU19: registrar lo que se hizo en una tarea. Si ya estaba atendida, se corrige.
 * Pide el trabajo realizado y las 4 fotos (criterios 8, 11 a 13).
 */
export default function AtenderTarea() {
  const navigate = useNavigate();
  const { id, mantenimiento, tarea, error } = useMantenimiento();

  const [trabajo, setTrabajo] = useState("");
  const [refacciones, setRefacciones] = useState("");
  const [tiempo, setTiempo] = useState("");
  const [observaciones, setObservaciones] = useState("");
  const [fotos, setFotos] = useState<Record<string, Foto>>({});
  const [intentado, setIntentado] = useState(false);
  const [enviando, setEnviando] = useState(false);
  const [fallo, setFallo] = useState<string | null>(null);
  const [borradorListo, setBorradorListo] = useState(false); // Ya se cargó el borrador; desde aquí se guarda

  // Empieza con el borrador si hay uno; si no, con lo que ya se había guardado al atenderla
  useEffect(() => {
    if (!tarea) return;
    const borrador = leerBorrador(tarea.id);
    setTrabajo(borrador?.trabajo ?? tarea.trabajoRealizado ?? "");
    setRefacciones(borrador?.refacciones ?? tarea.refacciones ?? "");
    setTiempo(borrador?.tiempo ?? tarea.tiempoInvertido ?? "");
    setObservaciones(borrador?.observaciones ?? tarea.observaciones ?? "");
    setBorradorListo(true);
    listarFotos("TAREA_MANTENIMIENTO", tarea.id)
      .then((subidas) => setFotos(Object.fromEntries(subidas.map((f) => [f.etiqueta, f]))))
      .catch(() => setFotos({}));
  }, [tarea]);

  // Cada cambio queda en el borrador, así que salir con la flecha no pierde lo escrito
  useEffect(() => {
    if (tarea && borradorListo) guardarBorrador(tarea.id, { trabajo, refacciones, tiempo, observaciones });
  }, [tarea, borradorListo, trabajo, refacciones, tiempo, observaciones]);

  const volver = `/mantenimientos/${id}`;

  if (error || !mantenimiento || !tarea) {
    return (
      <Pantalla barraSuperior={<BarraSuperior atras={volver} titulo="Atender tarea" />}>
        {error ? <Aviso tipo="error" titulo={error} /> : <Cargando />}
      </Pantalla>
    );
  }

  const editando = tarea.estado === "ATENDIDA";
  const fotosFaltantes = mantenimiento.fotosPorTarea.filter((n) => !fotos[n]).length;
  const camposFaltantes = trabajo.trim() ? 0 : 1;

  // "Faltan 1 campo y 2 fotos"
  function textoFaltantes(): string {
    const partes = [];
    if (camposFaltantes > 0) partes.push(`${camposFaltantes} campo`);
    if (fotosFaltantes > 0) partes.push(`${fotosFaltantes} foto${fotosFaltantes === 1 ? "" : "s"}`);
    return partes.length === 0 ? "Completo" : `Falta${camposFaltantes + fotosFaltantes === 1 ? "" : "n"} ${partes.join(" y ")}`;
  }

  async function guardar() {
    if (!tarea) return;
    if (camposFaltantes > 0 || fotosFaltantes > 0) {
      setIntentado(true);
      return;
    }
    setEnviando(true);
    setFallo(null);
    try {
      await atenderTarea(id, tarea.id, {
        trabajoRealizado: trabajo.trim(),
        refacciones: refacciones.trim() || null,
        tiempoInvertido: tiempo.trim() || null,
        observaciones: observaciones.trim() || null,
      });
      borrarBorrador(tarea.id);
      navigate(volver, conNotificacion(editando ? "Cambios guardados" : `${tarea.titulo}: atendida`));
    } catch (e) {
      setFallo(mensajeDeError(e, "No se pudo guardar la atención."));
      setEnviando(false);
    }
  }

  return (
    <Pantalla
      barraSuperior={
        <BarraSuperior
          atras={volver}
          titulo={`Equipo ${mantenimiento.unidad}`}
          chip={
            <Chip tono={TONO_ESTADO[mantenimiento.estado] ?? "azul"}>
              {NOMBRE_ESTADO[mantenimiento.estado] ?? "En curso"}
            </Chip>
          }
        />
      }
      barraAccion={
        <BarraAccion
          progreso={{
            texto: `${posicionDeTarea(mantenimiento, tarea)}. ${textoFaltantes()}`,
            valor: (mantenimiento.tareas.findIndex((t) => t.id === tarea.id) + 1) / mantenimiento.tareas.length,
          }}
        >
          {fallo && <Aviso tipo="error" titulo={fallo} />}
          <Boton icono="save" cargando={enviando} onClick={guardar}>
            Guardar atención
          </Boton>
        </BarraAccion>
      }
    >
      <Encabezado titulo={editando ? "Editar tarea" : "Atender tarea"}>
        <span>{tarea.titulo}</span>
      </Encabezado>

      <Tarjeta>
        <h3>{tarea.origen === "AGREGADA" ? "Agregada por ti" : "Hallazgo"}</h3>
        <ListaDatos>
          <Dato etiqueta="Qué se encontró" apilado>
            {tarea.hallazgo ?? tarea.titulo}
          </Dato>
          {tarea.componente && <Dato etiqueta="Componente">{tarea.componente}</Dato>}
          {tarea.accionSugerida && (
            <Dato etiqueta="Acción sugerida" apilado>
              {tarea.accionSugerida}
            </Dato>
          )}
        </ListaDatos>
      </Tarjeta>

      {tarea.incidencia && (
        <Aviso tipo="error" titulo="Tiene una incidencia">
          {tarea.incidencia}
        </Aviso>
      )}

      <CampoNota
        etiqueta="Trabajo realizado"
        obligatorio
        placeholder="Ej. Se cambió la manguera hidráulica"
        valor={trabajo}
        onCambio={setTrabajo}
        maximo={500}
        error={intentado && !trabajo.trim() ? "Describe el trabajo realizado" : undefined}
      />
      <CampoTexto
        etiqueta="Refacciones y materiales (opcional)"
        placeholder="Ej. Manguera 1/2 in, abrazaderas"
        maxLength={255}
        valor={refacciones}
        onCambio={setRefacciones}
      />
      <CampoTexto
        etiqueta="Tiempo invertido (opcional)"
        placeholder="Ej. 1 h 30 min"
        maxLength={50}
        valor={tiempo}
        onCambio={setTiempo}
      />
      <CampoFotos
        etiqueta="Fotos de esta tarea"
        obligatorio
        requeridas={mantenimiento.fotosPorTarea}
        subidas={fotos}
        error={intentado && fotosFaltantes > 0 ? "Toma las 4 fotos de la tarea" : undefined}
        onSubir={async (etiqueta, archivo) => {
          const foto = await subirFoto("TAREA_MANTENIMIENTO", tarea.id, etiqueta, archivo);
          setFotos((actual) => ({ ...actual, [etiqueta]: foto }));
        }}
      />
      <CampoNota etiqueta="Observaciones (opcional)" valor={observaciones} onCambio={setObservaciones} maximo={500} />

      {/* F-50: también en "Editar tarea", por si se dio por atendida por error */}
      <button type="button" className="boton-texto" onClick={() => navigate(`${volver}/tareas/${tarea.id}/incidencia`)}>
        <Icono nombre="report" />
        No puedo completar esta tarea
      </button>
    </Pantalla>
  );
}