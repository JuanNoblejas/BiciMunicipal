package edu.uclm.esi.tysweb.beusu.services;

import org.apache.http.HttpEntity;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClientBuilder;
import org.apache.http.util.EntityUtils;
import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;

public class HttpClient {
    private final int connectTimeoutMs;
    private final int connectionRequestTimeoutMs;
    private final int socketTimeoutMs;

    public HttpClient(int connectTimeoutMs, int connectionRequestTimeoutMs, int socketTimeoutMs) {
        this.connectTimeoutMs = connectTimeoutMs;
        this.connectionRequestTimeoutMs = connectionRequestTimeoutMs;
        this.socketTimeoutMs = socketTimeoutMs;
    }

    public String sendPost(String url, JSONArray headers, JSONObject payload) {
        RequestConfig requestConfig = RequestConfig.custom()
                .setConnectTimeout(connectTimeoutMs)
                .setConnectionRequestTimeout(connectionRequestTimeoutMs)
                .setSocketTimeout(socketTimeoutMs)
                .build();
        try (CloseableHttpClient client = HttpClientBuilder.create()
                .setDefaultRequestConfig(requestConfig)
                .build()) {
            HttpPost post = new HttpPost(url);
            post.setEntity(new StringEntity(payload.toString(), java.nio.charset.StandardCharsets.UTF_8));
            for (int i = 0; i < headers.length(); i++) {
                String header = headers.getString(i);
                int separator = header.indexOf(':');
                if (separator < 0) {
                    throw new IllegalArgumentException("Cabecera HTTP no válida: " + header);
                }
                post.setHeader(header.substring(0, separator).trim(),
                        header.substring(separator + 1).trim());
            }
            try (CloseableHttpResponse response = client.execute(post)) {
                HttpEntity entity = response.getEntity();
                String responseText = entity == null ? "" : EntityUtils.toString(entity);
                if (response.getStatusLine().getStatusCode() >= 400) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_GATEWAY,
                            "Sendinblue rechazó el correo: " + responseText);
                }
                return responseText;
            }
        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (IOException | RuntimeException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "No se pudo enviar el correo de confirmación",
                    exception);
        }
    }
}
