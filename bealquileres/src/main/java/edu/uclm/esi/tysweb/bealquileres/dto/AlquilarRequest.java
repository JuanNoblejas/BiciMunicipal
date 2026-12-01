package edu.uclm.esi.tysweb.bealquileres.dto;

// Alquilar, paso 4: la bicicleta que elige el ciudadano y la estación a la que va.
public record AlquilarRequest(Long idBicicleta, Long idEstacionDestino) {
}
