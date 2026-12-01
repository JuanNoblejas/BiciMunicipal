package edu.uclm.esi.tysweb.bealquileres.dto;

import java.util.List;

import edu.uclm.esi.tysweb.bealquileres.http.VehiculoSimulador;

// Mensaje que bealquileres envía por el WebSocket al mapa de feayto
// (caso de uso Consultar mapa):
//  - el municipio y su centro (para colocar el mapa),
//  - sus estaciones (con cuántas bicicletas hay en cada una),
//  - las bicicletas en circulación según el simulador,
//  - si el simulador ha respondido (escenario alternativo: dependencia caída).
public record MapaDto(String tipo, String municipio, Double latitud, Double longitud,
        List<EstacionDto> estaciones, List<VehiculoSimulador> bicicletas,
        boolean simuladorDisponible) {
}
