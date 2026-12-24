package com.logitrack.servico_rastreamento.dto;

import java.time.Instant;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.logitrack.servico_rastreamento.entity.EventoRastreamento;
import com.logitrack.servico_rastreamento.entity.StatusPedido;

@JsonInclude(JsonInclude.Include.ALWAYS)
public record EventoRastreamentoResponse(UUID eventId, UUID orderId, UUID clientId, UUID delivererId,
                                         String eventType, StatusPedido status, Instant occurredAt) {
    public static EventoRastreamentoResponse de(EventoRastreamento evento) {
        return new EventoRastreamentoResponse(evento.eventoId(), evento.pedidoId(), evento.clienteId(),
                evento.entregadorId(), evento.tipoEvento().topico(), evento.status(), evento.ocorrencia());
    }
}
