package com.logitrack.servico_entregas.dto;

import java.time.Instant;
import java.util.UUID;

public record NotificacaoEntregaRequest(UUID eventId, String eventType, UUID orderId,
                                       UUID delivererId, String message, Instant occurredAt) {}
