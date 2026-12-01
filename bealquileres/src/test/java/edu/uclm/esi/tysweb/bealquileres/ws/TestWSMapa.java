package edu.uclm.esi.tysweb.bealquileres.ws;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;

/**
 * Prueba del WebSocket del mapa con un cliente WebSocket, como en el libro
 * (capítulo 22, secciones 2 a 4: WebSocket cliente para los casos de prueba).
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
public class TestWSMapa {

    @LocalServerPort
    private int port;

    // Sin token de sesión: el servidor envía un mensaje de error y cierra la conexión.
    @Test
    void testConexionSinToken() throws Exception {
        CompletableFuture<String> mensaje = new CompletableFuture<>();
        CompletableFuture<CloseStatus> cierre = new CompletableFuture<>();

        new StandardWebSocketClient().execute(new TextWebSocketHandler() {
            @Override
            protected void handleTextMessage(WebSocketSession session, TextMessage message) {
                mensaje.complete(message.getPayload());
            }

            @Override
            public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
                cierre.complete(status);
            }
        }, "ws://localhost:" + this.port + "/wsMapa").get(5, TimeUnit.SECONDS);

        String recibido = mensaje.get(5, TimeUnit.SECONDS);
        assertTrue(recibido.contains("\"tipo\":\"error\""));
        assertTrue(recibido.contains("Sesión requerida"));
        assertEquals(CloseStatus.POLICY_VIOLATION.getCode(), cierre.get(5, TimeUnit.SECONDS).getCode());
    }
}
