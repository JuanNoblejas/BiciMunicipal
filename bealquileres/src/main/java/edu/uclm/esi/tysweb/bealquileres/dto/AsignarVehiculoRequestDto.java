package edu.uclm.esi.tysweb.bealquileres.dto;

/**
 * AsignarVehiculoRequestDto
 * Solo se usa "cantidad". El campo "municipio" se ignora: bealquileres obtiene
 * siempre el municipio del empleado de beusu (apartado 9.1 del enunciado).
 */
public record AsignarVehiculoRequestDto(String municipio, Integer cantidad) {

}
