package com.logitrack.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfSystemProperty(named = "logitrack.integration.enabled", matches = "true")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Execution(ExecutionMode.SAME_THREAD)
class LogiTrackIT {
    private static final int AUTH = 8081;
    private static final int USERS = 8082;
    private static final int ORDERS = 8083;
    private static final int DELIVERY = 8084;
    private static final int TRACKING = 8085;
    private static final Duration POLL_TIMEOUT = Duration.ofSeconds(120);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final HttpApi http = new HttpApi();
    private final LocalStackQueue queue = new LocalStackQueue();
    private String adminToken;
    private final List<String> promotedFixtures = new ArrayList<>();

    @BeforeAll
    void verificarCompose() throws InterruptedException {
        for (int port : new int[]{AUTH, USERS, ORDERS, DELIVERY, TRACKING}) {
            assertEquals("UP", http.get(port, "/actuator/health", null).path("status").asText(),
                    "O serviço na porta " + port + " deve estar saudável antes dos testes.");
        }
        queue.messages();
        adminToken = login(requiredEnv("LOGITRACK_ADMIN_EMAIL"), requiredEnv("LOGITRACK_ADMIN_PASSWORD"));
        assertEquals("ADMIN", http.get(USERS, "/users/me", adminToken).path("role").asText());
    }

    @AfterEach
    void restaurarRolesDasContasDeTeste() {
        var fixtures = List.copyOf(promotedFixtures);
        promotedFixtures.clear();
        if (!fixtures.isEmpty()) {
            assertAll(fixtures.stream().<Executable>map(id -> () -> changeRole(id, "CLIENTE")));
        }
    }

    @Test
    void autenticaClienteValidoERejeitaSenhaErrada() throws InterruptedException {
        var customer = registerCustomer("login");
        assertEquals(customer.id(), http.get(USERS, "/users/me", customer.token()).path("id").asText());

        var invalidLogin = http.send(AUTH, "POST", "/auth/login", null,
                Map.of("email", customer.email(), "password", randomPassword()));
        http.expectStatus(401, invalidLogin);
    }

    @Test
    void rejeitaRotasProtegidasSemJwtOuComJwtInvalido() throws InterruptedException {
        var protectedRoutes = Map.of(USERS, "/users/me", ORDERS, "/orders", DELIVERY, "/deliveries",
                TRACKING, "/tracking/" + UUID.randomUUID());
        for (var route : protectedRoutes.entrySet()) {
            http.expectStatus(401, http.send(route.getKey(), "GET", route.getValue(), null, null));
            http.expectStatus(401, http.send(route.getKey(), "GET", route.getValue(), "jwt-invalido", null));
        }
    }

    @Test
    void clienteNaoPodeAdministrarUsuarios() throws InterruptedException {
        var customer = registerCustomer("rbac");
        String account = "/users/" + customer.id();
        http.expectStatus(403, http.send(USERS, "GET", "/users", customer.token(), null));
        http.expectStatus(403, http.send(USERS, "GET", account, customer.token(), null));
        http.expectStatus(403, http.send(USERS, "PATCH", account + "/role",
                customer.token(), Map.of("role", "ADMIN")));
        http.expectStatus(403, http.send(USERS, "DELETE", account, customer.token(), null));
        assertEquals("CLIENTE", http.get(USERS, account, adminToken).path("role").asText());
    }

