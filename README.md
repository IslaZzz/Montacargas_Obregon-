# Montacargas_Obregon-
Proyecto web para la empresa Sonorense Montacargas Obregon 

## Configuración

El backend toma la conexión a MySQL (y el correo de la carta responsiva) de `backend/.env`, que no se sube al repositorio.

1. Copia `backend/.env.example` como `backend/.env` (cópialo, no lo renombres).
2. Pon tu usuario y tu contraseña de MySQL en `DB_USER` y `DB_PASSWORD`.

No cambies `application.properties` para poner tus datos.

## Integración continua (SCRUM-130)

Cada PR hacia `main` corre el workflow «CI» de GitHub Actions (`.github/workflows/ci.yml`); se ve en la pestaña «Checks» del PR. **Backend** corre `./mvnw test` con Java 21 contra un MySQL temporal y **Frontend** corre `npm ci`, `npm run lint` y `npm run build`.
El PR solo se puede unir con los dos checks en verde y la aprobación de alguien distinto al autor. Antes de abrirlo, corre lo mismo en tu máquina.

## Datos iniciales

Usuarios de Comercial, categorías, modelos con su tarifa por día y equipos de ejemplo (T-02).

1. Arranca el backend una vez para que se creen las tablas.
2. Desde la raíz del repositorio corre, en CMD o Git Bash:

   ```
   mysql -u root -p --default-character-set=utf8mb4 < backend/datos-prueba/datos-iniciales.sql
   ```

   En PowerShell el `<` no funciona; usa:

   ```
   cmd /c "mysql -u root -p --default-character-set=utf8mb4 < backend/datos-prueba/datos-iniciales.sql"
   ```

   Si no se reconoce `mysql`, está en `C:\Program Files\MySQL\MySQL Server <versión>\bin`. También puedes abrir el archivo en MySQL Workbench y ejecutarlo.

Se puede correr varias veces: solo agrega lo que falte. Los demás scripts de `backend/datos-prueba` son datos de prueba de cada historia.

## Inicio de sesión (HU-28)

Todas las pantallas piden iniciar sesión. Los usuarios de prueba son los de `datos-iniciales.sql`:

| Correo | Rol |
|---|---|
| patricia.romero@montacargasobregon.mx | Gerencia |
| daniela.felix@montacargasobregon.mx | Auxiliar |
| luis.ochoa@montacargasobregon.mx | Auxiliar |

Los tres tienen la misma contraseña de prueba. Está en la hoja «Datos de prueba» de los casos de prueba; no se escribe en el repositorio.

Si tu base ya tenía estos usuarios, haz esto una sola vez:

1. Arranca el backend. Agrega la columna `contrasena` a `usuarios`.
2. Vuelve a correr `backend/datos-prueba/datos-iniciales.sql`. Les pone la contraseña de prueba a los tres.

## Acceso por rol (HU-29)

Hay dos roles: Gerencia (`GERENTE`) y Auxiliar (`AUXILIAR`). Gerencia ve todo lo del auxiliar y además lo suyo.

- **API:** las rutas de `SOLO_GERENCIA` en `SeguridadConfig` (`/api/autorizaciones/**`, `/api/ingresos/**`) responden 403 a un auxiliar. Si agregas otra ruta de gerencia, ponla ahí.
- **Pantallas:** las rutas dentro de `<RutaGerencia />` en `AppRoutes.tsx` le muestran al auxiliar «No tienes permiso para ver esta pantalla».
- **Botones:** lo que solo hace gerencia, como «Autorizar» o «Ampliar apartado», se muestra con `esGerencia(sesion.rol)` de `sesionUtils.ts`.
- **Menú:** las opciones con `soloGerencia` no se le muestran al auxiliar, y `contadores` pone un número junto a una opción.

## Rentas que salen de la cotización (HU-37)

Toda renta sale de una cotización aceptada. Desde HU-23, al aceptar ya no nace la renta sino el contrato (ver «Contrato»); la renta nace cuando los pagos cubren el anticipo (ver «Pagos y anticipo»). Si tu base ya tenía rentas, haz esto una sola vez:

1. Arranca el backend. Avisará que no pudo crear la llave de `rentas.cotizacion_id`; es normal.
2. Corre `backend/datos-prueba/quitar-rentas-sin-cotizacion.sql`. Borra las rentas sin cotización y lo que cuelga de ellas.
3. Vuelve a correr los scripts que crean rentas: `revisiones.sql`, `traslados.sql`, `apartados-proximos.sql` y `rentas.sql`. Cada renta de prueba trae su cotización aceptada (COT-R2061 es la de R-2061).
4. Reinicia el backend.

