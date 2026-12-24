package com.logitrack.servico_pedidos.controller;

import com.logitrack.servico_pedidos.dto.AtualizarStatusPedidoRequest;
import com.logitrack.servico_pedidos.dto.CriarPedidoRequest;
import com.logitrack.servico_pedidos.dto.PedidoResponse;
import com.logitrack.servico_pedidos.service.PedidoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/orders")
@Tag(name = "Pedidos")
@SecurityRequirement(name = "bearerJwt")
@ApiResponse(responseCode = "401", description = "Autenticação ausente ou inválida", useReturnTypeSchema = false)
@ApiResponse(responseCode = "403", description = "Acesso não autorizado", useReturnTypeSchema = false)
public class PedidoController {
    private final PedidoService pedidos;

    public PedidoController(PedidoService pedidos) {
        this.pedidos = pedidos;
    }

    @PostMapping
    @Operation(summary = "Cria um pedido para o cliente autenticado")
    @ApiResponse(responseCode = "201", description = "Pedido criado", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Dados inválidos")
    public ResponseEntity<PedidoResponse> criar(@Valid @RequestBody CriarPedidoRequest request,
                                               JwtAuthenticationToken usuario) {
        PedidoResponse pedido = pedidos.criar(request, usuario);
        return ResponseEntity.created(URI.create("/orders/" + pedido.id())).body(pedido);
    }

    @GetMapping
    @Operation(summary = "Lista os pedidos acessíveis ao usuário autenticado")
    @ApiResponse(responseCode = "200", description = "Pedidos acessíveis", useReturnTypeSchema = true)
    public List<PedidoResponse> listar(JwtAuthenticationToken usuario) {
        return pedidos.listar(usuario);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulta um pedido por identificador")
    @ApiResponse(responseCode = "200", description = "Pedido encontrado", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Pedido inexistente")
    public PedidoResponse consultar(@PathVariable UUID id, JwtAuthenticationToken usuario) {
        return pedidos.consultar(id, usuario);
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Atualiza o status do pedido", description = "Disponível para administrador e entregador atribuído. Apenas o administrador pode solicitar CANCELADO neste endpoint.")
    @ApiResponse(responseCode = "200", description = "Status atualizado", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Dados inválidos")
    @ApiResponse(responseCode = "404", description = "Pedido inexistente")
    @ApiResponse(responseCode = "409", description = "Transição inválida ou alteração concorrente")
    public PedidoResponse atualizarStatus(@PathVariable UUID id,
                                          @Valid @RequestBody AtualizarStatusPedidoRequest request,
                                          JwtAuthenticationToken usuario) {
        return pedidos.atualizarStatus(id, request.status(), usuario);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Cancela um pedido em CRIADO", description = "Disponível para administrador ou cliente proprietário.")
    @ApiResponse(responseCode = "204", description = "Pedido cancelado")
    @ApiResponse(responseCode = "404", description = "Pedido inexistente")
    @ApiResponse(responseCode = "409", description = "Cancelamento incompatível com o status atual")
    public ResponseEntity<Void> cancelar(@PathVariable UUID id, JwtAuthenticationToken usuario) {
        pedidos.cancelar(id, usuario);
        return ResponseEntity.noContent().build();
    }
}
