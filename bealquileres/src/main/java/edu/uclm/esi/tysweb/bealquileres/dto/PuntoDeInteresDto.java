package edu.uclm.esi.tysweb.bealquileres.dto;

// Punto de interés que se muestra al empleado para elegir dónde poner una estación.
public record PuntoDeInteresDto(String id, String calle, String numero, String codigoPostal,
        Double latitud, Double longitud) {
}
