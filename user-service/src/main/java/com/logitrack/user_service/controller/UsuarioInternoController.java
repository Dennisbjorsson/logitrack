package com.logitrack.user_service.controller;

import com.logitrack.user_service.dto.AutenticacaoUsuarioRequest;
import com.logitrack.user_service.dto.AutenticacaoUsuarioResponse;
import com.logitrack.user_service.dto.UsuarioResponse;
import com.logitrack.user_service.service.UsuarioService;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Hidden
@RestController
@RequestMapping("/internal/users")
public class UsuarioInternoController {

    private final UsuarioService usuarioService;

    public UsuarioInternoController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    @PostMapping("/authenticate")
    public AutenticacaoUsuarioResponse autenticar(@Valid @RequestBody AutenticacaoUsuarioRequest dados) {
        return usuarioService.autenticar(dados);
    }

    @GetMapping("/deliverers")
    public List<UsuarioResponse> listarEntregadoresAtivos() {
        return usuarioService.listarEntregadoresAtivos();
    }
}
