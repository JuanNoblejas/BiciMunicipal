package edu.uclm.esi.tysweb.bealquileres.services;

import java.util.List;
import java.util.Map;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;
import edu.uclm.esi.tysweb.bealquileres.http.VehiculoSimulador;

@Component
public class simuladorClient {
    private final RestClient restClient;
    public simuladorClient(@Value("${bealquileres.simulador-url:http://localhost:8082}") String baseUrl,
                           @Value("${bealquileres.http.connect-timeout-ms:5000}") int connectTimeoutMs,
                           @Value("${bealquileres.http.read-timeout-ms:30000}") int readTimeoutMs){
        this.restClient = RestClientConTiempoDeEspera.crear(baseUrl, connectTimeoutMs, readTimeoutMs);
    }
    public List<VehiculoSimulador> getVehiculos(String city) {
        try {
            return restClient.get()
                .uri(uriBuilder -> uriBuilder.path("/simulador/getVehiculos/{city}").build(city))
                .retrieve()
                .body(new ParameterizedTypeReference<List<VehiculoSimulador>>() {});
        } catch (RestClientException e) {
            // RC-DISP-01: si el simulador no está disponible se responde de forma controlada.
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "No se pudo consultar el simulador");
        }
    }

    // Alquilar, paso 8: pide al simulador que mueva la bicicleta alquilada desde el
    // punto de interés de la estación de origen hasta el de la de destino.
    // Si el simulador falla (no está arrancado, o no encuentra la ruta), se lanza
    // un 502 y el alquiler se deshace (RC-REL-01).
    public void simularAlquiler(Long idAlquiler, Long idBicicleta, String ciudad,
                                String idFeatureOrigen, String idFeatureDestino, double bateria) {
        try {
            restClient.post()
                .uri("/simulador/simularAlquiler")
                .body(Map.of("idAlquiler", idAlquiler, "idBicicleta", idBicicleta, "ciudad", ciudad,
                        "idFeatureOrigen", idFeatureOrigen, "idFeatureDestino", idFeatureDestino,
                        "bateria", bateria))
                .retrieve()
                .toBodilessEntity();
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "El simulador no ha podido iniciar la ruta de la bicicleta; inténtalo más tarde");
        }
    }
}
