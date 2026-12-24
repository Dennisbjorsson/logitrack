package com.logitrack.servico_pedidos.event;

import com.logitrack.servico_pedidos.entity.StatusPedido;

import java.time.Instant;
import java.util.UUID;

public record PedidoEvent(UUID eventId, String eventType, UUID orderId, UUID clientId,
                          UUID delivererId, StatusPedido status, Instant occurredAt) {}
