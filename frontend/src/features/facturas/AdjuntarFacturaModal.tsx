import { useId, useRef, useState } from "react";
import type { DragEvent, FormEvent } from "react";
import Aviso from "../../components/Aviso";
import Campo from "../../components/CampoForm";
import Modal from "../../components/Modal";
import { Button } from "../../components/buttons";
import { ErrorApi } from "../../services/apiClient";
import { textoTamano } from "../cartas/cartasUtils";
import { adjuntarFactura } from "./facturasApi";
import type { Facturas } from "./facturasTypes";
import {
  ERRORES_CORREO,
  errorCorreo,
  esPdf,
  esXml,
  FALTAN_ARCHIVOS,
  MAXIMO_FACTURA,
  PESA_DEMASIADO,
} from "./facturasUtils";

type TipoArchivo = "pdf" | "xml";
type Archivos = Record<TipoArchivo, File | null>;

const ZONAS = {
  pdf: {
    etiqueta: "PDF",
    titulo: "PDF de la factura",
    accept: ".pdf,application/pdf",
    icono: "picture_as_pdf",
    valido: esPdf,
  },
  xml: {
    etiqueta: "XML",
    titulo: "XML de la factura",
    accept: ".xml,text/xml,application/xml",
    icono: "code",
    valido: esXml,
  },
} as const;

const completos = (a: Archivos) => Boolean(a.pdf && a.xml && esPdf(a.pdf) && esXml(a.xml));

const icono = (nombre: string) => (
  <span className="material-symbols-rounded" aria-hidden="true">
    {nombre}
  </span>
);

interface Props {
  ruta: string; // "/contratos/5" o "/rentas/7"
  facturas: Facturas;
  onCerrar: () => void;
  // Regresa el bloque actualizado y el correo al que se envió
  onEnviada: (actualizadas: Facturas, correo: string) => void;
}

// Diálogo «Adjuntar factura» (HU-25): PDF y XML obligatorios y el correo del cliente editable
export default function AdjuntarFacturaModal({ ruta, facturas, onCerrar, onEnviada }: Props) {
  const idFormulario = useId();
  const [archivos, setArchivos] = useState<Archivos>({ pdf: null, xml: null });
  const [para, setPara] = useState(facturas.correoCliente ?? "");
  // Falta un archivo o no es PDF/XML: aviso rojo arriba y las zonas marcadas (HU-25, criterio 3)
  const [faltan, setFaltan] = useState(false);
  const [errorPara, setErrorPara] = useState("");
  const [errorGeneral, setErrorGeneral] = useState("");
  const [enviando, setEnviando] = useState(false);

  function elegir(tipo: TipoArchivo, archivo: File | null) {
    const siguientes = { ...archivos, [tipo]: archivo };
    setArchivos(siguientes);
    if (completos(siguientes)) setFaltan(false);
  }

  async function enviar(evento: FormEvent) {
    evento.preventDefault();
    if (enviando) return;

    const { pdf, xml } = archivos;
    const incompletos = !completos(archivos);
    const pesados = [pdf, xml].some((a) => a && a.size > MAXIMO_FACTURA);
    const problemaPara = errorCorreo(para);
    setFaltan(incompletos);
    setErrorPara(problemaPara);
    setErrorGeneral("");
    // Si algo no está bien, no se guarda nada (TC-25-04, 05 y 06)
    if (incompletos || pesados || problemaPara || !pdf || !xml) return;

    setEnviando(true);
    const correo = para.trim();
    try {
      onEnviada(await adjuntarFactura(ruta, { pdf, xml, para: correo }), correo);
    } catch (err) {
      // El backend vuelve a revisar todo
      if (err instanceof ErrorApi && err.message === FALTAN_ARCHIVOS) {
        setFaltan(true);
      } else if (err instanceof ErrorApi && ERRORES_CORREO.includes(err.message)) {
        setErrorPara(err.message);
      } else {
        setErrorGeneral(
          err instanceof ErrorApi ? err.message : "No fue posible adjuntar la factura.",
        );
      }
      setEnviando(false);
    }
  }

  const cerrar = () => {
    if (!enviando) onCerrar();
  };

  return (
    <Modal
      abierto
      className="modal-factura"
      titulo="Adjuntar factura"
      subtitulo={`Contrato ${facturas.contratoFolio} · ${facturas.cliente}`}
      onCerrar={cerrar}
      acciones={
        <>
          <Button type="button" variant="secondary" onClick={cerrar} disabled={enviando}>
            Cancelar
          </Button>
          <Button type="submit" variant="primary" form={idFormulario} disabled={enviando}>
            {enviando ? "Enviando…" : "Adjuntar y enviar"}
          </Button>
        </>
      }
    >
      <form id={idFormulario} onSubmit={enviar} noValidate className="factura-formulario">
        {faltan && <Aviso tipo="error" titulo={FALTAN_ARCHIVOS} />}
        {errorGeneral && <Aviso tipo="error" titulo={errorGeneral} />}

        <p className="factura-indicacion">
          Sube el PDF y el XML de la factura. Ambos archivos son obligatorios.
        </p>

        <div className="factura-zonas">
          {(["pdf", "xml"] as const).map((tipo) => (
            <ZonaArchivo
              key={tipo}
              tipo={tipo}
              archivo={archivos[tipo]}
              marcada={faltan}
              onElegir={(archivo) => elegir(tipo, archivo)}
              onQuitar={() => elegir(tipo, null)}
            />
          ))}
        </div>

        <Campo
          etiqueta="Correo del cliente"
          obligatorio
          type="email"
          inputMode="email"
          maxLength={150}
          placeholder="correo@empresa.com"
          value={para}
          error={errorPara}
          onChange={(valor) => {
            setPara(valor);
            setErrorPara("");
          }}
        />
        <p className="factura-ayuda">
          Puedes cambiarlo si la factura va a otro correo, por ejemplo el de compras.
        </p>
      </form>
    </Modal>
  );
}

