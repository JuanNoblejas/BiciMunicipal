package edu.uclm.esi.tysweb.bealquileres.dto;

// Estado del municipio del empleado: si sus puntos de interés están cargados
// en la base de datos de alquileres y cuántos hay.
public record MunicipioDto(String municipio, boolean cargado, long puntosDeInteres,
        Double latitud, Double longitud) {
}
