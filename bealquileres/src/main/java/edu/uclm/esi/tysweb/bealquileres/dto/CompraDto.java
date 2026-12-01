package edu.uclm.esi.tysweb.bealquileres.dto;

import java.time.LocalDateTime;

// Compra de bicicletas tal y como se envía al frontend y a beusu.
// "caducada" indica que han pasado los 30 minutos de la prerreserva (RN-COM-02).
public record CompraDto(String id, String municipio, int cantidad, long importe,
        LocalDateTime horaPrerreserva, String estado, boolean caducada) {
}