interface ZonaProps {
  tipo: TipoArchivo;
  archivo: File | null;
  marcada: boolean; // Se presionó «Adjuntar y enviar» con archivos faltantes
  onElegir: (archivo: File) => void;
  onQuitar: () => void;
}

// Zona para arrastrar o seleccionar un archivo; ya elegido, muestra su nombre y tamaño
function ZonaArchivo({ tipo, archivo, marcada, onElegir, onQuitar }: ZonaProps) {
  const zona = ZONAS[tipo];
  const entrada = useRef<HTMLInputElement>(null);
  const idEntrada = useId();
  const [encima, setEncima] = useState(false);

  const formatoMal = archivo !== null && !zona.valido(archivo);
  const pesado = archivo !== null && !formatoMal && archivo.size > MAXIMO_FACTURA;
  const roja = formatoMal || pesado || (marcada && !archivo);
  const mensaje = formatoMal ? `Este archivo no es ${zona.etiqueta}.` : pesado ? PESA_DEMASIADO : "";

  const soltar = (e: DragEvent) => {
    e.preventDefault();
    setEncima(false);
    const nuevo = e.dataTransfer.files[0];
    if (nuevo) onElegir(nuevo);
  };

  return (
    <div className="factura-campo">
      <label htmlFor={idEntrada} className="factura-campo-etiqueta">
        {zona.etiqueta}
      </label>
      <input
        ref={entrada}
        id={idEntrada}
        type="file"
        className="factura-entrada"
        accept={zona.accept}
        onChange={(e) => {
          const nuevo = e.target.files?.[0];
          if (nuevo) onElegir(nuevo);
          e.target.value = ""; // Para poder volver a elegir el mismo archivo
        }}
      />

      {archivo ? (
        <div className={`factura-archivo${roja ? " factura-zona-error" : ""}`}>
          {icono(zona.icono)}
          <div>
            <p>{archivo.name}</p>
            <span>{textoTamano(archivo.size)}</span>
          </div>
          {!roja && <span className="factura-ok">{icono("check_circle")}</span>}
          <button
            type="button"
            className="factura-quitar"
            aria-label={`Quitar ${zona.etiqueta}`}
            onClick={onQuitar}
          >
            {icono("close")}
          </button>
        </div>
      ) : (
        <button
          type="button"
          className={`factura-zona${roja ? " factura-zona-error" : ""}${encima ? " factura-zona-encima" : ""}`}
          onClick={() => entrada.current?.click()}
          onDragOver={(e) => {
            e.preventDefault();
            setEncima(true);
          }}
          onDragLeave={() => setEncima(false)}
          onDrop={soltar}
        >
          {icono("upload_file")}
          <strong>{zona.titulo}</strong>
          <span>Arrastra o selecciona un archivo</span>
          <small>Máx. 10 MB</small>
        </button>
      )}

      {mensaje && <p className="factura-zona-mensaje">{mensaje}</p>}
    </div>
  );
}