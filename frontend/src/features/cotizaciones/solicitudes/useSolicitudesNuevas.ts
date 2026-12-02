import { useEffect, useState } from "react";
import { totalSolicitudesNuevas } from "./solicitudesApi";

const CADA_MINUTO_MS = 60_000;

// Cuántas solicitudes están en «Nueva», para el contador del menú
export function useSolicitudesNuevas() {
  const [total, setTotal] = useState(0);

  useEffect(() => {
    let vigente = true;
    const cargar = () =>
      totalSolicitudesNuevas()
        .then((n) => vigente && setTotal(n))
        .catch(() => {});
    cargar();
    const temporizador = setInterval(cargar, CADA_MINUTO_MS);
    return () => {
      vigente = false;
      clearInterval(temporizador);
    };
  }, []);

  return total;
}