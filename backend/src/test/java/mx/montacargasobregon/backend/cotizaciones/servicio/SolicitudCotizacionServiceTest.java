package mx.montacargasobregon.backend.cotizaciones.servicio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import mx.montacargasobregon.backend.clientes.modelo.Cliente;
import mx.montacargasobregon.backend.clientes.repositorio.ClienteRepository;
import mx.montacargasobregon.backend.comun.DatosContactoSitio;
import mx.montacargasobregon.backend.comun.DatosDireccion;
import mx.montacargasobregon.backend.comun.dto.DatosDireccionRequest;
import mx.montacargasobregon.backend.cotizaciones.dto.CrearSolicitudRequest;
import mx.montacargasobregon.backend.cotizaciones.modelo.Cotizacion;
import mx.montacargasobregon.backend.cotizaciones.modelo.EstadoSolicitud;
import mx.montacargasobregon.backend.cotizaciones.modelo.MotivoDescarte;
import mx.montacargasobregon.backend.cotizaciones.modelo.SolicitudCotizacion;
import mx.montacargasobregon.backend.cotizaciones.repositorio.SolicitudCotizacionRepository;
import mx.montacargasobregon.backend.equipos.dto.DisponibilidadResponse;
import mx.montacargasobregon.backend.equipos.dto.EquipoDisponibleResponse;
import mx.montacargasobregon.backend.equipos.modelo.Categoria;
import mx.montacargasobregon.backend.equipos.repositorio.CategoriaRepository;
import mx.montacargasobregon.backend.equipos.servicio.DisponibilidadService;

@ExtendWith(MockitoExtension.class)
class SolicitudCotizacionServiceTest {

    @Mock SolicitudCotizacionRepository repositorio;
    @Mock CategoriaRepository categorias;
    @Mock DisponibilidadService disponibilidad;
    @Mock ClienteRepository clientes;

    @InjectMocks SolicitudCotizacionService servicio;

    private Categoria montacargas;
    private Categoria gruas;
    private LocalDateTime entrega;
    private LocalDateTime recoleccion;

    @BeforeEach
    void preparar() {
        montacargas = categoria(1L, "Montacargas");
        gruas = categoria(2L, "Grúas");

        LocalDate hoy = LocalDate.now(Cotizacion.ZONA_HORARIA);
        entrega = hoy.plusDays(5).atTime(9, 0);
        recoleccion = hoy.plusDays(9).atTime(17, 0);
    }

    private static Categoria categoria(Long id, String nombre) {
        Categoria c = new Categoria(nombre);
        ReflectionTestUtils.setField(c, "id", id);
        return c;
    }

    // Respuesta de disponibilidad con N equipos libres
    private static DisponibilidadResponse libres(int cuantos) {
        return new DisponibilidadResponse(
                Collections.nCopies(cuantos, mock(EquipoDisponibleResponse.class)), 0);
    }

    private static CrearSolicitudRequest.Equipo linea(Long categoriaId, int cantidad) {
        return new CrearSolicitudRequest.Equipo(categoriaId, cantidad);
    }

    private CrearSolicitudRequest peticion(List<CrearSolicitudRequest.Equipo> equipos,
                                           LocalDateTime entrega, LocalDateTime recoleccion) {
        return peticionConMaterno(" Pérez ", equipos, entrega, recoleccion);
    }

    private CrearSolicitudRequest peticionConMaterno(String apellidoMaterno,
                                                     List<CrearSolicitudRequest.Equipo> equipos,
                                                     LocalDateTime entrega, LocalDateTime recoleccion) {
        return new CrearSolicitudRequest(" Raúl ", " Soto ", apellidoMaterno,
                "Constructora del Valle", "6872104455", "raul@empresa.com",
                new DatosDireccionRequest(" Calle 5 ", "10", "Centro", "Guasave", "Sinaloa", "81000"),
                equipos, entrega, recoleccion);
    }

