package com.logitrack.servico_entregas.dto;

import com.logitrack.servico_entregas.entity.Entrega;
import com.logitrack.servico_entregas.entity.StatusEntrega;
import java.time.Instant;
import java.util.UUID;

public record EntregaResponse(UUID id, UUID orderId, UUID clientId, UUID delivererId,
                              StatusEntrega status, Instant createdAt, Instant updatedAt) {
    public static EntregaResponse de(Entrega entrega) {
        return new EntregaResponse(entrega.getId(), entrega.getPedidoId(), entrega.getClienteId(),
                entrega.getEntregadorId(), entrega.getStatus(), entrega.getDataCriacao(),
                entrega.getDataAtualizacao());
    }
}
