package mx.montacargasobregon.backend.cobros.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import mx.montacargasobregon.backend.cobros.modelo.Cobro;
import mx.montacargasobregon.backend.usuarios.TipoUsuario;

/** Representación de un cobro por daños o reparaciones registrado en una renta (HU17). */
public record CobroResponse(
        Long id,
        Long rentaId,
        Long equipoId,
        String numeroUnidad,
        String equipo,
        String concepto,
        BigDecimal monto,
        LocalDate fecha,
        String registradoPor,
        TipoUsuario rolRegistradoPor,
        LocalDateTime registradoEn) {

    public static CobroResponse de(Cobro c) {
        var eq = c.getEquipo();
        var usuario = c.getRegistradoPor();
        String nombreEquipo = eq.getModelo().getMarca() + " " + eq.getModelo().getNombre();
        String nombreUsuario = (usuario.getNombres() + " " + usuario.getApellidoPaterno()).trim();
        return new CobroResponse(
                c.getId(),
                c.getRenta().getId(),
                eq.getId(),
                eq.getNumeroUnidad(),
                nombreEquipo,
                c.getConcepto(),
                c.getMonto(),
                c.getFecha(),
                nombreUsuario,
                usuario.getTipo(),
                c.getRegistradoEn());
    }
}