    private ResponseStatusException falla(CrearSolicitudRequest peticion) {
        return assertThrows(ResponseStatusException.class, () -> servicio.crear(peticion));
    }

    // Enviar la solicitud

    @Test
    void creaLaSolicitudNuevaConSuFolio() {
        when(repositorio.ultimoId()).thenReturn(0L);
        when(categorias.findById(1L)).thenReturn(Optional.of(montacargas));
        when(disponibilidad.consultar(eq(1L), isNull(), any(), any())).thenReturn(libres(3));
        when(repositorio.save(any())).thenAnswer(i -> i.getArgument(0));

        SolicitudCotizacion creada = servicio.crear(peticion(List.of(linea(1L, 2)), entrega, recoleccion));

        assertThat(creada.getFolio()).isEqualTo("SOL-0001");
        assertThat(creada.getEstado()).isEqualTo(EstadoSolicitud.NUEVA);
        assertThat(creada.getFechaHoraEntrega()).isEqualTo(entrega);
        assertThat(creada.getFechaHoraRecoleccion()).isEqualTo(recoleccion);
    }

    @Test
    void elFolioSigueAlUltimoRegistrado() {
        when(repositorio.ultimoId()).thenReturn(4L);
        when(categorias.findById(1L)).thenReturn(Optional.of(montacargas));
        when(disponibilidad.consultar(eq(1L), isNull(), any(), any())).thenReturn(libres(1));
        when(repositorio.save(any())).thenAnswer(i -> i.getArgument(0));

        SolicitudCotizacion creada = servicio.crear(peticion(List.of(linea(1L, 1)), entrega, recoleccion));

        assertThat(creada.getFolio()).isEqualTo("SOL-0005");
    }

    @Test
    void guardaCadaCategoriaConSuCantidad() {
        when(repositorio.ultimoId()).thenReturn(0L);
        when(categorias.findById(1L)).thenReturn(Optional.of(montacargas));
        when(categorias.findById(2L)).thenReturn(Optional.of(gruas));
        when(disponibilidad.consultar(eq(1L), isNull(), any(), any())).thenReturn(libres(3));
        when(disponibilidad.consultar(eq(2L), isNull(), any(), any())).thenReturn(libres(1));
        when(repositorio.save(any())).thenAnswer(i -> i.getArgument(0));

        SolicitudCotizacion creada = servicio.crear(
                peticion(List.of(linea(1L, 2), linea(2L, 1)), entrega, recoleccion));

        assertThat(creada.getEquipos()).hasSize(2);
        assertThat(creada.getEquipos().get(0).getCategoria().getNombre()).isEqualTo("Montacargas");
        assertThat(creada.getEquipos().get(0).getCantidad()).isEqualTo(2);
        assertThat(creada.getEquipos().get(1).getCategoria().getNombre()).isEqualTo("Grúas");
        assertThat(creada.getEquipos().get(1).getCantidad()).isEqualTo(1);
    }

    @Test
    void guardaLaDireccionPorPartesYSinEspaciosDeMas() {
        when(repositorio.ultimoId()).thenReturn(0L);
        when(categorias.findById(1L)).thenReturn(Optional.of(montacargas));
        when(disponibilidad.consultar(eq(1L), isNull(), any(), any())).thenReturn(libres(1));
        when(repositorio.save(any())).thenAnswer(i -> i.getArgument(0));

        SolicitudCotizacion creada = servicio.crear(peticion(List.of(linea(1L, 1)), entrega, recoleccion));

        assertThat(creada.getNombre()).isEqualTo("Raúl");
        assertThat(creada.getApellidoPaterno()).isEqualTo("Soto");
        assertThat(creada.getApellidoMaterno()).isEqualTo("Pérez");
        assertThat(creada.getNombreCompleto()).isEqualTo("Raúl Soto Pérez");
        assertThat(creada.getDireccionEntrega().getCalle()).isEqualTo("Calle 5");
        assertThat(creada.getDireccionEntrega().getColonia()).isEqualTo("Centro");
        assertThat(creada.getDireccionEntrega().getCiudad()).isEqualTo("Guasave");
        assertThat(creada.getDireccionEntrega().getEstado()).isEqualTo("Sinaloa");
    }

