package edu.uclm.esi.tysweb.bealquileres.dto;

// Caso de uso Dejar, paso 2: lo que envía el simulador al llegar la bicicleta a su
// destino: metros recorridos y batería que le queda (RN-BIC-02).
public record DejarRequest(Double distanciaMetros, Double bateria) {
}
