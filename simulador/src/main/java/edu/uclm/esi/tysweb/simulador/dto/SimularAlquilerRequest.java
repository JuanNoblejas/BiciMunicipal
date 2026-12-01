package edu.uclm.esi.tysweb.simulador.dto;

/**
 * Lo que envía bealquileres al alquilar una bicicleta (caso de uso Alquilar, paso 8):
 * qué alquiler y qué bicicleta son, en qué ciudad, los puntos de interés de la
 * estación de origen y de la de destino, y la batería con la que sale (en %).
 */
public record SimularAlquilerRequest(Long idAlquiler, Long idBicicleta, String ciudad,
        String idFeatureOrigen, String idFeatureDestino, Double bateria) {
}
