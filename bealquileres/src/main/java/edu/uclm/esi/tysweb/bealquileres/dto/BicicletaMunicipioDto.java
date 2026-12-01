package edu.uclm.esi.tysweb.bealquileres.dto;

// Bicicleta asignada al municipio del empleado, con la estación en la que está
// (idEstacion y estacion son null si no está en ninguna) y su observación.
public record BicicletaMunicipioDto(Long id, String matricula, Double bateria, Boolean activo,
        Long idEstacion, String estacion, Double latitud, Double longitud, String observacion) {
}
