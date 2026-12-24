package com.logitrack.servico_entregas.controller;

import com.logitrack.servico_entregas.dto.EntregaResponse;
import com.logitrack.servico_entregas.service.EntregaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/deliveries")
@SecurityRequirement(name = "bearerJwt")
public class EntregaController {
    private final EntregaService entregas;

    public EntregaController(EntregaService entregas) {
        this.entregas = entregas;
    }

    @GetMapping
    @Operation(summary = "Listar as entregas visíveis ao usuário")
    @ApiResponse(responseCode = "401", description = "Autenticação inválida ou ausente")
    @ApiResponse(responseCode = "403", description = "Acesso não autorizado")
    public List<EntregaResponse> listar(Authentication autenticacao) {
        return entregas.listar(autenticacao);
    }

    @GetMapping("/{orderId}")
    @Operation(summary = "Consultar uma entrega pelo identificador do pedido")
    @ApiResponse(responseCode = "400", description = "Identificador do pedido inválido")
    @ApiResponse(responseCode = "401", description = "Autenticação inválida ou ausente")
    @ApiResponse(responseCode = "403", description = "Acesso não autorizado")
    @ApiResponse(responseCode = "404", description = "Entrega não encontrada")
    public EntregaResponse consultar(@PathVariable UUID orderId, Authentication autenticacao) {
        return entregas.consultar(orderId, autenticacao);
    }
}
