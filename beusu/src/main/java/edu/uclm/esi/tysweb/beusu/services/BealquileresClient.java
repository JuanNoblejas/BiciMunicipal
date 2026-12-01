package edu.uclm.esi.tysweb.beusu.services;

import java.net.http.HttpClient;
import java.time.Duration;

import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.esi.tysweb.beusu.dto.CompraBealquileres;

/**
 * Cliente de bealquileres, para el pago de las compras de bicicletas (anexo 11.3).
 * Como en el libro (capítulo 27, Figura 709), un backend llama al otro.
 */
@Component
public class BealquileresClient {

    private final RestClient restClient;
    private final String claveBackends;

    public BealquileresClient(@Value("${beusu.bealquileres-url:http://localhost:8081}") String baseUrl,
                              @Value("${beusu.clave-backends}") String claveBackends,
                              @Value("${beusu.bealquileres.connect-timeout-ms:5000}") int connectTimeoutMs,
                              @Value("${beusu.bealquileres.read-timeout-ms:30000}") int readTimeoutMs) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(connectTimeoutMs))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
        this.claveBackends = claveBackends;
    }

    // Pide a bealquileres los datos de una compra (sobre todo el importe). Se envía el
    // token del empleado: bealquileres comprueba con beusu que la compra es suya.
    public CompraBealquileres getCompra(String sessionToken, String idCompra) {
        try {
            return restClient.get()
                    .uri("/api/vehiculos/getCompra/{idCompra}", idCompra)
                    .header("sessionToken", sessionToken)
                    .retrieve()
                    .body(CompraBealquileres.class);
        } catch (RestClientResponseException e) {
            throw mismoError(e);
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "No se pudo contactar con bealquileres");
        }
    }

    // Pide a bealquileres la asignación definitiva de las bicicletas de la compra.
    // Lleva la clave compartida entre backends (libro, capítulo 31, secciones 2 y 3).
    public CompraBealquileres confirmarCompra(String idCompra) {
        try {
            return restClient.post()
                    .uri("/api/vehiculos/confirmarCompra/{idCompra}", idCompra)
                    .header("Authorization", "Bearer " + this.claveBackends)
                    .retrieve()
                    .body(CompraBealquileres.class);
        } catch (RestClientResponseException e) {
            throw mismoError(e);
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "No se pudo contactar con bealquileres");
        }
    }

    // Si bealquileres responde con un error, beusu devuelve el mismo código y mensaje.
    private ResponseStatusException mismoError(RestClientResponseException e) {
        String detail = "Error en bealquileres";
        try {
            detail = new JSONObject(e.getResponseBodyAsString()).optString("detail", detail);
        } catch (RuntimeException ignorada) {
            // La respuesta no era JSON: dejamos el mensaje genérico.
        }
        return new ResponseStatusException(HttpStatus.valueOf(e.getStatusCode().value()), detail);
    }
}
