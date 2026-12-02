import { useCallback, useEffect, useState } from "react";
import { listarSolicitudes } from "../cotizaciones/solicitudes/solicitudesApi";
import type { SolicitudResumen } from "../cotizaciones/solicitudes/solicitudesTypes";

const INTERVALO_MS = 60_000;
const CLAVE = "solicitudesVistas";

function leerVistas(): number[] {
  try {
    return JSON.parse(localStorage.getItem(CLAVE) ?? "[]") as number[];
  } catch {
    return [];
  }
}

function guardarVistas(ids: number[]) {
  try {
    localStorage.setItem(CLAVE, JSON.stringify(ids));
  } catch {
    // Sin almacenamiento: los avisos se vuelven a ver como nuevos
  }
}

// Las solicitudes en «Nueva»; cada una avisa hasta que se abre o se marca como leída
export function useAvisosSolicitudes() {
  const [avisos, setAvisos] = useState<SolicitudResumen[]>([]);
  const [vistas, setVistas] = useState<number[]>(leerVistas);

  useEffect(() => {
    let activo = true;
    const cargar = () =>
      listarSolicitudes("NUEVA")
        .then((lista) => activo && setAvisos(lista))
        .catch(() => {});
    cargar();
    const intervalo = setInterval(cargar, INTERVALO_MS);
    return () => {
      activo = false;
      clearInterval(intervalo);
    };
  }, []);

  const esNuevo = (id: number) => !vistas.includes(id);
  const noLeidos = avisos.filter((a) => esNuevo(a.id)).length;

  const marcarLeido = useCallback((id: number) => {
    setVistas((actuales) => {
      if (actuales.includes(id)) return actuales;
      const nuevas = [...actuales, id];
      guardarVistas(nuevas);
      return nuevas;
    });
  }, []);

  const marcarComoLeidos = useCallback(() => {
    setVistas((actuales) => {
      const nuevas = [...new Set([...actuales, ...avisos.map((a) => a.id)])];
      guardarVistas(nuevas);
      return nuevas;
    });
  }, [avisos]);

  return { avisos, noLeidos, esNuevo, marcarLeido, marcarComoLeidos };
}