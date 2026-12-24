package com.logitrack.servico_rastreamento.controller;

import java.util.List;
import java.util.UUID;

import com.logitrack.servico_rastreamento.dto.EventoRastreamentoResponse;
import com.logitrack.servico_rastreamento.service.RastreamentoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class RastreamentoController {
    private final RastreamentoService service;

    public RastreamentoController(RastreamentoService service) {
        this.service = service;
    }

    @GetMapping("/tracking/{orderId}")
    @Operation(summary = "Consultar o histórico de rastreamento", security = @SecurityRequirement(name = "bearerJwt"))
    @ApiResponse(responseCode = "200", description = "Histórico em ordem cronológica",
            content = @Content(mediaType = "application/json",
                    array = @ArraySchema(schema = @Schema(implementation = EventoRastreamentoResponse.class)),
                    examples = @ExampleObject(value = """
                            [
                              {
                                "eventId": "00000000-0000-0000-0000-000000000001",
                                "orderId": "00000000-0000-0000-0000-000000000010",
                                "clientId": "00000000-0000-0000-0000-000000000020",
                                "delivererId": null,
                                "eventType": "order-created",
                                "status": "CRIADO",
                                "occurredAt": "2026-12-23T15:30:00Z"
                              },
                              {
                                "eventId": "00000000-0000-0000-0000-000000000002",
                                "orderId": "00000000-0000-0000-0000-000000000010",
                                "clientId": "00000000-0000-0000-0000-000000000020",
                                "delivererId": "00000000-0000-0000-0000-000000000030",
                                "eventType": "order-assigned",
                                "status": "CRIADO",
                                "occurredAt": "2026-12-23T15:30:02Z"
                              }
                            ]
                            """)))
    @ApiResponse(responseCode = "400", description = "Identificador do pedido inválido", content = @Content)
    @ApiResponse(responseCode = "401", description = "Token ausente ou inválido", content = @Content)
    @ApiResponse(responseCode = "403", description = "Acesso ao histórico negado", content = @Content)
    @ApiResponse(responseCode = "404", description = "Evento de criação não encontrado", content = @Content)
    @ApiResponse(responseCode = "409", description = "Proprietário do pedido inconsistente", content = @Content)
    public List<EventoRastreamentoResponse> consultar(@PathVariable("orderId") String orderId) {
        UUID pedidoId = UUID.fromString(orderId);
        if (!pedidoId.toString().equalsIgnoreCase(orderId)) {
            throw new IllegalArgumentException("O identificador do pedido deve ser um UUID válido.");
        }
        return service.consultarHistorico(pedidoId);
    }
}
