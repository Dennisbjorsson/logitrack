package com.logitrack.servico_autenticacao.dto;

import java.util.UUID;

public record UsuarioResponse(UUID id, String email, Perfil role) {

    public enum Perfil {
        ADMIN, CLIENTE, ENTREGADOR
    }
}
