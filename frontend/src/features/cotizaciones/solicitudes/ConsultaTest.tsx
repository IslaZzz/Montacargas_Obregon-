import { useNavigate } from "react-router-dom";
import { Button } from "../../../components/buttons";
import type { ConsultaCliente } from "./solicitudesApi";

// Solo para probar la HU-10 mientras no exista la consulta pública (HU-31). Borrar al integrarla.
// Use ids de categorías que tengan equipos operativos y libres en esas fechas, con cantidades que no las excedan
const CONSULTA: ConsultaCliente = {
  lineas: [
    { categoriaId: 1, categoria: "Montacargas", cantidad: 2 },
    { categoriaId: 2, categoria: "Grúas", cantidad: 1 },
  ],
  desde: "2026-12-14",
  hasta: "2026-12-18",
};

export default function ConsultaProvisional() {
  const navigate = useNavigate();
  return (
    <div className="pagina">
      <h1>Consulta disponibilidad (provisional)</h1>
      <Button type="button" variant="primary" onClick={() => navigate("/solicitud", { state: CONSULTA })}>
        Solicitar cotización
      </Button>
    </div>
  );
}