    @Test
    void atribuiEntregaAcompanhaPedidoEPublicaNotificacao() throws InterruptedException {
        var owner = registerCustomer("proprietario");
        var otherCustomer = registerCustomer("outro-cliente");
        var courier = registerCustomer("entregador");
        promote(courier);

        String orderId = createOrder(owner);
        String orderPath = "/orders/" + orderId;
        String deliveryPath = "/deliveries/" + orderId;
        String trackingPath = "/tracking/" + orderId;
        http.expectStatus(403, http.send(ORDERS, "GET", orderPath, otherCustomer.token(), null));
        http.expectStatus(403, http.send(ORDERS, "DELETE", orderPath, otherCustomer.token(), null));
        http.expectStatus(403, http.send(ORDERS, "PATCH", orderPath + "/status",
                owner.token(), Map.of("status", "COLETADO")));

        var assignedOrder = await("atribuição no Order para " + orderId, () -> {
            var order = http.get(ORDERS, orderPath, owner.token());
            return order.path("delivererId").isTextual() ? order : null;
        });
        String delivererId = uuidField(assignedOrder, "delivererId");
        assertEquals("CRIADO", assignedOrder.path("status").asText());

        var delivery = await("confirmação ATRIBUIDA no Delivery para " + orderId,
                () -> deliveryWithStatus(deliveryPath, owner.token(), "ATRIBUIDA"));
        assertEquals(orderId, delivery.path("orderId").asText());
        assertEquals(owner.id(), delivery.path("clientId").asText());
        assertEquals(delivererId, delivery.path("delivererId").asText());
        http.expectStatus(403, http.send(DELIVERY, "GET", deliveryPath, otherCustomer.token(), null));

        String delivererToken = loginAssignedDeliverer(courier, delivererId);
        assertEquals(delivererId, http.get(DELIVERY, deliveryPath, delivererToken).path("delivererId").asText());
        http.expectStatus(409, http.send(ORDERS, "PATCH", orderPath + "/status",
                delivererToken, Map.of("status", "ENTREGUE")));
        assertEquals("CRIADO", http.get(ORDERS, orderPath, owner.token()).path("status").asText());

        var notification = await("notificação SQS para " + orderId, () -> queue.notificationFor(orderId));
        assertEquals("delivery-assigned", notification.path("eventType").asText());
        assertEquals(delivererId, notification.path("delivererId").asText());
        uuidField(notification, "eventId");
        assertFalse(notification.path("message").asText().isBlank(), "Notificação sem mensagem.");
        Instant.parse(notification.path("occurredAt").asText());

        for (String status : new String[]{"COLETADO", "EM_ROTA", "ENTREGUE"}) {
            var updated = http.expectJson(200, http.send(ORDERS, "PATCH", orderPath + "/status",
                    delivererToken, Map.of("status", status)));
            assertEquals(status, updated.path("status").asText());
        }
        http.expectStatus(409, http.send(ORDERS, "DELETE", orderPath, owner.token(), null));
        await("conclusão no Delivery para " + orderId,
                () -> deliveryWithStatus(deliveryPath, owner.token(), "CONCLUIDA"));

        Map<Event, String> expected = new LinkedHashMap<>();
        expected.put(new Event("order-created", "CRIADO"), null);
        expected.put(new Event("order-assigned", "CRIADO"), delivererId);
        expected.put(new Event("order-status-changed", "COLETADO"), delivererId);
        expected.put(new Event("order-status-changed", "EM_ROTA"), delivererId);
        expected.put(new Event("order-status-changed", "ENTREGUE"), delivererId);
        var history = await("histórico completo no Tracking para " + orderId, () -> {
            var events = trackingHistory(trackingPath, owner.token());
            if (events == null) {
                return null;
            }
            var observed = new HashMap<Event, String>();
            for (var event : events) {
                observed.put(eventOf(event), event.path("delivererId").asText(null));
            }
            return observed.equals(expected) ? events : null;
        });
        assertEquals(expected.size(), history.size());
        Instant previous = Instant.MIN;
        for (var event : history) {
            assertEquals(orderId, event.path("orderId").asText());
            assertEquals(owner.id(), event.path("clientId").asText());
            uuidField(event, "eventId");
            Instant occurredAt = Instant.parse(event.path("occurredAt").asText());
            assertFalse(occurredAt.isBefore(previous), "O histórico deve estar em ordem cronológica.");
            previous = occurredAt;
        }
        assertTrue(history.equals(http.get(TRACKING, trackingPath, delivererToken)),
                "O entregador confirmado deve ver o mesmo histórico que o proprietário.");
        http.expectStatus(403, http.send(TRACKING, "GET", trackingPath, otherCustomer.token(), null));
        promote(otherCustomer);
        String unrelatedDelivererToken = login(otherCustomer.email(), otherCustomer.password());
        http.expectStatus(403, http.send(TRACKING, "GET", trackingPath, unrelatedDelivererToken, null));
    }

    @Test
    void cancelaPedidoAntesDaColetaERegistraEvento() throws InterruptedException {
        var owner = registerCustomer("cancelamento");
        String orderId = createOrder(owner);
        String path = "/orders/" + orderId;
        http.expectStatus(204, http.send(ORDERS, "DELETE", path, owner.token(), null));
        assertEquals("CANCELADO", http.get(ORDERS, path, owner.token()).path("status").asText());
        await("cancelamento no Delivery para " + orderId,
                () -> deliveryWithStatus("/deliveries/" + orderId, owner.token(), "CANCELADA"));
        await("evento de cancelamento no Tracking para " + orderId, () -> {
            var events = trackingHistory("/tracking/" + orderId, owner.token());
            if (events != null) {
                for (var event : events) {
                    if (eventOf(event).equals(new Event("order-cancelled", "CANCELADO"))) {
                        assertEquals(orderId, event.path("orderId").asText());
                        assertEquals(owner.id(), event.path("clientId").asText());
                        return event;
                    }
                }
            }
            return null;
        });
    }

