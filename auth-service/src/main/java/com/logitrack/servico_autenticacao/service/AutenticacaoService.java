package com.logitrack.servico_autenticacao.service;

import com.logitrack.servico_autenticacao.client.UsuarioClient;
import com.logitrack.servico_autenticacao.dto.LoginRequest;
import com.logitrack.servico_autenticacao.dto.LoginResponse;

import org.springframework.stereotype.Service;

@Service
public class AutenticacaoService {

    private final UsuarioClient usuarioClient;
    private final TokenService tokenService;

    public AutenticacaoService(UsuarioClient usuarioClient, TokenService tokenService) {
        this.usuarioClient = usuarioClient;
        this.tokenService = tokenService;
    }

    public LoginResponse autenticar(LoginRequest request) {
        return tokenService.gerar(usuarioClient.autenticar(request));
    }
}
