package edu.uclm.esi.tysweb.beusu.services;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;

import java.net.http.HttpClient;
import java.time.Duration;

@Component
public class IdeeClient {
    private static final Logger LOGGER = LoggerFactory.getLogger(IdeeClient.class);
    private final RestClient restClient;

    public IdeeClient(@Value("${beusu.idee.validation-url}") String validationUrl,
                      @Value("${beusu.idee.connect-timeout-ms:30000}") int connectTimeoutMs,
                      @Value("${beusu.idee.read-timeout-ms:30000}") int readTimeoutMs) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(connectTimeoutMs))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofMillis(readTimeoutMs));

        this.restClient = RestClient.builder()
                .baseUrl(validationUrl)
                .requestFactory(requestFactory)
                .build();
    }

    public boolean existe(String municipio) {
        if (municipio == null || municipio.isBlank())
            return false;

        try {
            JsonNode response = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/collections/address/items")
                            .queryParam("component_AddressAreaName", municipio.trim())
                            .queryParam("f", "json")
                            .queryParam("limit", 1)
                            .build())
                    .retrieve()
                    .body(JsonNode.class);

            return response != null && response.path("numberMatched").asInt() > 0;
        } catch (RestClientException exception) {
            LOGGER.error("No se pudo consultar IDEE para el municipio '{}'", municipio, exception);
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "No se pudo validar el municipio en IDEE: " + exception.getMessage(),
                    exception);
        }
    }
}
