package mx.montacargasobregon.backend.rentas.servicio;

import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import mx.montacargasobregon.backend.cobros.repositorio.CobroRepository;
import mx.montacargasobregon.backend.rentas.dto.RentaMapper;
import mx.montacargasobregon.backend.rentas.dto.RentaResponseDTO;
import mx.montacargasobregon.backend.rentas.modelo.Renta;
import mx.montacargasobregon.backend.rentas.repositorio.RentaRepository;

@Service
@RequiredArgsConstructor
public class RentaService {

    private final RentaRepository rentaRepository;
    private final RentaMapper rentaMapper;
    private final CobroRepository cobroRepository;

    @Transactional(readOnly = true)
    public List<RentaResponseDTO> listarRentas() {
        List<Renta> rentas = rentaRepository.findAllConDetalles();
        if (rentas.isEmpty()) {
            return List.of();
        }
        Set<Long> rentasConCobro = cobroRepository.findRentaIdsConCobro(
                rentas.stream().map(Renta::getId).toList());
        return rentas.stream()
                .map(renta -> rentaMapper.toResponse(renta, rentasConCobro.contains(renta.getId())))
                .toList();
    }
}
