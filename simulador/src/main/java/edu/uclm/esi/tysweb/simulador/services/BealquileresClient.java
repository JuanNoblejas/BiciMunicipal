package edu.uclm.esi.tysweb.simulador.services;

import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import edu.uclm.esi.tysweb.simulador.model.Vehiculo;

/**
 * Caso de uso Dejar, paso 2: el simulador informa a bealquileres de que una
 * bicicleta alquilada ha llegado a su estación de destino.
 * La llamada va protegida con la clave que comparten los backends (como la
 * confirmación de compras entre beusu y bealquileres; libro, capítulo 31).
 */
@Service
public class BealquileresClient {

    private final RestClient restClient;
    private final String claveBackends;
    private final int reintentos;
    private final long esperaEntreReintentosMs;

    public BealquileresClient(
            @Value("${simulador.bealquileres-url:http://localhost:8081}") String baseUrl,
            @Value("${simulador.clave-backends:clave-desarrollo-tysweb-2627}") String claveBackends,
            @Value("${simulador.dejar.reintentos:60}") int reintentos,
            @Value("${simulador.dejar.espera-ms:10000}") long esperaEntreReintentosMs) {
        SimpleClientHttpRequestFactory tiempos = new SimpleClientHttpRequestFactory();
        tiempos.setConnectTimeout(5000);
        tiempos.setReadTimeout(30000);
        this.restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(tiempos).build();
        this.claveBackends = claveBackends;
        this.reintentos = reintentos;
        this.esperaEntreReintentosMs = esperaEntreReintentosMs;
    }

    /**
     * Avisa de la llegada con la distancia recorrida y la batería que le queda.
     * Si bealquileres no está disponible, se reintenta cada cierto tiempo
     * (RC-DISP-01, DA-EXT-01). Como en bealquileres "dejar" se puede repetir sin
     * efectos, reintentar nunca deja datos duplicados.
     * Devuelve true si bealquileres ha recibido el aviso.
     */
    public boolean notificarLlegada(Vehiculo vehiculo) {
        for (int intento = 1; intento <= this.reintentos; intento++) {
            try {
                this.restClient.post()
                        .uri("/api/alquileres/dejar/{id}", vehiculo.getIdAlquiler())
                        .header("Authorization", "Bearer " + this.claveBackends)
                        .body(Map.of("distanciaMetros", vehiculo.getDistanciaRecorrida(),
                                "bateria", vehiculo.getBateria()))
                        .retrieve()
                        .toBodilessEntity();
                return true;
            } catch (RestClientException e) {
                System.out.println("No se pudo avisar a bealquileres de la llegada del alquiler "
                        + vehiculo.getIdAlquiler() + " (intento " + intento + "): " + e.getMessage());
                try {
                    Thread.sleep(this.esperaEntreReintentosMs);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return false;
                }
            }
        }
        return false;
    }
}
