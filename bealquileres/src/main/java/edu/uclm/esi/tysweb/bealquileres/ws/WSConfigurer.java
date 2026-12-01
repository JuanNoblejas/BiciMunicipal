package edu.uclm.esi.tysweb.bealquileres.ws;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * Registro del WebSocket del mapa (libro, capítulo 21, Figura 485).
 * A diferencia del libro (new WSGames()), recibimos el WSMapa ya creado por
 * Spring, porque necesita que le inyecten UserClient y MapaService.
 */
@Configuration
@EnableWebSocket
public class WSConfigurer implements WebSocketConfigurer {

    private final WSMapa wsMapa;

    public WSConfigurer(WSMapa wsMapa) {
        this.wsMapa = wsMapa;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(this.wsMapa, "/wsMapa").setAllowedOrigins("*");
    }
}
