package com.logitrack.servico_pedidos.event;

import java.time.Instant;
import java.util.UUID;

public record EntregaAtribuidaEvent(UUID eventId, String eventType, UUID orderId,
                                   UUID delivererId, Instant occurredAt) {
    public boolean valido() {
        return eventId != null && "delivery-assigned".equals(eventType)
            && orderId != null && delivererId != null && occurredAt != null;
    }
}