## Contrato (HU-23)

Al marcar una cotización como «Aceptada» se genera su contrato (CON-0001…) y se abre su detalle con el aviso «Contrato {folio} generado». Ya no se crea la renta.

- Nace en «Apartado» (`APARTADO`), con anticipo del 30% del total con IVA y fecha límite = día de la aceptación + 3 días. El anticipo se puede pagar hasta ese mismo día (aceptada el 9, se paga a más tardar el 12).
- Si termina el día de la fecha límite sin anticipo, el backend lo pasa solo a «Apartado vencido» (`APARTADO_VENCIDO`) y el detalle dice «El apartado venció el 12/10». Revisa al arrancar y cada minuto con la fecha de Sonora (`VencimientoApartadosService`; la regla está en `Contrato.plazoDeAnticipoTerminado`).
- Mientras está «Apartado», sus equipos siguen disponibles. Las cotizaciones que todavía se pueden aceptar (Borrador, En autorización y Enviada) y llevan esos equipos en fechas que se empalman muestran «Este equipo está en otra cotización aceptada». Los equipos se bloquean al pagar el anticipo (SCRUM-113).
- Cliente, razón social, equipos, fechas, lugar y precio se leen de la cotización aceptada, que ya no cambia. El PDF usa la misma hoja que la cotización (`CotizacionPdfService.hoja`) y agrega el anticipo y la política de cancelación.

Para probarlo, arranca el backend una vez (crea la tabla `contratos`) y vuelve a correr `backend/datos-prueba/cotizaciones.sql`: COT-0002 tiene un contrato cuya fecha límite fue ayer (pasa solo a vencido) y COT-0008 uno en Apartado con fecha límite hoy y MC-07, que se repite en COT-0003, COT-0005 y COT-0006.

- **API:** `GET /api/contratos/{id}` y `GET /api/contratos/{id}/pdf` (con `?descargar=true` se descarga). El detalle de la cotización trae `contrato` y, en cada partida, `enOtraCotizacionAceptada`.

## Pagos y anticipo (HU-24)

En el detalle del contrato, el bloque «Pagos» lista los pagos (fecha, monto, tipo «Anticipo» o «Pago» y nota) y arriba muestra Total, Pagado y Pendiente.

- El monto debe ser mayor a cero y no pasar de lo pendiente («El monto supera lo pendiente»). Un contrato «Apartado vencido» (o con la fecha límite ya pasada) no acepta pagos. El backend lo valida en `ContratoService.registrarPago`.
- El anticipo se cubre con la **suma** de los pagos: si pagan 10 % y luego 20 %, con el segundo el contrato pasa de «Apartado» a «Contratado» (`CONTRATADO`) y nace la renta en «Programada» con la misma lógica de HU-37 (`RentaDeCotizacionService.crear`). Solo pasa una vez.
- Desde ese momento los equipos ya no salen disponibles en esas fechas, porque la disponibilidad toma las rentas programadas. Lo demás del bloqueo (marcarlos en otras cotizaciones e impedir que se acepten) es SCRUM-113, que se engancha en `ContratoService.contratar`.
- El detalle de la renta (Operativo) muestra el precio con IVA y el anticipo.

Si tu base ya existía, haz esto una sola vez:

1. Arranca el backend. Crea la tabla `pagos`.
2. Vuelve a correr `backend/datos-prueba/cotizaciones.sql`. Agrega «Contratado» al estado del contrato. CON-0002 (COT-0008, total $1,740.00, anticipo $522.00) queda en Apartado para registrarle pagos y CON-0001 pasa a vencido.

- **API:** `POST /api/contratos/{id}/pagos` con `{ monto, fecha, tipo, nota }` responde el contrato con `total`, `pagado`, `pendiente`, `pagos` y `renta`. 400 si el monto no es mayor a cero, 409 si supera lo pendiente o el contrato ya no acepta pagos.

## Cancelar contrato (HU-26)

El detalle del contrato muestra «Cancelar contrato» si está «Apartado» o si su renta está «Programada». Pide el motivo y dice si se devuelve el anticipo: con 3 días o más antes de la entrega, completo; con menos, se pierde.

