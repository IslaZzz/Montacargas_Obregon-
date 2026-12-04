package mx.montacargasobregon.backend.equipos.servicio;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import mx.montacargasobregon.backend.equipos.dto.CategoriaLibreResponse;

@Service
public class DisponibilidadPublicaService {

    private final CategoriaService categorias;
    private final DisponibilidadService disponibilidad;

    public DisponibilidadPublicaService(CategoriaService categorias, DisponibilidadService disponibilidad) {
        this.categorias = categorias;
        this.disponibilidad = disponibilidad;
    }

    @Transactional(readOnly = true)
    public List<CategoriaLibreResponse> consultar(LocalDate desde, LocalDate hasta, List<Long> categoriaIds) {
        if (desde == null || hasta == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Elige la fecha de entrega y la de recolección");
        }
        if (!hasta.isAfter(desde)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La recolección debe ser después de la entrega");
        }

        Map<Long, Long> libres = disponibilidad.libresPorCategoria(desde, hasta);
        return categorias.listar().stream()
                .filter(c -> categoriaIds == null || categoriaIds.isEmpty() || categoriaIds.contains(c.getId()))
                .map(c -> new CategoriaLibreResponse(c.getId(), c.getNombre(), libres.getOrDefault(c.getId(), 0L)))
                .toList();
    }
}
