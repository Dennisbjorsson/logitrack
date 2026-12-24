package com.logitrack.servico_entregas.event;

import java.time.Instant;
import java.util.UUID;

public record PedidoEvent(UUID eventId, String eventType, UUID orderId, UUID clientId,
                          UUID delivererId, String status, Instant occurredAt) {
    public static final String CRIADO = "order-created";
    public static final String ATRIBUIDO = "order-assigned";
    public static final String CANCELADO = "order-cancelled";
    public static final String STATUS_ALTERADO = "order-status-changed";
}
