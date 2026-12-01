package edu.uclm.esi.tysweb.bealquileres.services;

import java.time.Duration;

import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Crea los RestClient que usa bealquileres para llamar a beusu, idee.es y el
 * simulador, siempre con un tiempo máximo de espera (RC-PER-02, DA-EXT-01):
 * si el otro sistema no responde, la petición falla en lugar de quedarse
 * bloqueada indefinidamente.
 */
public class RestClientConTiempoDeEspera {

    public static RestClient crear(String baseUrl, int connectTimeoutMs, int readTimeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
    }
}