    private void promote(Account account) throws InterruptedException {
        promotedFixtures.add(account.id());
        changeRole(account.id(), "ENTREGADOR");
    }

    private void changeRole(String id, String role) throws InterruptedException {
        var updated = http.expectJson(200, http.send(USERS, "PATCH", "/users/" + id + "/role",
                adminToken, Map.of("role", role)));
        assertEquals(role, updated.path("role").asText());
    }

    private Account registerCustomer(String purpose) throws InterruptedException {
        String email = "logitrack-it-" + purpose + "-" + UUID.randomUUID() + "@logitrack.test";
        String password = randomPassword();
        var user = http.expectJson(201, http.send(USERS, "POST", "/users/register", null,
                Map.of("name", "LogiTrack IT " + purpose, "email", email, "password", password)));
        assertEquals("CLIENTE", user.path("role").asText());
        assertTrue(user.path("active").asBoolean());
        String id = uuidField(user, "id");
        return new Account(id, email, password, login(email, password));
    }

    private String login(String email, String password) throws InterruptedException {
        var access = http.expectJson(200, http.send(AUTH, "POST", "/auth/login", null,
                Map.of("email", email, "password", password)));
        assertTrue("Bearer".equals(access.path("tokenType").asText()), "Tipo do token de acesso inválido.");
        assertTrue(access.path("expiresIn").asLong() > 0, "Token sem validade positiva.");
        String token = access.path("accessToken").asText();
        assertFalse(token.isBlank(), "Token ausente na resposta de login.");
        return token;
    }

    private String loginAssignedDeliverer(Account fixture, String delivererId) throws InterruptedException {
        String token = fixture.id().equals(delivererId) ? login(fixture.email(), fixture.password())
                : login(requiredEnv("LOGITRACK_IT_DELIVERER_EMAIL"), requiredEnv("LOGITRACK_IT_DELIVERER_PASSWORD"));
        var profile = http.get(USERS, "/users/me", token);
        assertEquals(delivererId, profile.path("id").asText(), "A conta deve ser a do entregador atribuído.");
        assertEquals("ENTREGADOR", profile.path("role").asText());
        return token;
    }

    private String createOrder(Account owner) throws InterruptedException {
        var order = http.expectJson(201, http.send(ORDERS, "POST", "/orders", owner.token(), Map.of(
                "description", "LogiTrack IT " + UUID.randomUUID(),
                "pickupAddress", "Rua de Teste, 21",
                "deliveryAddress", "Avenida de Teste, 42")));
        assertEquals("CRIADO", order.path("status").asText());
        assertTrue(order.path("delivererId").isNull());
        assertEquals(owner.id(), order.path("clientId").asText());
        return uuidField(order, "id");
    }

    private JsonNode deliveryWithStatus(String path, String token, String status) throws InterruptedException {
        var response = http.send(DELIVERY, "GET", path, token, null);
        if (response.statusCode() == 404) {
            return null;
        }
        var delivery = http.expectJson(200, response);
        return status.equals(delivery.path("status").asText()) ? delivery : null;
    }

    private JsonNode trackingHistory(String path, String token) throws InterruptedException {
        var response = http.send(TRACKING, "GET", path, token, null);
        if (response.statusCode() == 404) {
            return null;
        }
        var history = http.expectJson(200, response);
        assertTrue(history.isArray(), "O Tracking deve retornar uma lista de eventos.");
        return history;
    }

    private static Event eventOf(JsonNode event) {
        return new Event(event.path("eventType").asText(), event.path("status").asText());
    }

    private static String uuidField(JsonNode node, String field) {
        try {
            return UUID.fromString(node.path(field).asText()).toString();
        } catch (IllegalArgumentException exception) {
            throw new AssertionError("Campo " + field + " ausente ou inválido.");
        }
    }

    private static String requiredEnv(String variable) {
        String value = System.getenv(variable);
        assertNotNull(value, "Defina a variável " + variable + " para os testes de integração.");
        assertFalse(value.isBlank(), "Preencha a variável " + variable + ".");
        return value;
    }

    private static String randomPassword() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    private static <T> T await(String description, Probe<T> probe) throws InterruptedException {
        long deadline = System.nanoTime() + POLL_TIMEOUT.toNanos();
        do {
            T result = probe.check();
            if (result != null) {
                return result;
            }
            Thread.sleep(Duration.ofMillis(500));
        } while (System.nanoTime() < deadline);
        throw new AssertionError("Tempo esgotado aguardando " + description + ".");
    }

    @FunctionalInterface
    private interface Probe<T> {
        T check() throws InterruptedException;
    }

    private record Event(String type, String status) {}

    private record Account(String id, String email, String password, String token) {
        @Override
        public String toString() {
            return "Account[id=" + id + "]";
        }
    }
}
