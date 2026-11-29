package mx.montacargasobregon.backend.contratos.modelo;

/**
 * Situación del contrato (HU-23). Nace Apartado al aceptar la cotización y vence solo si no se paga el
 * anticipo a tiempo. Pasa a Contratado cuando los pagos cubren el anticipo (HU-24). Cancelado es cuando el
 * cliente se arrepiente (HU-26).
 */
public enum EstadoContrato {
    APARTADO,
    APARTADO_VENCIDO,
    CONTRATADO,
    CANCELADO
}
