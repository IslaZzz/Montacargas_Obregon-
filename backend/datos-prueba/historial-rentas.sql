-- Datos de prueba del historial de rentas (OHU-22): rentas de meses pasados para filtrar, ordenar e imprimir.
-- Requiere correr antes datos-iniciales.sql y cotizaciones.sql (clientes, razones sociales y equipos).
-- Se puede correr varias veces: solo agrega lo que falte. Las fechas son relativas al mes en curso.
--
--   R-1901  Cerrada    hace 3 meses   MC-07 y MC-11   Constructora Yaqui
--   R-1902  Cerrada    hace 2 meses   GR-02           Obras del Mayo
--   R-1903  Cancelada  el mes pasado  PT-03           Carlos Ramírez   (no cuenta en el resumen del mes)
--   R-1904  En curso   del mes pasado a la próxima semana   MC-16   Constructora Yaqui
--           (cuenta como «En renta» en el resumen de este mes)

USE montacargas_obregon;

SET @mes = DATE_FORMAT(CURDATE(), '%Y-%m-01');

-- Toda renta sale de una cotización aceptada (HU-37): COT-R1901 es la de R-1901
SET @falta = NOT EXISTS (SELECT 1 FROM cotizaciones WHERE folio = 'COT-R1901'),
    @entrega = TIMESTAMP(@mes - INTERVAL 3 MONTH + INTERVAL 4 DAY, '08:00:00'),
    @recoleccion = TIMESTAMP(@mes - INTERVAL 3 MONTH + INTERVAL 18 DAY, '16:00:00');
INSERT INTO direcciones_obra (calle, numero, colonia, ciudad, estado, codigo_postal)
SELECT 'Calle Sinaloa', '410', 'Centro', 'Cd. Obregón', 'Sonora', '85000' FROM DUAL WHERE @falta;
INSERT INTO cotizaciones (folio, cliente_id, razon_social_id, fecha_entrega, fecha_recoleccion, direccion_obra_id,
                          contacto_obra, telefono_contacto, traslado_entrega, traslado_recoleccion,
                          subtotal, iva, total, precio_definido, estado, fecha_creacion, fecha_envio, fecha_respuesta)
SELECT 'COT-R1901', c.id, (SELECT MIN(rs.id) FROM razones_sociales rs WHERE rs.cliente_id = c.id),
       @entrega, @recoleccion, LAST_INSERT_ID(), 'Juan Pérez', '6441234567', 0.00, 0.00,
       0.00, 0.00, 0.00, 1, 'ACEPTADA',
       @entrega - INTERVAL 7 DAY, @entrega - INTERVAL 6 DAY, DATE(@entrega - INTERVAL 5 DAY)
FROM clientes c WHERE c.correo = 'juan.perez@constructorayaqui.mx' AND @falta;

SET @falta = NOT EXISTS (SELECT 1 FROM cotizaciones WHERE folio = 'COT-R1902'),
    @entrega = TIMESTAMP(@mes - INTERVAL 2 MONTH + INTERVAL 9 DAY, '08:00:00'),
    @recoleccion = TIMESTAMP(@mes - INTERVAL 2 MONTH + INTERVAL 23 DAY, '16:00:00');
INSERT INTO direcciones_obra (calle, numero, colonia, ciudad, estado, codigo_postal)
SELECT 'Blvd. Rodolfo Elías Calles', '1200', 'Centro', 'Cd. Obregón', 'Sonora', '85000' FROM DUAL WHERE @falta;
INSERT INTO cotizaciones (folio, cliente_id, razon_social_id, fecha_entrega, fecha_recoleccion, direccion_obra_id,
                          contacto_obra, telefono_contacto, traslado_entrega, traslado_recoleccion,
                          subtotal, iva, total, precio_definido, estado, fecha_creacion, fecha_envio, fecha_respuesta)
SELECT 'COT-R1902', c.id, (SELECT MIN(rs.id) FROM razones_sociales rs WHERE rs.cliente_id = c.id),
       @entrega, @recoleccion, LAST_INSERT_ID(), 'María López', '6449876543', 0.00, 0.00,
       0.00, 0.00, 0.00, 1, 'ACEPTADA',
       @entrega - INTERVAL 7 DAY, @entrega - INTERVAL 6 DAY, DATE(@entrega - INTERVAL 5 DAY)
FROM clientes c WHERE c.correo = 'compras@obrasdelmayo.mx' AND @falta;

SET @falta = NOT EXISTS (SELECT 1 FROM cotizaciones WHERE folio = 'COT-R1903'),
    @entrega = TIMESTAMP(@mes - INTERVAL 1 MONTH + INTERVAL 5 DAY, '08:00:00'),
    @recoleccion = TIMESTAMP(@mes - INTERVAL 1 MONTH + INTERVAL 12 DAY, '16:00:00');
INSERT INTO direcciones_obra (calle, numero, colonia, ciudad, estado, codigo_postal)
SELECT 'Calle Jalisco', '518', 'Centro', 'Navojoa', 'Sonora', '85800' FROM DUAL WHERE @falta;
INSERT INTO cotizaciones (folio, cliente_id, razon_social_id, fecha_entrega, fecha_recoleccion, direccion_obra_id,
                          contacto_obra, telefono_contacto, traslado_entrega, traslado_recoleccion,
                          subtotal, iva, total, precio_definido, estado, fecha_creacion, fecha_envio, fecha_respuesta)
SELECT 'COT-R1903', c.id, (SELECT MIN(rs.id) FROM razones_sociales rs WHERE rs.cliente_id = c.id),
       @entrega, @recoleccion, LAST_INSERT_ID(), 'Carlos Ramírez', '6445551234', 0.00, 0.00,
       0.00, 0.00, 0.00, 1, 'ACEPTADA',
       @entrega - INTERVAL 7 DAY, @entrega - INTERVAL 6 DAY, DATE(@entrega - INTERVAL 5 DAY)
