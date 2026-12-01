package edu.uclm.esi.tysweb.bealquileres.dto;

import java.time.LocalDateTime;

// Alquilar, paso 7: lo que feusu muestra al ciudadano cuando ya puede usar la bicicleta.
public record AlquilerDto(Long id, Long idBicicleta, String matricula, double bateria,
        String estacionOrigen, String estacionDestino, LocalDateTime horaInicio) {
}
