package com.logitrack.servico_pedidos.dto;

import com.logitrack.servico_pedidos.entity.Pedido;
import com.logitrack.servico_pedidos.entity.StatusPedido;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

public record PedidoResponse(
    @Schema(example = "d06a2849-1002-43ae-9ba1-d8deeb735614") UUID id,
    @Schema(example = "70bda137-6b9b-4ce3-9fbd-b4367ec5c6db") UUID clientId,
    @Schema(description = "Identificador do entregador, quando houver atribuição", nullable = true)
    UUID delivererId,
    @Schema(example = "Caixa de livros") String description,
    @Schema(example = "Rua das Flores, 12, Curitiba") String pickupAddress,
    @Schema(example = "Avenida Brasil, 80, Curitiba") String deliveryAddress,
    @Schema(example = "CRIADO") StatusPedido status,
    @Schema(example = "2026-12-23T15:00:00Z") Instant createdAt,
    @Schema(example = "2026-12-23T15:00:00Z") Instant updatedAt
) {
    public static PedidoResponse de(Pedido pedido) {
        return new PedidoResponse(pedido.getId(), pedido.getClienteId(), pedido.getEntregadorId(),
            pedido.getDescricao(), pedido.getEnderecoColeta(), pedido.getEnderecoEntrega(),
            pedido.getStatus(), pedido.getDataCriacao(), pedido.getDataAtualizacao());
    }
}
