package edu.uclm.esi.tysweb.bealquileres.ws;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

import edu.uclm.esi.tysweb.bealquileres.dto.MapaDto;
import edu.uclm.esi.tysweb.bealquileres.dto.UserSessionDto;
import edu.uclm.esi.tysweb.bealquileres.services.MapaService;
import edu.uclm.esi.tysweb.bealquileres.services.UserClient;
import tools.jackson.databind.json.JsonMapper;

/**
 * WebSocket del caso de uso Consultar mapa (RT-LOC-02), como el WSGames del libro
 * (capítulo 21, Figura 484).
 *
 * El frontend se conecta a ws://.../wsMapa?sessionToken=... :
 *  - Al conectarse se valida el token con beusu y se obtiene el municipio del
 *    empleado (paso 2). Si no es válido, se le avisa y se cierra la conexión.
 *  - Cada pocos segundos se envía a cada empleado conectado el mapa de su
 *    municipio, con la posición de las bicicletas según el simulador (paso 4).
 */
@Component
public class WSMapa extends TextWebSocketHandler {

    private final UserClient userClient;
    private final MapaService mapaService;
    private final JsonMapper jsonMapper;

    // Sesiones abiertas y municipio del empleado de cada una (por id de sesión).
    private final Map<String, WebSocketSession> sesiones = new ConcurrentHashMap<>();
    private final Map<String, String> municipios = new ConcurrentHashMap<>();

    public WSMapa(UserClient userClient, MapaService mapaService, JsonMapper jsonMapper) {
        this.userClient = userClient;
        this.mapaService = mapaService;
        this.jsonMapper = jsonMapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        // El navegador no puede añadir cabeceras a un WebSocket: el token viaja
        // como parámetro de la url.
        String token = UriComponentsBuilder.fromUri(session.getUri()).build()
                .getQueryParams().getFirst("sessionToken");
        try {
            UserSessionDto empleado = this.userClient.validarEmpleado(token);
            MapaDto mapa = this.mapaService.getMapa(empleado.municipio());
            if (mapa == null) {
                this.cerrarConError(session, "Primero hay que cargar los puntos de interés de tu municipio");
                return;
            }
            this.sesiones.put(session.getId(), session);
            this.municipios.put(session.getId(), empleado.municipio());
            this.enviar(session, this.jsonMapper.writeValueAsString(mapa));
        } catch (ResponseStatusException e) {
            this.cerrarConError(session, e.getReason());
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        this.sesiones.remove(session.getId());
        this.municipios.remove(session.getId());
    }

    // Cada pocos segundos (5 por defecto) se envía el mapa actualizado a los
    // empleados conectados. El mapa de cada municipio se calcula una sola vez.
    @Scheduled(fixedDelayString = "${bealquileres.mapa.intervalo-ms:5000}")
    public void enviarPosiciones() {
        for (String municipio : Map.copyOf(this.municipios).values().stream().distinct().toList()) {
            MapaDto mapa = this.mapaService.getMapa(municipio);
            if (mapa == null)
                continue;
            String json = this.jsonMapper.writeValueAsString(mapa);
            this.municipios.forEach((idSesion, municipioSesion) -> {
                if (municipioSesion.equals(municipio)) {
                    WebSocketSession session = this.sesiones.get(idSesion);
                    if (session != null)
                        this.enviar(session, json);
                }
            });
        }
    }

    // Envía un mensaje de error al cliente y cierra la conexión.
    private void cerrarConError(WebSocketSession session, String detail) throws IOException {
        String json = this.jsonMapper.writeValueAsString(Map.of("tipo", "error", "detail", detail));
        this.enviar(session, json);
        session.close(CloseStatus.POLICY_VIOLATION);
    }

    // sendMessage no se puede llamar a la vez desde dos hilos sobre la misma sesión.
    private void enviar(WebSocketSession session, String json) {
        synchronized (session) {
            try {
                if (session.isOpen())
                    session.sendMessage(new TextMessage(json));
            } catch (IOException e) {
                this.afterConnectionClosed(session, CloseStatus.SERVER_ERROR);
            }
        }
    }
}