    @Test
    void sinApellidoMaternoSeGuardaVacioYElNombreCompletoNoLoLleva() {
        when(repositorio.ultimoId()).thenReturn(0L);
        when(categorias.findById(1L)).thenReturn(Optional.of(montacargas));
        when(disponibilidad.consultar(eq(1L), isNull(), any(), any())).thenReturn(libres(1));
        when(repositorio.save(any())).thenAnswer(i -> i.getArgument(0));

        SolicitudCotizacion creada = servicio.crear(
                peticionConMaterno(null, List.of(linea(1L, 1)), entrega, recoleccion));

        assertThat(creada.getApellidoMaterno()).isNull();
        assertThat(creada.getNombreCompleto()).isEqualTo("Raúl Soto");
    }

    @Test
    void unApellidoMaternoEnBlancoSeGuardaComoVacio() {
        when(repositorio.ultimoId()).thenReturn(0L);
        when(categorias.findById(1L)).thenReturn(Optional.of(montacargas));
        when(disponibilidad.consultar(eq(1L), isNull(), any(), any())).thenReturn(libres(1));
        when(repositorio.save(any())).thenAnswer(i -> i.getArgument(0));

        SolicitudCotizacion creada = servicio.crear(
                peticionConMaterno("   ", List.of(linea(1L, 1)), entrega, recoleccion));

        assertThat(creada.getApellidoMaterno()).isNull();
    }

