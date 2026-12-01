package edu.uclm.esi.tysweb.bealquileres.http;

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
 * Registro histórico de las peticiones recibidas por bealquileres (RT-LOG-01, RC-AUD-01).
 * Igual que el de beusu: filtro como el del libro (capítulo 26, Figura 668).
 *
 * Por cada petición escribe el momento (lo añade el log), el método, el recurso,
 * el código de respuesta y la duración (RC-AUD-02).
 *
 * RC-SEC-05: no se registran los parámetros de la URL, ni las cabeceras (el
 * sessionToken viaja en ellas), ni el cuerpo de la petición.
 */
@Component
public class RequestLogFilter extends OncePerRequestFilter {

    private static final Logger LOGGER = LoggerFactory.getLogger(RequestLogFilter.class);

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        long inicio = System.currentTimeMillis();
        try {
            filterChain.doFilter(request, response);
        } catch (IOException | ServletException | RuntimeException e) {
            registrar(request, 500, inicio);
            throw e;
        }
        registrar(request, response.getStatus(), inicio);
    }

    private void registrar(HttpServletRequest request, int estado, long inicio) {
        long duracion = System.currentTimeMillis() - inicio;
        LOGGER.info("PETICION {} {} -> {} ({} ms)",
                request.getMethod(), request.getRequestURI(), estado, duracion);
    }
}
