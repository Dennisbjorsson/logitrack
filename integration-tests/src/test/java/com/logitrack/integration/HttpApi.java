package com.logitrack.integration;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

final class HttpApi {
    static final ObjectMapper JSON = new ObjectMapper();

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    HttpResponse<String> send(int port, String method, String path, String token, Map<String, String> body)
            throws InterruptedException {
        try {
            var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                    .timeout(Duration.ofSeconds(5))
                    .header("Accept", "application/json");
            if (token != null) {
                request.header("Authorization", "Bearer " + token);
            }
            var publisher = HttpRequest.BodyPublishers.noBody();
            if (body != null) {
                request.header("Content-Type", "application/json");
                publisher = HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body));
            }
            return client.send(request.method(method, publisher).build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException | IllegalArgumentException exception) {
            // Os corpos e cabeçalhos podem conter credenciais ou JWTs.
            throw new AssertionError("Falha HTTP em " + method + " " + port + path);
        }
    }

    JsonNode get(int port, String path, String token) throws InterruptedException {
        return expectJson(200, send(port, "GET", path, token, null));
    }

    HttpResponse<String> expectStatus(int expected, HttpResponse<String> response) {
        assertEquals(expected, response.statusCode(),
                () -> response.request().method() + " " + response.uri());
        return response;
    }

    JsonNode expectJson(int expected, HttpResponse<String> response) {
        expectStatus(expected, response);
        return parseJson(response.body(), response.uri().getPath());
    }

    static JsonNode parseJson(String body, String source) {
        try {
            var result = JSON.readTree(body);
            assertNotNull(result, "Resposta JSON ausente em " + source);
            return result;
        } catch (JsonProcessingException exception) {
            throw new AssertionError("Resposta JSON inválida em " + source);
        }
    }
}
