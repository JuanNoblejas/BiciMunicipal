package edu.uclm.esi.tysweb.bealquileres.dto;

import java.util.List;

// Alquilar, pasos 2 y 3: la estación en la que está el ciudadano, a cuántos
// metros está, sus bicicletas disponibles y las estaciones a las que puede ir
// (las del mismo municipio con hueco libre).
public record EstacionCercanaDto(String municipio, EstacionDto estacion, long distanciaMetros,
        List<BicicletaDisponibleDto> bicicletas, List<EstacionDto> destinos) {
}
