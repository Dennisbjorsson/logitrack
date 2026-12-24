package com.logitrack.servico_entregas.event;

import java.time.Instant;
import java.util.UUID;

public record EntregaAtribuidaEvent(UUID eventId, String eventType, UUID orderId,
                                    UUID delivererId, Instant occurredAt) {
    public static final String TIPO = "delivery-assigned";
}
