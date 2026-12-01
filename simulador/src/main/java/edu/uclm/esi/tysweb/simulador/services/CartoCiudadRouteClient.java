package edu.uclm.esi.tysweb.simulador.services;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import edu.uclm.esi.tysweb.simulador.dto.RouteResponse;
import edu.uclm.esi.tysweb.simulador.exceptions.RouteException;

@Service
public class CartoCiudadRouteClient {

        private final RestClient restClient;

        // RC-PER-02: tiempos máximos de espera configurables. Sin ellos, si CartoCiudad
        // no contesta, la petición se quedaría bloqueada indefinidamente.
        public CartoCiudadRouteClient(
                        @Value("${simulador.cartociudad.connect-timeout-ms:5000}") int connectTimeoutMs,
                        @Value("${simulador.cartociudad.read-timeout-ms:20000}") int readTimeoutMs) {
                SimpleClientHttpRequestFactory tiempos = new SimpleClientHttpRequestFactory();
                tiempos.setConnectTimeout(connectTimeoutMs);
                tiempos.setReadTimeout(readTimeoutMs);
                this.restClient = RestClient.builder()
                                .baseUrl("https://www.cartociudad.es")
                                .requestFactory(tiempos)
                                .build();
        }

        public RouteResponse getRoute(
                        Double originLatitude,
                        Double originLongitude,
                        Double destinationLatitude,
                        Double destinationLongitude) {

                // CartoCiudad espera "latitud,longitud". Con el orden al revés
                // respondía "Cannot find point" y no se podía simular ninguna ruta.
                // (Las instrucciones de la respuesta sí vienen como [longitud, latitud].)
                String origin = originLatitude + "," + originLongitude;
                String destination = destinationLatitude + "," + destinationLongitude;

                try {

                        RouteResponse response = restClient.get()
                                        .uri(uriBuilder -> uriBuilder
                                                        .path("/services/api/route")
                                                        .queryParam("orig", origin)
                                                        .queryParam("dest", destination)
                                                        .queryParam("locale", "es")
                                                        .queryParam("vehicle", "CAR")
                                                        .build())
                                        .retrieve()
                                        .body(RouteResponse.class);

                        if (response == null) {
                                throw new RouteException(
                                                "CartoCiudad ha devuelto una respuesta vacía");
                        }

                        if (!Boolean.parseBoolean(response.found())) {
                                throw new RouteException(
                                                "No se ha encontrado una ruta entre "
                                                                + origin + " y " + destination);
                        }

                        return response;

                } catch (RestClientResponseException e) {

                        throw new RouteException(
                                        "Error HTTP de CartoCiudad: "
                                                        + e.getStatusCode()
                                                        + " - "
                                                        + e.getResponseBodyAsString());

                } catch (ResourceAccessException e) {

                        throw new RouteException(
                                        "No se ha podido conectar con CartoCiudad: "
                                                        + e.getMessage());

                } catch (RestClientException e) {

                        throw new RouteException(
                                        "Error consultando CartoCiudad: "
                                                        + e.getMessage());
                }
        }
}