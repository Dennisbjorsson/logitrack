package com.logitrack.servico_pedidos.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CriarPedidoRequest(
    @Schema(example = "Caixa de livros")
    @NotBlank(message = "Informe a descrição.")
    @Size(max = 1000, message = "A descrição deve ter até 1000 caracteres.")
    String description,

    @Schema(example = "Rua das Flores, 12, Curitiba")
    @NotBlank(message = "Informe o endereço de coleta.")
    @Size(max = 500, message = "O endereço de coleta deve ter até 500 caracteres.")
    String pickupAddress,

    @Schema(example = "Avenida Brasil, 80, Curitiba")
    @NotBlank(message = "Informe o endereço de entrega.")
    @Size(max = 500, message = "O endereço de entrega deve ter até 500 caracteres.")
    String deliveryAddress
) {}
