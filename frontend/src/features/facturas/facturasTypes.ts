// Equivale a FacturaResponse: un renglón del bloque «Facturas» (HU-25)
export interface Factura {
  id: number;
  nombrePdf: string; // "F-001.pdf"
  nombreXml: string; // "F-001.xml"
  fecha: string; // Cuándo se adjuntó y se envió
  enviadaA: string; // El correo al que se envió
}

// Equivale a FacturasResponse: el bloque completo de un contrato o de su renta
export interface Facturas {
  contratoId: number;
  contratoFolio: string;
  cliente: string;
  correoCliente: string;
  puedeAdjuntar: boolean; // Un Apartado vencido ya no acepta facturas
  facturas: Factura[]; // De la más reciente a la más antigua
}

// Lo que se manda al adjuntar
export interface AdjuntarFactura {
  pdf: File;
  xml: File;
  para: string;
}