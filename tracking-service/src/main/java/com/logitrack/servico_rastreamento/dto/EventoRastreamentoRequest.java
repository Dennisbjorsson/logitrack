package com.logitrack.servico_rastreamento.dto;

import java.time.Instant;
import java.util.UUID;

import com.logitrack.servico_rastreamento.entity.StatusPedido;
import com.logitrack.servico_rastreamento.event.TipoEvento;

public record EventoRastreamentoRequest(UUID eventId, UUID orderId, UUID clientId, UUID delivererId,
                                        TipoEvento eventType, StatusPedido status, Instant occurredAt) {
}
