import type { ReactNode } from 'react';
import '../styles/buttons-chips.css';

export type ChipCategory =
  | 'renta'
  | 'equipo'
  | 'carta'
  | 'traslado'
  | 'mantenimiento'
  | 'cotizacion'
  | 'contrato'
  | 'revision'
  | 'solicitud';

export type ChipStatus =
  | 'programado'
  | 'en-curso'
  | 'disponible'
  | 'mantenimiento'
  | 'preparacion'
  | 'fuera-servicio'
  | 'enviada'
  | 'generada'
  | 'borrador'
  | 'pendiente'
  | 'translado'
  | 'ok'
  | 'sin-asignar'
  | 'asignado'
  | 'en-proceso'
  | 'finalizado'
  | 'cancelado'
  | 'aceptada'
  | 'no-aceptada'
  | 'salida'
  | 'regreso'
  | 'sin-novedad'
  | 'con-observaciones'
  | 'requiere-mantenimiento'
  | 'entrega'
  | 'recoleccion'
  | 'en-autorizacion'
  | 'autorizada'
  | 'rechazada'
  | 'vencida'
  | 'apartado'
  | 'apartado-vencido'
  | 'contratado'
  | 'nueva'
  | 'convertida'
  | 'descartada'
  | 'cerrada'
  | 'cobro-registrado'
  ;

interface ChipProps {
  category: ChipCategory;
  status: ChipStatus;
  children?: ReactNode;
  className?: string;
}

const chipClasses: Record<ChipCategory, Partial<Record<ChipStatus, string>>> = {
  renta: {
    programado: 'chip-programado',
    'en-curso': 'chip-en-curso',
    cerrada: 'chip-renta-cerrada',
    'cobro-registrado': 'chip-cobro-registrado',
    cancelado: 'chip-mantenimiento-cancelado',
  },

  equipo: {
    disponible: 'chip-equipo-disponible',
    mantenimiento: 'chip-equipo-mantenimiento',
    preparacion: 'chip-equipo-preparacion',
    'fuera-servicio': 'chip-equipo-fuera-servicio',
  },

  carta: {
    enviada: 'chip-carta-enviada',
    generada: 'chip-carta-generada',
    borrador: 'chip-borrador',
  },

  // Entrega y recolección usan los mismos colores que salida y regreso en revisiones
  traslado: {
    pendiente: 'chip-pendiente',
    translado: 'chip-translado',
    ok: 'chip-ok',
    'sin-asignar': 'chip-mantenimiento-sin-asignar',
    entrega: 'chip-equipo-disponible',
    recoleccion: 'chip-carta-generada',
  },

  mantenimiento: {
    'sin-asignar': 'chip-mantenimiento-sin-asignar',
    asignado: 'chip-mantenimiento-asignado',
    'en-proceso': 'chip-mantenimiento-en-proceso',
    finalizado: 'chip-mantenimiento-finalizado',
    cancelado: 'chip-mantenimiento-cancelado',
  },

  cotizacion: {
    borrador: 'chip-cotizacion chip-cotizacion-borrador',
    'en-autorizacion': 'chip-cotizacion chip-cotizacion-en-autorizacion',
    enviada: 'chip-cotizacion chip-cotizacion-enviada',
    aceptada: 'chip-cotizacion chip-cotizacion-aceptada',
    'no-aceptada': 'chip-cotizacion chip-cotizacion-no-aceptada',
    autorizada: 'chip-cotizacion chip-cotizacion-autorizada',
    rechazada: 'chip-cotizacion chip-cotizacion-rechazada',
    vencida: 'chip-cotizacion chip-cotizacion-vencida',
  },

  // Mismo formato que la cotización (HU-23): Apartado en amarillo, Apartado vencido en gris,
  // Contratado en verde como Aceptada (HU-24) y Cancelado en rojo (HU-26)
  contrato: {
    apartado: 'chip-cotizacion chip-contrato-apartado',
    'apartado-vencido': 'chip-cotizacion chip-cotizacion-vencida',
    contratado: 'chip-cotizacion chip-cotizacion-aceptada',
    cancelado: 'chip-cotizacion chip-cotizacion-rechazada',
  },

  // Mismos colores que mantenimientos para los estados; los demás reutilizan clases existentes
  revision: {
    'sin-asignar': 'chip-mantenimiento-sin-asignar',
    asignado: 'chip-mantenimiento-asignado',
    'en-proceso': 'chip-mantenimiento-en-proceso',
    finalizado: 'chip-mantenimiento-finalizado',
    cancelado: 'chip-mantenimiento-cancelado',
    salida: 'chip-equipo-disponible',
    regreso: 'chip-carta-generada',
    'sin-novedad': 'chip-ok',
    'con-observaciones': 'chip-pendiente',
    'requiere-mantenimiento': 'chip-equipo-fuera-servicio',
  },

  // Nueva en amarillo como Apartado, Convertida en verde como Aceptada, Descartada en gris como Vencida
  solicitud: {
    nueva: 'chip-cotizacion chip-contrato-apartado',
    convertida: 'chip-cotizacion chip-cotizacion-aceptada',
    descartada: 'chip-cotizacion chip-cotizacion-vencida',
  },
};

const defaultLabels: Record<ChipStatus, string> = {
  programado: 'Programado',
  'en-curso': 'En curso',
  disponible: 'Disponible',
  mantenimiento: 'Mantenimiento',
  preparacion: 'Preparación',
  'fuera-servicio': 'Fuera de servicio',
  enviada: 'Enviada',
  generada: 'Generada',
  borrador: 'Borrador',
  pendiente: 'Pendiente',
  translado: 'En traslado',
  ok: 'Completado',
  'sin-asignar': 'Sin asignar',
  asignado: 'Asignado',
  'en-proceso': 'En progreso',
  finalizado: 'Finalizado',
  cancelado: 'Cancelado',
  aceptada: 'Aceptada',
  'no-aceptada': 'No aceptada',
  salida: 'Salida',
  regreso: 'Regreso',
  'sin-novedad': 'Sin novedad',
  'con-observaciones': 'Con observaciones',
  'requiere-mantenimiento': 'Requiere mantenimiento',
  entrega: 'Entrega',
  recoleccion: 'Recolección',
  'en-autorizacion': 'En autorización',
  autorizada: 'Autorizada',
  rechazada: 'Rechazada',
  vencida: 'Vencida',
  apartado: 'Apartado',
  'apartado-vencido': 'Apartado vencido',
  contratado: 'Contratado',
  nueva: 'Nueva',
  convertida: 'Convertida',
  descartada: 'Descartada',
  cerrada: 'Cerrada',
  'cobro-registrado': 'Cobro registrado',
};

// La clase de colores de un chip, para reutilizarla fuera de él (por ejemplo, el punto de un filtro)
export const claseDeChip = (category: ChipCategory, status: ChipStatus) =>
  chipClasses[category][status] ?? '';

export default function Chip({
  category,
  status,
  children,
  className = '',
}: ChipProps) {
  const variantClass = chipClasses[category][status];

  if (!variantClass) {
    console.error(
      `El estado "${status}" no pertenece a la categoría "${category}".`
    );

    return null;
  }

  return (
    <span className={`chip ${variantClass} ${className}`.trim()}>
      {children ?? defaultLabels[status]}
    </span>
  );
}