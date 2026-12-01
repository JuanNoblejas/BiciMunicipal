package edu.uclm.esi.tysweb.bealquileres.dto;

import java.util.List;

// Caso de uso Ubicar bicicletas: estación elegida y bicicletas que se llevan a ella.
public record UbicarVehiculosRequest(Long idEstacion, List<Long> idsVehiculos) {
}
