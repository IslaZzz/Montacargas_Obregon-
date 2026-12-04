-- Datos de prueba del historial de un equipo (OHU-21): le da a MC-07 una bitácora completa.
-- Requiere correr antes datos-iniciales.sql, cotizaciones.sql e historial-rentas.sql (la renta R-1901 con MC-07).
-- Se puede correr varias veces: solo agrega lo que falte. Las fechas salen de las de R-1901.
--
--   Renta R-1901 (cerrada): salida sin novedad, entregó Luis Valenzuela, recibió Ramón Félix,
--                           devolución que pide mantenimiento (horquilla izquierda doblada)
--   Daños: esa devolución y el cobro «Reparación de horquilla izquierda» (Patricia Romero)
--   Mantenimientos: el correctivo que pidió la devolución y un preventivo dos meses antes
--   Ficha: capacidad, altura del mástil y tipo de energía de su modelo, si todavía no los tiene

USE montacargas_obregon;

INSERT IGNORE INTO personal (codigo, nombres, apellido_paterno, apellido_materno, tipo, activo) VALUES
  ('OPT-10', 'Luis',   'Valenzuela', NULL, 'OP_TRASLADO', 1),
  ('OPT-12', 'Ramón',  'Félix',      NULL, 'OP_TRASLADO', 1),
  ('MEC-10', 'Rafael', 'Amaya',      NULL, 'MECANICO',    1),
  ('MEC-11', 'Martín', 'Cota',       NULL, 'MECANICO',    1);

SET @renta = (SELECT id FROM rentas WHERE folio = 'R-1901');
SET @equipo = (SELECT id FROM equipos WHERE numero_unidad = 'MC-07');
SET @er = (SELECT id FROM equipos_renta WHERE renta_id = @renta AND equipo_id = @equipo);
SET @inicio = (SELECT fecha_inicio FROM rentas WHERE id = @renta),
    @fin = (SELECT fecha_fin FROM rentas WHERE id = @renta);
SET @luis = (SELECT id FROM personal WHERE codigo = 'OPT-10'),
    @ramon = (SELECT id FROM personal WHERE codigo = 'OPT-12'),
    @rafael = (SELECT id FROM personal WHERE codigo = 'MEC-10'),
    @martin = (SELECT id FROM personal WHERE codigo = 'MEC-11'),
    @patricia = (SELECT id FROM usuarios WHERE correo = 'patricia.romero@montacargasobregon.mx');

-- Entrega y recolección terminadas
INSERT IGNORE INTO traslados (folio, renta_id, tipo, fecha_hora_inicio, fecha_hora_fin, responsable_id, estado,
                              fecha_asignacion, fecha_inicio_real, fecha_fin_real)
SELECT 'TR-1901-E', @renta, 'ENTREGA', TIMESTAMP(@inicio, '08:00:00'), TIMESTAMP(@inicio, '09:30:00'), @luis,
       'COMPLETADO', TIMESTAMP(@inicio - INTERVAL 2 DAY, '10:00:00'), TIMESTAMP(@inicio, '08:05:00'),
       TIMESTAMP(@inicio, '09:20:00')
FROM DUAL WHERE @renta IS NOT NULL;
INSERT IGNORE INTO traslados (folio, renta_id, tipo, fecha_hora_inicio, fecha_hora_fin, responsable_id, estado,
                              fecha_asignacion, fecha_inicio_real, fecha_fin_real)
SELECT 'TR-1901-R', @renta, 'RECOLECCION', TIMESTAMP(@fin, '16:00:00'), TIMESTAMP(@fin, '17:00:00'), @ramon,
       'COMPLETADO', TIMESTAMP(@fin - INTERVAL 2 DAY, '10:00:00'), TIMESTAMP(@fin, '16:10:00'),
       TIMESTAMP(@fin, '17:05:00')
FROM DUAL WHERE @renta IS NOT NULL;

-- Revisión de salida sin novedad
INSERT INTO revisiones (equipo_renta_id, tipo, fecha_programada, mecanico_id, fecha_asignacion,
                        fecha_inicio, fecha_fin, estado, resultado, notas)
SELECT @er, 'SALIDA', TIMESTAMP(@inicio - INTERVAL 1 DAY, '15:00:00'), @rafael,
       TIMESTAMP(@inicio - INTERVAL 2 DAY, '09:00:00'), TIMESTAMP(@inicio - INTERVAL 1 DAY, '15:00:00'),
       TIMESTAMP(@inicio - INTERVAL 1 DAY, '15:40:00'), 'COMPLETADA', 'SIN_NOVEDAD', NULL
FROM DUAL
WHERE @er IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM revisiones WHERE equipo_renta_id = @er AND tipo = 'SALIDA');

-- Revisión de devolución que encontró la horquilla doblada
INSERT INTO revisiones (equipo_renta_id, tipo, fecha_programada, mecanico_id, fecha_asignacion,
                        fecha_inicio, fecha_fin, estado, resultado, notas)
SELECT @er, 'ENTRADA', TIMESTAMP(@fin + INTERVAL 1 DAY, '09:00:00'), @rafael,
       TIMESTAMP(@fin, '18:00:00'), TIMESTAMP(@fin + INTERVAL 1 DAY, '09:00:00'),
       TIMESTAMP(@fin + INTERVAL 1 DAY, '10:15:00'), 'COMPLETADA', 'REQUIERE_MANTENIMIENTO',
       'Se probó con carga: no levanta parejo.'