    @Test
    void rechazaUnaCantidadMayorALosEquiposLibres() {
        when(repositorio.ultimoId()).thenReturn(0L);
        when(categorias.findById(1L)).thenReturn(Optional.of(montacargas));
        when(disponibilidad.consultar(eq(1L), isNull(), any(), any())).thenReturn(libres(1));

        ResponseStatusException error = falla(peticion(List.of(linea(1L, 2)), entrega, recoleccion));

        assertThat(error.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(error.getReason()).contains("Solo hay 1 de Montacargas");
        verify(repositorio, never()).save(any());
    }

    @Test
    void avisaCuandoYaNoHayNingunEquipoDeLaCategoria() {
        when(repositorio.ultimoId()).thenReturn(0L);
        when(categorias.findById(1L)).thenReturn(Optional.of(montacargas));
        when(disponibilidad.consultar(eq(1L), isNull(), any(), any())).thenReturn(libres(0));

        ResponseStatusException error = falla(peticion(List.of(linea(1L, 1)), entrega, recoleccion));

        assertThat(error.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(error.getReason()).contains("Ya no hay equipos de Montacargas");
    }

    @Test
    void noGuardaNadaSiUnaSolaCategoriaFalla() {
        when(repositorio.ultimoId()).thenReturn(0L);
        when(categorias.findById(1L)).thenReturn(Optional.of(montacargas));
        when(categorias.findById(2L)).thenReturn(Optional.of(gruas));
        when(disponibilidad.consultar(eq(1L), isNull(), any(), any())).thenReturn(libres(3));
        when(disponibilidad.consultar(eq(2L), isNull(), any(), any())).thenReturn(libres(0));

        ResponseStatusException error = falla(
                peticion(List.of(linea(1L, 2), linea(2L, 1)), entrega, recoleccion));

        assertThat(error.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        verify(repositorio, never()).save(any());
    }

    @Test
    void rechazaUnaCategoriaQueNoExiste() {
        when(repositorio.ultimoId()).thenReturn(0L);
        when(categorias.findById(99L)).thenReturn(Optional.empty());

        ResponseStatusException error = falla(peticion(List.of(linea(99L, 1)), entrega, recoleccion));

        assertThat(error.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(error.getReason()).isEqualTo("La categoría no existe");
    }

    @Test
    void rechazaUnaCategoriaRepetida() {
        ResponseStatusException error = falla(
                peticion(List.of(linea(1L, 1), linea(1L, 2)), entrega, recoleccion));

        assertThat(error.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(error.getReason()).isEqualTo("Una categoría no puede incluirse dos veces");
    }

    @Test
    void rechazaUnaEntregaAnteriorAHoy() {
        LocalDateTime ayer = LocalDate.now(Cotizacion.ZONA_HORARIA).minusDays(1).atTime(9, 0);

        ResponseStatusException error = falla(peticion(List.of(linea(1L, 1)), ayer, recoleccion));

        assertThat(error.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(error.getReason()).isEqualTo("La fecha de entrega no puede ser anterior a hoy");
    }

    @Test
    void rechazaUnaRecoleccionQueNoEsDespuesDeLaEntrega() {
        ResponseStatusException error = falla(peticion(List.of(linea(1L, 1)), entrega, entrega));

        assertThat(error.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(error.getReason()).isEqualTo("La recolección debe ser después de la entrega");
    }

    // Ver, convertir y descartar las solicitudes

    // SOL-0003 de la Figma: Laura Méndez, de Refaccionaria del Norte, pide 2 montacargas
    private SolicitudCotizacion solicitudRecibida(Long id) {
        SolicitudCotizacion s = new SolicitudCotizacion("SOL-%04d".formatted(id), "Laura", "Méndez", "Ríos",
                "Refaccionaria del Norte S.A. de C.V.", "6871458820", "compras@refaccionaria.mx",
                new DatosDireccion("Morelos", "245", "Centro", "Guasave", "Sinaloa", "81000"),
                entrega, recoleccion);
        ReflectionTestUtils.setField(s, "id", id);
        s.agregarEquipo(montacargas, 2);
        return s;
    }

    private Cotizacion cotizacionCreada() {
        Cliente cliente = new Cliente("Laura", "Méndez", "Ríos", "Refaccionaria del Norte S.A. de C.V.",
                "6871458820", "compras@refaccionaria.mx", LocalDate.of(2026, 10, 1));
        return new Cotizacion("COT-0001", cliente, null, entrega, recoleccion,
                new DatosDireccion("Morelos", "245", "Centro", "Guasave", "Sinaloa", "81000"),
                new DatosContactoSitio("Laura Méndez Ríos", "6871458820"),
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    @Test
    void sinFiltroListaTodasLasSolicitudes() {
        List<SolicitudCotizacion> todas = List.of(solicitudRecibida(3L), solicitudRecibida(2L));
        when(repositorio.findAllByOrderByIdDesc()).thenReturn(todas);

        assertThat(servicio.listar(null)).isSameAs(todas);
    }

    @Test
    void conEstadoListaSoloEsasSolicitudes() {
        List<SolicitudCotizacion> nuevas = List.of(solicitudRecibida(3L));
        when(repositorio.findByEstadoOrderByIdDesc(EstadoSolicitud.NUEVA)).thenReturn(nuevas);

        assertThat(servicio.listar(EstadoSolicitud.NUEVA)).isSameAs(nuevas);
    }

    @Test
    void elContadorSoloCuentaLasNuevas() {
        when(repositorio.countByEstado(EstadoSolicitud.NUEVA)).thenReturn(4L);

        assertThat(servicio.totalNuevas()).isEqualTo(4L);
    }

    @Test
    void unaSolicitudQueNoExisteResponde404() {
        when(repositorio.findById(99L)).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> servicio.obtener(99L));

        assertThat(error.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void unaSolicitudNuevaSePuedeTrabajar() {
        SolicitudCotizacion nueva = solicitudRecibida(1L);
        when(repositorio.findById(1L)).thenReturn(Optional.of(nueva));

        assertThat(servicio.obtenerNueva(1L)).isSameAs(nueva);
    }

    @Test
    void descartarGuardaElMotivoYPasaADescartada() {
        SolicitudCotizacion nueva = solicitudRecibida(1L);
        when(repositorio.findById(1L)).thenReturn(Optional.of(nueva));

        SolicitudCotizacion descartada = servicio.descartar(1L, MotivoDescarte.PRECIO);

        assertThat(descartada.getEstado()).isEqualTo(EstadoSolicitud.DESCARTADA);
        assertThat(descartada.getMotivoDescarte()).isEqualTo(MotivoDescarte.PRECIO);
    }

    @Test
    void unaSolicitudConvertidaNoSePuedeDescartar() {
        SolicitudCotizacion convertida = solicitudRecibida(1L);
        convertida.convertir(cotizacionCreada());
        when(repositorio.findById(1L)).thenReturn(Optional.of(convertida));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> servicio.descartar(1L, MotivoDescarte.OTRO));

        assertThat(error.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(convertida.getEstado()).isEqualTo(EstadoSolicitud.CONVERTIDA);
        assertThat(convertida.getMotivoDescarte()).isNull();
    }

    @Test
    void unaSolicitudDescartadaNoSePuedeDescartarDeNuevo() {
        SolicitudCotizacion descartada = solicitudRecibida(1L);
        descartada.descartar(MotivoDescarte.DUPLICADA);
        when(repositorio.findById(1L)).thenReturn(Optional.of(descartada));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> servicio.descartar(1L, MotivoDescarte.PRECIO));

        assertThat(error.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(descartada.getMotivoDescarte()).isEqualTo(MotivoDescarte.DUPLICADA);
    }

    @Test
    void convertirGuardaLaCotizacionYPasaAConvertida() {
        SolicitudCotizacion nueva = solicitudRecibida(1L);
        Cotizacion cotizacion = cotizacionCreada();
        when(repositorio.findById(1L)).thenReturn(Optional.of(nueva));

        servicio.convertir(1L, cotizacion);

        assertThat(nueva.getEstado()).isEqualTo(EstadoSolicitud.CONVERTIDA);
        assertThat(nueva.getCotizacion()).isSameAs(cotizacion);
    }

    @Test
    void unaSolicitudDescartadaNoSePuedeConvertir() {
        SolicitudCotizacion descartada = solicitudRecibida(1L);
        descartada.descartar(MotivoDescarte.SIN_EQUIPO);
        when(repositorio.findById(1L)).thenReturn(Optional.of(descartada));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> servicio.convertir(1L, cotizacionCreada()));

        assertThat(error.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(descartada.getEstado()).isEqualTo(EstadoSolicitud.DESCARTADA);
        assertThat(descartada.getCotizacion()).isNull();
    }

    @Test
    void unaSolicitudYaConvertidaNoSePuedeConvertirDeNuevo() {
        SolicitudCotizacion convertida = solicitudRecibida(1L);
        Cotizacion primera = cotizacionCreada();
        convertida.convertir(primera);
        when(repositorio.findById(1L)).thenReturn(Optional.of(convertida));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> servicio.convertir(1L, cotizacionCreada()));

        assertThat(error.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(convertida.getCotizacion()).isSameAs(primera);
    }

    @Test
    void losCandidatosSeBuscanPorCorreoTelefonoYEmpresa() {
        SolicitudCotizacion nueva = solicitudRecibida(1L);
        Cliente existente = new Cliente("Laura", "Méndez", "Ríos", "Refaccionaria del Norte S.A. de C.V.",
                "6871458820", "compras@refaccionaria.mx", LocalDate.of(2026, 10, 1));
        when(clientes.candidatos("compras@refaccionaria.mx", "6871458820", "Refaccionaria del Norte S.A. de C.V."))
                .thenReturn(List.of(existente));

        assertThat(servicio.candidatos(nueva)).containsExactly(existente);
    }
}