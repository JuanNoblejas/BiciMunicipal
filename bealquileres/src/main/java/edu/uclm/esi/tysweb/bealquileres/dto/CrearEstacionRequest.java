package edu.uclm.esi.tysweb.bealquileres.dto;

// Datos para crear una estación: el punto de interés elegido y su capacidad.
public record CrearEstacionRequest(String idPuntoDeInteres, Integer capacidad) {
}