- El contrato pasa a «Cancelado» (`CANCELADO`) y guarda motivo y fecha; no se borra. Sus equipos vuelven a salir disponibles.
- Si ya tiene renta, quedan cancelados la renta, sus equipos, las revisiones sin terminar y los traslados que no han salido, y Operativo y el operador asignado reciben un aviso. Si la entrega ya va en camino, no se puede cancelar.
- Un contrato «Contratado» (HU-24) se cancela mientras su renta siga «Programada». Ya cancelado no acepta pagos y «Pendiente» queda en $0.00; los pagos registrados se conservan. La devolución del anticipo se hace fuera del sistema.
- No pide correr scripts: al arrancar, el backend agrega las columnas y los valores nuevos.

**API:** `POST /api/contratos/{id}/cancelacion` con `{ "motivo": "..." }`; responde 400 sin motivo y 409 si ya no se puede cancelar.

## Modelos de equipo (HU-36)

Cada categoría puede pedir campos de especificación (`DefinicionCampo`) y cada modelo guarda su valor (`ValorEspecificacion`). Por ahora solo Montacargas los pide: capacidad de carga, altura del mástil y tipo de energía. Se cargan con `datos-iniciales.sql`.

Un modelo nuevo se registra sin tarifa; se le pone en «Tarifas» (HU-04). Mientras no tenga tarifa no se puede cotizar.

Si tu base ya existía, haz esto una sola vez:

1. Arranca el backend. Crea las tablas de los campos y de los valores.
2. Vuelve a correr `backend/datos-prueba/datos-iniciales.sql`. Deja la tarifa como opcional y agrega los campos de Montacargas.

- **API:** `GET/POST /api/modelos`, `GET/PUT /api/modelos/{id}` (cada modelo trae sus `especificaciones`) y `GET /api/categorias/{id}/campos`.

## Registrar equipo (HU-02)

Un equipo nuevo queda «En revisión de entrada» (`EN_REVISION_ENTRADA`) y no se puede cotizar ni aparece en la disponibilidad hasta que Operativo lo pone disponible (`OPERATIVO`). Su año de compra o fabricación es opcional.

Las etiquetas ya no son una lista fija: son la tabla `etiquetas` y se ligan al equipo en `equipos_etiquetas`. Gerencia agrega más con «+ Nueva etiqueta». La tabla anterior, `equipo_etiquetas`, ya no se usa.

Si tu base ya existía, haz esto una sola vez:

1. Arranca el backend. Crea las tablas de etiquetas y agrega el estado nuevo.
2. Vuelve a correr `backend/datos-prueba/datos-iniciales.sql`. Deja el año como opcional, carga las tres etiquetas de siempre y le pone «Uso en interiores» a MC-11.

Registrar un equipo y agregar una etiqueta son de gerencia: el auxiliar no ve el botón, la pantalla le dice «No tienes permiso» y la API le responde 403 (`ALTAS_DE_GERENCIA` en `SeguridadConfig`).

- **API:** `POST /api/equipos` recibe `etiquetaIds` y responde 409 con el error en `numeroUnidad` o `numeroSerie` si se repiten; `GET/POST /api/etiquetas`; `GET /api/disponibilidad` filtra con `etiquetaId`. Los equipos traen sus etiquetas como `{ id, nombre }`.

## Dirección por código postal (SCRUM-110)

Al escribir el código postal en «Registrar cliente» y en el paso «Fechas y obra» de «Nueva cotización», se llenan la colonia, la ciudad y el estado con el catálogo de SEPOMEX. Si el código tiene varias colonias, se elige de la lista o se escribe otra. Si no se encuentra, se escriben a mano. Todo lo que se llena se puede corregir antes de guardar.

Para cargar el catálogo, una sola vez:

1. Arranca el backend. Crea la tabla `codigos_postales`.
2. Corre `backend/datos-prueba/codigos-postales.sql` igual que `datos-iniciales.sql`. Tarda unos segundos. Si lo vuelves a correr, borra el catálogo y lo carga de nuevo.

El archivo sale del catálogo de Correos de México (correosdemexico.gob.mx, «Descarga de la base de datos de códigos postales», en formato TXT, versión del 12 de noviembre de 2026).

- **API:** `GET /api/codigos-postales/{cp}` responde las `colonias`, la `ciudad` (o el municipio, si el código no tiene ciudad) y el `estado`. Si no existe, responde 404.