FROM DUAL
WHERE @er IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM revisiones WHERE equipo_renta_id = @er AND tipo = 'ENTRADA');

SET @devolucion = (SELECT id FROM revisiones WHERE equipo_renta_id = @er AND tipo = 'ENTRADA' ORDER BY id DESC LIMIT 1);
INSERT IGNORE INTO valores_revision (revision_id, campo_id, nombre, tipo, unidad, orden, valor, estado, detalle)
SELECT @devolucion, dc.id, dc.nombre, dc.tipo, dc.unidad, dc.orden, NULL, 'FALLA', 'Horquilla izquierda doblada'
FROM definiciones_campo dc
         JOIN categorias c ON c.id = dc.categoria_id
WHERE @devolucion IS NOT NULL
  AND c.nombre = 'Montacargas' AND dc.captura_campo = 'REVISION' AND dc.nombre = 'Mástil y horquillas';

-- Mantenimiento correctivo que pidió la devolución, ya terminado
INSERT INTO mantenimientos (equipo_id, tipo, descripcion_falla, reportado_por_id, fecha_reporte, fecha_limite,
                            mecanico_id, fecha_asignacion, fecha_inicio, fecha_fin, estado, revision_id)
SELECT @equipo, 'CORRECTIVO', 'Horquilla izquierda doblada', @rafael, TIMESTAMP(@fin + INTERVAL 1 DAY, '10:30:00'),
       TIMESTAMP(@fin + INTERVAL 4 DAY, '18:00:00'), @martin, TIMESTAMP(@fin + INTERVAL 1 DAY, '11:00:00'),
       TIMESTAMP(@fin + INTERVAL 2 DAY, '08:00:00'), TIMESTAMP(@fin + INTERVAL 3 DAY, '13:30:00'), 'COMPLETADO',
       @devolucion
FROM DUAL
WHERE @devolucion IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM mantenimientos WHERE equipo_id = @equipo AND revision_id = @devolucion);

SET @correctivo = (SELECT id FROM mantenimientos WHERE equipo_id = @equipo AND revision_id = @devolucion LIMIT 1);
INSERT INTO tareas_mantenimiento (mantenimiento_id, titulo, hallazgo, origen, estado, trabajo_realizado, atendida_en)
SELECT @correctivo, 'Mástil y horquillas', 'Horquilla izquierda doblada', 'ASIGNADA', 'ATENDIDA',
       'Se cambió la horquilla izquierda y se calibró el mástil', TIMESTAMP(@fin + INTERVAL 3 DAY, '13:00:00')
FROM DUAL
WHERE @correctivo IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM tareas_mantenimiento WHERE mantenimiento_id = @correctivo);

-- Mantenimiento preventivo dos meses antes de la renta
INSERT INTO mantenimientos (equipo_id, tipo, descripcion_falla, reportado_por_id, fecha_reporte, fecha_limite,
                            mecanico_id, fecha_asignacion, fecha_inicio, fecha_fin, estado)
SELECT @equipo, 'PREVENTIVO', 'Servicio de 500 horas: aceite, filtros y frenos', NULL,
       TIMESTAMP(@inicio - INTERVAL 2 MONTH, '16:15:00'), TIMESTAMP(@inicio - INTERVAL 2 MONTH + INTERVAL 3 DAY, '18:00:00'),
       @rafael, TIMESTAMP(@inicio - INTERVAL 2 MONTH, '17:00:00'),
       TIMESTAMP(@inicio - INTERVAL 2 MONTH + INTERVAL 1 DAY, '08:00:00'),
       TIMESTAMP(@inicio - INTERVAL 2 MONTH + INTERVAL 1 DAY, '12:00:00'), 'COMPLETADO'
FROM DUAL
WHERE @equipo IS NOT NULL AND @inicio IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM mantenimientos WHERE equipo_id = @equipo AND tipo = 'PREVENTIVO'
                                                  AND descripcion_falla LIKE 'Servicio de 500 horas%');

-- Especificaciones del modelo de MC-07, para ver los recuadros de la ficha (solo si su modelo no tiene)
SET @modelo = (SELECT modelo_id FROM equipos WHERE id = @equipo);
INSERT IGNORE INTO valores_especificacion (modelo_id, campo_id, valor)
SELECT @modelo, dc.id, d.valor
FROM (
         SELECT 'Capacidad de carga' AS nombre, '3000' AS valor
         UNION ALL SELECT 'Altura del mástil', '4.7'
         UNION ALL SELECT 'Tipo de energía', 'Eléctrico'
     ) d
         JOIN definiciones_campo dc ON dc.nombre = d.nombre
         JOIN categorias c ON c.id = dc.categoria_id AND c.nombre = 'Montacargas'
WHERE @modelo IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM valores_especificacion WHERE modelo_id = @modelo);

-- Cobro por el daño (HU17)
INSERT INTO cobros (renta_id, equipo_id, concepto, monto, fecha, registrado_por_id, registrado_en)
SELECT @renta, @equipo, 'Reparación de horquilla izquierda', 3500.00, @fin + INTERVAL 2 DAY, @patricia,
       TIMESTAMP(@fin + INTERVAL 2 DAY, '12:00:00')
FROM DUAL
WHERE @renta IS NOT NULL AND @equipo IS NOT NULL AND @patricia IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM cobros WHERE renta_id = @renta AND equipo_id = @equipo
                                         AND concepto = 'Reparación de horquilla izquierda');