FROM clientes c WHERE c.correo = 'carlos.ramirez@correo.com' AND @falta;

SET @falta = NOT EXISTS (SELECT 1 FROM cotizaciones WHERE folio = 'COT-R1904'),
    @entrega = TIMESTAMP(@mes - INTERVAL 1 MONTH + INTERVAL 19 DAY, '08:00:00'),
    @recoleccion = TIMESTAMP(CURDATE() + INTERVAL 7 DAY, '16:00:00');
INSERT INTO direcciones_obra (calle, numero, colonia, ciudad, estado, codigo_postal)
SELECT 'Calle 300', '2210', 'Centro', 'Cd. Obregón', 'Sonora', '85000' FROM DUAL WHERE @falta;
INSERT INTO cotizaciones (folio, cliente_id, razon_social_id, fecha_entrega, fecha_recoleccion, direccion_obra_id,
                          contacto_obra, telefono_contacto, traslado_entrega, traslado_recoleccion,
                          subtotal, iva, total, precio_definido, estado, fecha_creacion, fecha_envio, fecha_respuesta)
SELECT 'COT-R1904', c.id, (SELECT MIN(rs.id) FROM razones_sociales rs WHERE rs.cliente_id = c.id),
       @entrega, @recoleccion, LAST_INSERT_ID(), 'Juan Pérez', '6441234567', 0.00, 0.00,
       0.00, 0.00, 0.00, 1, 'ACEPTADA',
       @entrega - INTERVAL 7 DAY, @entrega - INTERVAL 6 DAY, DATE(@entrega - INTERVAL 5 DAY)
FROM clientes c WHERE c.correo = 'juan.perez@constructorayaqui.mx' AND @falta;

-- Las rentas: cada una toma cliente, fechas y contacto de su cotización
INSERT INTO rentas (folio, cliente_id, cotizacion_id, fecha_inicio, fecha_fin,
                    entrega_desde, entrega_hasta, recoleccion_desde, recoleccion_hasta,
                    direccion_obra, contacto_obra, telefono_contacto, estado)
SELECT d.folio, q.cliente_id, q.id, DATE(q.fecha_entrega), DATE(q.fecha_recoleccion),
       q.fecha_entrega, q.fecha_entrega + INTERVAL 90 MINUTE,
       q.fecha_recoleccion, q.fecha_recoleccion + INTERVAL 60 MINUTE,
       CONCAT(o.calle, ' ', o.numero, ', ', o.ciudad), q.contacto_obra, q.telefono_contacto, d.estado
FROM (
         SELECT 'R-1901' AS folio, 'CERRADA' AS estado
         UNION ALL SELECT 'R-1902', 'CERRADA'
         UNION ALL SELECT 'R-1903', 'CANCELADA'
         UNION ALL SELECT 'R-1904', 'EN_CURSO'
     ) d
         JOIN cotizaciones q ON q.folio = CONCAT('COT-', REPLACE(d.folio, '-', ''))
         JOIN direcciones_obra o ON o.id = q.direccion_obra_id
WHERE NOT EXISTS (SELECT 1 FROM rentas r WHERE r.folio = d.folio);

-- Equipos de cada renta, con la fase que corresponde a su estado
INSERT IGNORE INTO equipos_renta (renta_id, equipo_id, fase)
SELECT r.id, e.id, d.fase
FROM (
         SELECT 'R-1901' AS folio, 'MC-07' AS unidad, 'COMPLETADO' AS fase
         UNION ALL SELECT 'R-1901', 'MC-11', 'COMPLETADO'
         UNION ALL SELECT 'R-1902', 'GR-02', 'COMPLETADO'
         UNION ALL SELECT 'R-1903', 'PT-03', 'CANCELADO'
         UNION ALL SELECT 'R-1904', 'MC-16', 'EN_OPERACION'
     ) d
         JOIN rentas r ON r.folio = d.folio
         JOIN equipos e ON e.numero_unidad = d.unidad
WHERE NOT EXISTS (SELECT 1 FROM equipos_renta er WHERE er.renta_id = r.id AND er.equipo_id = e.id);

-- Cada cotización lleva los equipos de su renta, con la tarifa del modelo; de ahí salen sus totales (IVA 16%)
INSERT INTO equipos_cotizacion (equipo_id, tarifa_dia, importe, cotizacion_id)
SELECT er.equipo_id, COALESCE(m.tarifa_dia, 0), COALESCE(m.tarifa_dia, 0) * (DATEDIFF(r.fecha_fin, r.fecha_inicio) + 1),
       r.cotizacion_id
FROM rentas r
         JOIN equipos_renta er ON er.renta_id = r.id
         JOIN equipos e ON e.id = er.equipo_id
         JOIN modelos m ON m.id = e.modelo_id
WHERE r.folio IN ('R-1901', 'R-1902', 'R-1903', 'R-1904')
  AND NOT EXISTS (SELECT 1 FROM equipos_cotizacion ec
                  WHERE ec.cotizacion_id = r.cotizacion_id AND ec.equipo_id = er.equipo_id);

UPDATE cotizaciones q
    JOIN (SELECT cotizacion_id, SUM(importe) AS subtotal FROM equipos_cotizacion GROUP BY cotizacion_id) t
    ON t.cotizacion_id = q.id
SET q.subtotal = t.subtotal, q.iva = ROUND(t.subtotal * 0.16, 2), q.total = t.subtotal + ROUND(t.subtotal * 0.16, 2)
WHERE q.folio IN ('COT-R1901', 'COT-R1902', 'COT-R1903', 'COT-R1904');
