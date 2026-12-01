package edu.uclm.esi.tysweb.bealquileres.dto;

// Bicicleta que se puede alquilar en una estación (Alquilar, paso 3), con su
// batería en % y la autonomía que le queda en km (RN-BIC-01: 100 % = 50 km).
public record BicicletaDisponibleDto(Long id, String matricula, double bateria, double autonomiaKm) {
}
