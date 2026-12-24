package com.logitrack.user_service.controller;

import com.logitrack.user_service.dto.AlteracaoRoleRequest;
import com.logitrack.user_service.dto.CadastroUsuarioRequest;
import com.logitrack.user_service.dto.UsuarioResponse;
import com.logitrack.user_service.service.UsuarioService;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/users")
public class UsuarioController {

    private final UsuarioService usuarioService;

    public UsuarioController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @ApiResponse(responseCode = "201", description = "Usuário cadastrado", useReturnTypeSchema = true)
    public UsuarioResponse cadastrar(@Valid @RequestBody CadastroUsuarioRequest dados) {
        return usuarioService.cadastrar(dados);
    }

    @GetMapping("/me")
    @SecurityRequirement(name = "bearerJwt")
    @ApiResponse(responseCode = "200", description = "Perfil do usuário autenticado", useReturnTypeSchema = true)
    public UsuarioResponse consultarUsuarioAutenticado(@AuthenticationPrincipal Jwt jwt) {
        return usuarioService.consultarUsuarioAtivo(UUID.fromString(jwt.getSubject()));
    }

    @GetMapping
    @SecurityRequirement(name = "bearerJwt")
    @ApiResponse(responseCode = "200", description = "Lista de usuários", useReturnTypeSchema = true)
    public List<UsuarioResponse> listar() {
        return usuarioService.listar();
    }

    @GetMapping("/{id}")
    @SecurityRequirement(name = "bearerJwt")
    @ApiResponse(responseCode = "200", description = "Usuário encontrado", useReturnTypeSchema = true)
    public UsuarioResponse consultarPorId(@PathVariable UUID id) {
        return usuarioService.consultarPorId(id);
    }

    @PatchMapping("/{id}/role")
    @SecurityRequirement(name = "bearerJwt")
    @ApiResponse(responseCode = "200", description = "Função do usuário atualizada", useReturnTypeSchema = true)
    public UsuarioResponse alterarRole(@PathVariable UUID id, @Valid @RequestBody AlteracaoRoleRequest dados) {
        return usuarioService.alterarRole(id, dados);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @ApiResponse(responseCode = "204", description = "Usuário desativado")
    @SecurityRequirement(name = "bearerJwt")
    public void desativar(@PathVariable UUID id) {
        usuarioService.desativar(id);
    }
}
