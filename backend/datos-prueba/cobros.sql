-- Datos de prueba para HU17 (Cobro de reparaciones o daños).
-- Requiere: arrancar el backend al menos una vez (para que existan las tablas, incluida `cobros`)
-- y haber ejecutado antes `datos-iniciales.sql`.
-- Totalmente idempotente: puede ejecutarse múltiples veces sin duplicar datos ni borrar registros previos.
-- Crea una renta CERRADA (R-3099) con contrato, recolección completada y daño reportado en revisión de entrada,
-- sin cobros precargados para probar el flujo completo de registro desde /rentas y /rentas/:id.

USE montacargas_obregon;

-- 1. Personal mínimo necesario (operador de recolección y mecánico de revisión)
INSERT IGNORE INTO personal (codigo, nombres, apellido_paterno, apellido_materno, tipo, activo) VALUES
  ('OPT-10', 'Luis',   'Valenzuela', NULL, 'OP_TRASLADO', 1),
  ('MEC-10', 'Rafael', 'Amaya',      NULL, 'MECANICO',    1);

-- 2. Equipos dedicados para R-3099 (sobre modelos creados por datos-iniciales.sql)
INSERT IGNORE INTO equipos (numero_unidad, numero_serie, anio_compra, estado, modelo_id)
SELECT d.unidad, d.serie, d.anio, 'OPERATIVO', m.id
FROM (
         SELECT 'MC-040' AS unidad, 'TY30-000040' AS serie, 2022 AS anio, '8FBE30' AS modelo
         UNION ALL
         SELECT 'MC-041', 'HY110-000041', 2021, 'H110FT'
     ) d
         JOIN modelos m ON m.codigo = d.modelo;

-- 3. Cliente Constructora del Yaqui y su razón social (solo si faltan)
INSERT INTO clientes (nombre, apellido_paterno, apellido_materno, empresa, telefono, correo, fecha_registro)
SELECT 'Laura', 'Méndez', NULL, 'Constructora del Yaqui', '6441000002', 'obra@constructorayaqui.mx', CURDATE()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM clientes WHERE correo = 'obra@constructorayaqui.mx');

SET @cliente = (SELECT id FROM clientes WHERE correo = 'obra@constructorayaqui.mx' ORDER BY id LIMIT 1);
SET @falta_rs = @cliente IS NOT NULL AND NOT EXISTS (SELECT 1 FROM razones_sociales WHERE cliente_id = @cliente);
INSERT INTO direcciones_fiscales (calle, numero, colonia, ciudad, codigo_postal)
SELECT 'Calle 200', 's/n', 'Valle del Yaqui', 'Cajeme', '85203' FROM DUAL WHERE @falta_rs;
INSERT INTO razones_sociales (nombre, rfc, direccion_fiscal_id, cliente_id)
SELECT 'Constructora del Yaqui S.A. de C.V.', 'CYQ160202CD2', LAST_INSERT_ID(), @cliente FROM DUAL WHERE @falta_rs;

-- 4. Cotización aceptada COT-R3099 (precio_definido = 1 obligatorio en MySQL strict mode)
SET @falta_cot = NOT EXISTS (SELECT 1 FROM cotizaciones WHERE folio = 'COT-R3099'),
    @inicio_renta = TIMESTAMP(CURDATE() - INTERVAL 14 DAY, '08:00:00'),
    @fin_renta = TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '16:00:00');

INSERT INTO direcciones_obra (calle, numero, colonia, ciudad, estado, codigo_postal)
SELECT 'Calle 200', 's/n', 'Valle del Yaqui', 'Cajeme', 'Sonora', '85203' FROM DUAL WHERE @falta_cot;

INSERT INTO cotizaciones (folio, cliente_id, razon_social_id, fecha_entrega, fecha_recoleccion, direccion_obra_id,
                          contacto_obra, telefono_contacto, traslado_entrega, traslado_recoleccion,
                          subtotal, iva, total, precio_definido, estado, fecha_creacion, fecha_envio, fecha_respuesta)
SELECT 'COT-R3099', @cliente, (SELECT MIN(rs.id) FROM razones_sociales rs WHERE rs.cliente_id = @cliente),
       @inicio_renta, @fin_renta, LAST_INSERT_ID(), 'Laura Méndez', '6441000002', 0.00, 0.00,
       0.00, 0.00, 0.00, 1, 'ACEPTADA',
       @inicio_renta - INTERVAL 5 DAY, @inicio_renta - INTERVAL 4 DAY, DATE(@inicio_renta - INTERVAL 3 DAY)
FROM DUAL
WHERE @cliente IS NOT NULL AND @falta_cot;

-- 5. Renta CERRADA R-3099
INSERT IGNORE INTO rentas (
    folio, cliente_id, cotizacion_id, fecha_inicio, fecha_fin,
    entrega_desde, entrega_hasta, recoleccion_desde, recoleccion_hasta,
    direccion_obra, contacto_obra, telefono_contacto, estado
)
SELECT 'R-3099', @cliente, q.id,
       CURDATE() - INTERVAL 14 DAY,
       CURDATE() - INTERVAL 2 DAY,
       TIMESTAMP(CURDATE() - INTERVAL 14 DAY, '08:00:00'),
       TIMESTAMP(CURDATE() - INTERVAL 14 DAY, '09:30:00'),
       TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '16:00:00'),
       TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '17:30:00'),
       'Calle 200 s/n, Valle del Yaqui, Cajeme',
       'Laura Méndez', '6441000002', 'CERRADA'
