package com.logitrack.user_service.dto;

import com.logitrack.user_service.entity.Role;
import jakarta.validation.constraints.NotNull;

public record AlteracaoRoleRequest(@NotNull(message = "Informe a função do usuário") Role role) {
}
