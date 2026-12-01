package edu.uclm.esi.tysweb.bealquileres.dto;

// Estación de recarga tal y como se envía al frontend.
// "bicicletas" es el número de bicicletas que hay ahora en ella.
public record EstacionDto(Long id, String direccion, Double latitud, Double longitud,
        int capacidad, long bicicletas) {
}