FROM cotizaciones q
WHERE q.folio = 'COT-R3099';

-- 6. Equipos de la renta en fase COMPLETADO y cálculo de totales de cotización
INSERT IGNORE INTO equipos_renta (renta_id, equipo_id, fase)
SELECT r.id, e.id, 'COMPLETADO'
FROM rentas r
         JOIN equipos e ON e.numero_unidad IN ('MC-040', 'MC-041')
WHERE r.folio = 'R-3099';

INSERT INTO equipos_cotizacion (equipo_id, tarifa_dia, importe, cotizacion_id)
SELECT er.equipo_id, COALESCE(m.tarifa_dia, 500.00),
       COALESCE(m.tarifa_dia, 500.00) * (DATEDIFF(r.fecha_fin, r.fecha_inicio) + 1),
       r.cotizacion_id
FROM rentas r
         JOIN equipos_renta er ON er.renta_id = r.id
         JOIN equipos e ON e.id = er.equipo_id
         JOIN modelos m ON m.id = e.modelo_id
WHERE r.folio = 'R-3099'
  AND NOT EXISTS (
      SELECT 1 FROM equipos_cotizacion ec
      WHERE ec.cotizacion_id = r.cotizacion_id AND ec.equipo_id = er.equipo_id
  );

UPDATE cotizaciones q
    JOIN (SELECT cotizacion_id, SUM(importe) AS subtotal FROM equipos_cotizacion GROUP BY cotizacion_id) t
    ON t.cotizacion_id = q.id
SET q.subtotal = t.subtotal,
    q.iva      = ROUND(t.subtotal * 0.16, 2),
    q.total    = t.subtotal + ROUND(t.subtotal * 0.16, 2)
WHERE q.folio = 'COT-R3099';

-- 7. Contrato CONTRATADO asociado para que también coexista BloqueFacturas
INSERT IGNORE INTO contratos (folio, estado, cotizacion_id, fecha_generacion, fecha_limite_anticipo, anticipo)
SELECT 'CON-3099', 'CONTRATADO', q.id,
       DATE_SUB(@inicio_renta, INTERVAL 3 DAY),
       DATE(@inicio_renta),
       ROUND(q.total * 0.30, 2)
FROM cotizaciones q
WHERE q.folio = 'COT-R3099';

-- 8. Traslado de recolección completado (para mostrar Cierre de la renta en el panel derecho)
SET @renta_3099 = (SELECT id FROM rentas WHERE folio = 'R-3099' LIMIT 1);
SET @operador = (SELECT id FROM personal WHERE codigo = 'OPT-10' LIMIT 1);
SET @mecanico = (SELECT id FROM personal WHERE codigo = 'MEC-10' LIMIT 1);

INSERT IGNORE INTO traslados (
    folio, renta_id, tipo, fecha_hora_inicio, fecha_hora_fin, responsable_id, estado,
    fecha_asignacion, fecha_inicio_real, fecha_fin_real, notas
)
SELECT 'TR-3099-R', @renta_3099, 'RECOLECCION',
       TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '16:00:00'),
       TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '17:30:00'),
       @operador, 'COMPLETADO',
       TIMESTAMP(CURDATE() - INTERVAL 3 DAY, '10:00:00'),
       TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '15:50:00'),
       TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '16:40:00'),
       'Recolección completada sin contratiempos'
FROM DUAL
WHERE @renta_3099 IS NOT NULL;

-- 9. Revisión de ENTRADA completada con daño reportado en MC-040
SET @er_mc040 = (
    SELECT er.id
    FROM equipos_renta er
             JOIN equipos e ON e.id = er.equipo_id
    WHERE er.renta_id = @renta_3099 AND e.numero_unidad = 'MC-040'
    LIMIT 1
);

INSERT INTO revisiones (
    equipo_renta_id, tipo, fecha_programada, mecanico_id, fecha_asignacion,
    fecha_inicio, fecha_fin, estado, resultado, notas
)
SELECT @er_mc040, 'ENTRADA',
       TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '17:30:00'),
       @mecanico,
       TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '16:45:00'),
       TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '17:00:00'),
       TIMESTAMP(CURDATE() - INTERVAL 2 DAY, '17:20:00'),
       'COMPLETADA', 'CON_OBSERVACIONES',
       'Horquilla izquierda doblada al devolver el equipo'
FROM DUAL
WHERE @er_mc040 IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM revisiones rv
      WHERE rv.equipo_renta_id = @er_mc040 AND rv.tipo = 'ENTRADA'
  );

SET @rev_mc040 = (
    SELECT id FROM revisiones
    WHERE equipo_renta_id = @er_mc040 AND tipo = 'ENTRADA'
    ORDER BY id DESC LIMIT 1
);
SET @campo_horquillas = (
    SELECT dc.id
    FROM definiciones_campo dc
             JOIN categorias c ON c.id = dc.categoria_id
    WHERE c.nombre = 'Montacargas'
      AND dc.captura_campo = 'REVISION'
      AND dc.nombre = 'Mástil y horquillas'
    LIMIT 1
);

INSERT IGNORE INTO valores_revision (
    revision_id, campo_id, nombre, tipo, unidad, orden, valor, estado, detalle
)
SELECT @rev_mc040, dc.id, dc.nombre, dc.tipo, dc.unidad, dc.orden, NULL, 'FALLA', 'Horquilla izquierda doblada'
FROM definiciones_campo dc
WHERE @rev_mc040 IS NOT NULL AND dc.id = @campo_horquillas;
