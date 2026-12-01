package edu.uclm.esi.tysweb.bealquileres.http;

/**
 * VehiculoSimulador
 */
public record VehiculoSimulador(String matricula,
    Double latitudOrigen, Double longitudOrigen, String nombreOrigen,
    Double latitudDestino, Double longitudDestino, String nombreDestino,
    Double latitudActual, Double longitudActual, String direccion,
    Double kmh, Double distanciaRecorrida
) {
}