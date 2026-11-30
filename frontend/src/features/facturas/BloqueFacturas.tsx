import { useEffect, useState } from "react";
import { Button } from "../../components/buttons";
import { formatoFecha } from "../../utils/formato";
import AdjuntarFacturaModal from "./AdjuntarFacturaModal";
import { obtenerFacturas, urlArchivoFactura } from "./facturasApi";
import type { Facturas } from "./facturasTypes";
import { nombreFactura } from "./facturasUtils";
import "../../styles/facturas/facturas.css";

interface Props {
  ruta: string; // "/contratos/5" o "/rentas/7"
  // Al abrir el diálogo: la página quita sus avisos anteriores
  onAbrir?: () => void;
  // Después de enviar: la página muestra «Factura enviada a {correo}»
  onEnviada: (correo: string) => void;
}

// Bloque «Facturas» del contrato o de la renta (HU-25)
export default function BloqueFacturas({ ruta, onAbrir, onEnviada }: Props) {
  const [datos, setDatos] = useState<Facturas | null>(null);
  const [error, setError] = useState("");
  // Una renta de Operativo sin contrato no tiene facturas: el bloque no se muestra
  const [sinContrato, setSinContrato] = useState(false);
  const [adjuntando, setAdjuntando] = useState(false);
  // La que se acaba de adjuntar lleva la etiqueta «Nueva»
  const [recienId, setRecienId] = useState<number | null>(null);

  useEffect(() => {
    let vigente = true;
    obtenerFacturas(ruta)
      .then((d) => {
        if (vigente) setDatos(d);
      })
      .catch((e) => {
        if (!vigente) return;
        if (e instanceof Error && e.message === "Error 404") setSinContrato(true);
        else setError("No fue posible cargar las facturas.");
      });
    return () => {
      vigente = false;
    };
  }, [ruta]);

  if (sinContrato) return null;

  const lista = datos?.facturas ?? [];

  return (
    <section className="tarjeta facturas">
      <div className="facturas-titulo">
        <h2>Facturas{datos ? ` (${lista.length})` : ""}</h2>
        {datos?.puedeAdjuntar && (
          <Button
            type="button"
            variant="primary"
            onClick={() => {
              onAbrir?.();
              setAdjuntando(true);
            }}
          >
            + Adjuntar factura
          </Button>
        )}
      </div>

      {error ? (
        <p className="facturas-error">{error}</p>
      ) : !datos ? (
        <p className="facturas-texto">Cargando facturas…</p>
      ) : lista.length === 0 ? (
        <div className="facturas-vacio">
          <span className="material-symbols-rounded" aria-hidden="true">
            receipt
          </span>
          <div>
            <strong>Aún no hay facturas</strong>
            <p>Adjunta el PDF y el XML que elaboró la contadora para enviarlos al cliente.</p>
          </div>
        </div>
      ) : (
        // En celular cada renglón se ve como tarjeta (facturas.css)
        <table className="facturas-tabla">
          <thead>
            <tr>
              <th>Archivo</th>
              <th>Fecha</th>
              <th>Enviada a</th>
            </tr>
          </thead>
          <tbody>
            {lista.map((f) => (
              <tr key={f.id}>
                <td data-etiqueta="Archivo">
                  <span className="facturas-archivo">
                    <span className="material-symbols-rounded" aria-hidden="true">
                      description
                    </span>
                    <span>
                      <strong>
                        {nombreFactura(f)}
                        {f.id === recienId && <span className="facturas-nueva">Nueva</span>}
                      </strong>
                      <small>
                        <a href={urlArchivoFactura(f.id, "pdf")} target="_blank" rel="noopener noreferrer">
                          PDF
                        </a>
                        {" · "}
                        <a href={urlArchivoFactura(f.id, "xml", true)}>XML</a>
                      </small>
                    </span>
                  </span>
                </td>
                <td data-etiqueta="Fecha">{formatoFecha(f.fecha)}</td>
                <td data-etiqueta="Enviada a" className="facturas-correo">
                  {f.enviadaA}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}

      {/* HU-25, criterio 6 */}
      <p className="facturas-nota">
        El sistema no genera ni timbra facturas: solo guarda y envía los archivos.
      </p>

      {adjuntando && datos && (
        <AdjuntarFacturaModal
          ruta={ruta}
          facturas={datos}
          onCerrar={() => setAdjuntando(false)}
          onEnviada={(actualizadas, correo) => {
            setDatos(actualizadas);
            setRecienId(actualizadas.facturas[0]?.id ?? null);
            setAdjuntando(false);
            onEnviada(correo);
          }}
        />
      )}
    </section>
  );
}