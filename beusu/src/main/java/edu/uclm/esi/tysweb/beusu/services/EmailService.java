package edu.uclm.esi.tysweb.beusu.services;

import edu.uclm.esi.tysweb.beusu.model.Token;
import edu.uclm.esi.tysweb.beusu.model.User;
import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Async;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

@Service
public class EmailService {
    private static final Logger LOGGER = LoggerFactory.getLogger(EmailService.class);
    private final boolean enabled;
    private final String backendUrl;
    private final int httpConnectTimeoutMs;
    private final int httpConnectionRequestTimeoutMs;
    private final int httpSocketTimeoutMs;

    public EmailService(@Value("${beusu.mail.enabled:false}") boolean enabled,
                        @Value("${beusu.backend-url:http://localhost:8080}") String backendUrl,
                        @Value("${beusu.mail.connect-timeout-ms:10000}") int httpConnectTimeoutMs,
                        @Value("${beusu.mail.connection-request-timeout-ms:10000}") int httpConnectionRequestTimeoutMs,
                        @Value("${beusu.mail.socket-timeout-ms:15000}") int httpSocketTimeoutMs) {
        this.enabled = enabled;
        this.backendUrl = backendUrl;
        this.httpConnectTimeoutMs = httpConnectTimeoutMs;
        this.httpConnectionRequestTimeoutMs = httpConnectionRequestTimeoutMs;
        this.httpSocketTimeoutMs = httpSocketTimeoutMs;
    }

    public void sendConfirmation(User user, Token token) {
        if (!enabled) {
            LOGGER.info("Correo de confirmación desactivado para {}", user.getEmail());
            return;
        }

        sendBrevoMessage(user, "welcome.html.txt", null, token.getId());
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void sendRegistrationConfirmation(RegistrationConfirmationEvent event) {
        try {
            sendConfirmation(event.user(), event.token());
        } catch (RuntimeException exception) {
            LOGGER.error("No se pudo enviar el correo de confirmación a {}",
                    event.user().getEmail(), exception);
        }
    }

    public void sendAccountConfirmed(User user) {
        if (!enabled) {
            LOGGER.info("Correo de cuenta confirmada desactivado para {}", user.getEmail());
            return;
        }

        sendBrevoMessage(user, "account-confirmed.html.txt", "Cuenta confirmada", null);
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void sendAccountConfirmedNotification(AccountConfirmedEvent event) {
        try {
            sendAccountConfirmed(event.user());
        } catch (RuntimeException exception) {
            LOGGER.error("No se pudo enviar el correo de cuenta confirmada a {}",
                    event.user().getEmail(), exception);
        }
    }

    // Correo de recuperación de contraseña. Igual que el de confirmación de cuenta
    // (libro, Figuras 641 a 643): plantilla de texto + API http de Sendinblue.
    public void sendPasswordReset(User user) {
        if (!enabled) {
            LOGGER.info("Correo de recuperación desactivado para {}", user.getEmail());
            return;
        }
        sendBrevoMessage(user, "password-reset.html.txt", "Cambia tu contraseña",
                user.getTokenRecuperacion());
    }

    // Se ejecuta después de guardar el token y en segundo plano. Así la respuesta
    // al usuario es siempre la misma, exista o no el correo (RC-SEC-03), y un fallo
    // del proveedor de correo no se convierte en un error visible.
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void sendPasswordResetNotification(PasswordResetEvent event) {
        try {
            sendPasswordReset(event.user());
        } catch (RuntimeException exception) {
            LOGGER.error("No se pudo enviar el correo de recuperación a {}",
                    event.user().getEmail(), exception);
        }
    }

    private String readResource(String name) throws IOException {
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream(name)) {
            if (stream == null) {
                throw new IOException("No se encuentra el recurso " + name);
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

            private void sendBrevoMessage(User user, String templateName,
                                          String subjectOverride, String tokenId) {
                try {
                    String body = readResource(templateName)
                            .replace("#BACKEND_URL#", backendUrl)
                            .replace("#TOKEN#", tokenId == null ? "" : tokenId);
                    String parameters = resolvePlaceholders(readResource("sendinblue.parameters.txt"));
                    JSONObject emailParameters = new JSONObject(parameters);
                    JSONObject payload = new JSONObject();
                    payload.put("sender", emailParameters.getJSONObject("sender"));
                    payload.put("to", new JSONArray()
                            .put(new JSONObject()
                                    .put("email", user.getEmail())
                                    .put("name", user.getUserName())));
                    payload.put("subject", subjectOverride == null
                            ? emailParameters.getString("subject")
                            : subjectOverride);
                    payload.put("htmlContent", body);

            new HttpClient(httpConnectTimeoutMs, httpConnectionRequestTimeoutMs, httpSocketTimeoutMs).sendPost(
                    emailParameters.getString("endpoint"),
                    emailParameters.getJSONArray("headers"),
                    payload);
        } catch (IOException | RuntimeException exception) {
            if (exception instanceof ResponseStatusException responseStatusException) {
                throw responseStatusException;
            }
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "No se pudo preparar el correo de confirmación",
                    exception);
        }
    }

    private String resolvePlaceholders(String value) {
        String resolved = value;
        for (String name : new String[]{"SENDINBLUE_API_KEY", "SENDINBLUE_SENDER_EMAIL"}) {
            String configured = System.getenv(name);
            if (configured == null || configured.isBlank()) {
                configured = System.getProperty(name);
            }
            if (configured == null || configured.isBlank()) {
                throw new IllegalStateException("Configura " + name + " para enviar correos");
            }
            resolved = resolved.replace("${" + name + "}", configured);
        }
        return resolved;
    }
}
