package edu.uclm.esi.tysweb.beusu.http;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Registro histórico de las peticiones recibidas por beusu (RT-LOG-01, RC-AUD-01).
 *
 * Es un filtro como el del libro (capítulo 26, Figura 668): gracias a @Component,
 * Spring lo ejecuta en todas las peticiones, antes y después de que lleguen al
 * controlador. Por cada petición escribe una línea con el momento (lo añade el
 * propio log), el método, el recurso, el código de respuesta y la duración
 * (RC-AUD-02).
 *
 * RC-SEC-05: no se registran ni los parámetros de la URL (en ellos viaja el
 * sessionToken) ni el cuerpo de la petición (contraseñas). Los tokens que van
 * dentro de la ruta se sustituyen por ***.
 */
@Component
public class RequestLogFilter extends OncePerRequestFilter {

    private static final Logger LOGGER = LoggerFactory.getLogger(RequestLogFilter.class);

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        long inicio = System.currentTimeMillis();
        try {
            // La petición sigue su camino hasta el controlador.
            filterChain.doFilter(request, response);
        } catch (IOException | ServletException | RuntimeException e) {
            // Si algo falla sin controlar, la respuesta será un 500.
            registrar(request, 500, inicio);
            throw e;
        }
        // Al volver, la respuesta ya tiene su código de estado.
        registrar(request, response.getStatus(), inicio);
    }

    private void registrar(HttpServletRequest request, int estado, long inicio) {
        long duracion = System.currentTimeMillis() - inicio;
        LOGGER.info("PETICION {} {} -> {} ({} ms)",
                request.getMethod(), recurso(request), estado, duracion);
    }

    // Devuelve el recurso solicitado sin datos sensibles: getRequestURI() no incluye
    // los parámetros (?sessionToken=...), y los tokens de la ruta se ocultan.
    private String recurso(HttpServletRequest request) {
        return request.getRequestURI()
                .replaceAll("/(confirm|reset-password)/[^/]+", "/$1/***");
    }
}
