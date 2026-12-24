package com.logitrack.integration;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.assertTrue;

final class LocalStackQueue {
    private static final String PEEK_URL = "http://127.0.0.1:4566/_aws/sqs/messages/"
            + "us-east-1/000000000000/delivery-notifications?ShowInvisible=true&ShowDelayed=true";

    JsonNode messages() throws InterruptedException {
        var command = new ProcessBuilder("docker", "compose", "exec", "-T", "localstack", "curl",
                "--fail", "--silent", "--max-time", "5",
                "--header", "Content-Type: application/x-amz-json-1.0", PEEK_URL)
                .redirectError(ProcessBuilder.Redirect.DISCARD);
        try {
            var process = command.start();
            try (var output = process.getInputStream()) {
                var reader = new FutureTask<byte[]>(output::readAllBytes);
                Thread.startVirtualThread(reader);
                try {
                    if (!process.waitFor(10, TimeUnit.SECONDS)) {
                        throw new AssertionError("Tempo esgotado consultando delivery-notifications no LocalStack.");
                    }
                    assertTrue(process.exitValue() == 0,
                            "Falha ao consultar delivery-notifications. Verifique o LocalStack e a fila no Compose.");
                    var body = new String(reader.get(2, TimeUnit.SECONDS), StandardCharsets.UTF_8);
                    var response = HttpApi.parseJson(body, "delivery-notifications");
                    assertTrue(response.isObject(), "O LocalStack deve retornar um objeto JSON.");
                    var messages = response.path("Messages");
                    if (messages.isMissingNode()) {
                        return HttpApi.JSON.createArrayNode();
                    }
                    assertTrue(messages.isArray(), "O LocalStack deve retornar uma lista de mensagens.");
                    return messages;
                } finally {
                    if (process.isAlive()) {
                        process.destroyForcibly();
                    }
                }
            }
        } catch (IOException | ExecutionException | TimeoutException exception) {
            throw new AssertionError("Não foi possível ler a fila delivery-notifications pelo Docker Compose.");
        }
    }

    JsonNode notificationFor(String orderId) throws InterruptedException {
        for (var message : messages()) {
            JsonNode body;
            try {
                body = HttpApi.JSON.readTree(message.path("Body").asText(""));
            } catch (JsonProcessingException exception) {
                // Mensagens de outros pedidos podem usar outro formato.
                continue;
            }
            if (body != null && orderId.equals(body.path("orderId").asText())) {
                return body;
            }
        }
        return null;
    }
}
