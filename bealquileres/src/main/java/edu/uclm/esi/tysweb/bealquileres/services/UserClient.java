package edu.uclm.esi.tysweb.bealquileres.services;

import edu.uclm.esi.tysweb.bealquileres.dto.UserSessionDto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

/**
 * Cliente de beusu. bealquileres no tiene usuarios: cada vez que recibe una
 * petición protegida pregunta a beusu si el token de sesión es válido
 * (RT-AUT-02, RC-SEC-02) y quién es el usuario (apartado 9.1 del enunciado).
 */
@Component
public class UserClient {
    private final RestClient restClient;

    public UserClient(@Value("${bealquileres.beusu-url:http://localhost:8080}") String baseUrl,
                      @Value("${bealquileres.http.connect-timeout-ms:5000}") int connectTimeoutMs,
                      @Value("${bealquileres.http.read-timeout-ms:30000}") int readTimeoutMs) {
        this.restClient = RestClientConTiempoDeEspera.crear(baseUrl, connectTimeoutMs, readTimeoutMs);
    }

    public UserSessionDto validateSession(String sessionToken) {
        if (sessionToken == null || sessionToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sesión requerida");
        }
        try {
            return restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/users/validateSession")
                            .queryParam("sessionToken", sessionToken)
                            .build())
                    .retrieve()
                    .body(UserSessionDto.class);
        } catch (org.springframework.web.client.RestClientResponseException exception) {
            throw new ResponseStatusException(
                    HttpStatus.valueOf(exception.getStatusCode().value()),
                    "La sesión no es válida",
                    exception);
        } catch (org.springframework.web.client.RestClientException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "No se pudo validar la sesión con beusu",
                    exception);
        }
    }

    // Casos de uso del empleado de ayuntamiento: la sesión debe ser válida y el
    // usuario debe ser un empleado (tiene municipio). El municipio que se usa es
    // siempre el que dice beusu, nunca uno enviado por el frontend (apartado 9.1).
    public UserSessionDto validarEmpleado(String sessionToken) {
        UserSessionDto user = validateSession(sessionToken);
        if (user.ciudadano() || user.municipio() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Esta operación solo la pueden realizar los empleados de ayuntamiento");
        }
        return user;
    }

    // Caso de uso Alquilar: solo lo realizan los ciudadanos (enunciado 6.2.2).
    public UserSessionDto validarCiudadano(String sessionToken) {
        UserSessionDto user = validateSession(sessionToken);
        if (!user.ciudadano()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Esta operación solo la pueden realizar los ciudadanos");
        }
        return user;
    }
}
