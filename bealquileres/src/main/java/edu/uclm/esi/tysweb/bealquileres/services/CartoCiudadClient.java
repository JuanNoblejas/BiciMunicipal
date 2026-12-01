package edu.uclm.esi.tysweb.bealquileres.services;

import java.util.ArrayList;
import java.util.List;

import edu.uclm.esi.tysweb.bealquileres.model.Feature;
import edu.uclm.esi.tysweb.bealquileres.model.Municipio;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.JsonNode;

/**
 * Cliente de idee.es (puntos de interés / direcciones de los municipios).
 */
@Component
public class CartoCiudadClient {

    private final RestClient restClient;

    public CartoCiudadClient(@Value("${bealquileres.idee-url:https://api-features.idee.es}") String baseUrl,
                             @Value("${bealquileres.http.connect-timeout-ms:5000}") int connectTimeoutMs,
                             @Value("${bealquileres.http.read-timeout-ms:30000}") int readTimeoutMs) {
        this.restClient = RestClientConTiempoDeEspera.crear(baseUrl, connectTimeoutMs, readTimeoutMs);
    }

    public Integer getNumeroDeDirecciones(String municipio) {
        try {
            JsonNode response = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                        .path("/collections/address/items")
                        .queryParam("component_AddressAreaName", municipio)
                        .queryParam("f", "json")
                        .queryParam("limit", 1)
                        .build())
                    .retrieve()
                    .body(JsonNode.class);

            if (response == null)
                return 0;

            return response.path("numberMatched").asInt();
        } catch (RestClientException e) {
            // RC-DISP-01: si idee.es no está disponible se responde de forma controlada.
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "No se pudo consultar idee.es");
        }
    }

    // Pide a idee.es una página de direcciones del municipio (desde "offset", como
    // máximo "limit") y las convierte en puntos de interés (Feature).
    public List<Feature> load(Municipio municipio, int offset, int limit) {
        JsonNode response;
        try {
            response = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                        .path("/collections/address/items")
                        .queryParam("component_AddressAreaName", municipio.getName())
                        .queryParam("f", "json")
                        .queryParam("offset", offset)
                        .queryParam("limit", limit)
                        .build())
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "No se pudo consultar idee.es");
        }

        List<Feature> features = new ArrayList<>();
        if (response == null)
            return features;
        // Cada elemento de "features" es una dirección: sus datos están en
        // "properties" y sus coordenadas [longitud, latitud] en "geometry".
        for (JsonNode jsoFeature : response.path("features")) {
            JsonNode properties = jsoFeature.path("properties");
            JsonNode coordinates = jsoFeature.path("geometry").path("coordinates");

            Feature feature = new Feature();
            feature.setMunicipio(municipio);
            feature.setIdeeId(jsoFeature.path("id").asString());
            feature.setName(properties.path("component_ThoroughfareName").asString());
            feature.setNumber(properties.path("locator_designator_addressNumber").asString());
            feature.setZipCode(properties.path("component_PostalDescriptor").asString());
            feature.setLongitude(coordinates.path(0).asDouble());
            feature.setLatitude(coordinates.path(1).asDouble());
            features.add(feature);
        }
        return features;
    }
}
