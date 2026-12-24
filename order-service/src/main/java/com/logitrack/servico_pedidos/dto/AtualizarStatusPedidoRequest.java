package com.logitrack.servico_pedidos.dto;

import com.logitrack.servico_pedidos.entity.StatusPedido;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record AtualizarStatusPedidoRequest(
    @Schema(example = "COLETADO")
    @NotNull(message = "Informe o status do pedido.")
    StatusPedido status
) {}
