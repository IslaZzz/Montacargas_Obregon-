package mx.montacargasobregon.backend.avisos.modelo;

/**
 * Qué pasó en la operación. TAREA_REASIGNADA le llega al operador; RENTA_CANCELADA, a la oficina y al operador
 * que tenía asignado un traslado de esa renta; los demás, a la oficina.
 */
public enum TipoAvisoOperacion {
    TRASLADO_INICIADO,      // El operador salió con los equipos de una entrega
    ENTREGA_REGISTRADA,     // Los equipos quedaron con el cliente
    RECOLECCION_CONFIRMADA, // El operador recogió los equipos y van de regreso
    EQUIPOS_RECIBIDOS,      // Los equipos llegaron a la oficina y esperan su revisión
    TAREA_REASIGNADA,       // La oficina le pasó la tarea a otro operador
    TAREA_NO_COMPLETADA,    // El mecánico no pudo completar una tarea de mantenimiento
    RENTA_CANCELADA,        // El cliente canceló el contrato antes de la entrega (HU-26)
    EQUIPO_LISTO,           // La revisión de salida terminó sin falla: el equipo está listo para entrega
    FALLA_REPORTADA,        // La revisión de salida encontró una falla: hay que asignar el mantenimiento
    REGRESO_CON_DANOS       // El equipo regresó peor que como salió
}