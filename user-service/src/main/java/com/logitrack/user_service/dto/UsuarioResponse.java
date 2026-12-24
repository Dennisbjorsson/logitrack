package com.logitrack.user_service.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.logitrack.user_service.entity.Role;

import java.util.UUID;

public record UsuarioResponse(
        UUID id,
        @JsonProperty("name") String nome,
        String email,
        Role role,
        @JsonProperty("active") boolean ativo
) {
}
