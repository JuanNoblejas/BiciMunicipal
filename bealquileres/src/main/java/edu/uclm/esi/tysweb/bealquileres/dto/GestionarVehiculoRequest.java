package edu.uclm.esi.tysweb.bealquileres.dto;

// Caso de uso Gestionar bicicleta: nuevo estado administrativo y observación.
public record GestionarVehiculoRequest(Boolean activo, String observacion) {
}
