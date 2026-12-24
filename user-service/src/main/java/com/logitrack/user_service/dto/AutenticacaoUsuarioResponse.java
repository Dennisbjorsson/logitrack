package com.logitrack.user_service.dto;

import com.logitrack.user_service.entity.Role;

import java.util.UUID;

public record AutenticacaoUsuarioResponse(UUID id, String email, Role role) {
}
