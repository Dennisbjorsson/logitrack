package com.logitrack.user_service.dto;

import com.logitrack.user_service.entity.Usuario;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AutenticacaoUsuarioRequest(
        @NotBlank(message = "Informe o e-mail") @Email(message = "Informe um e-mail válido")
        @Size(max = 254, message = "O e-mail deve ter no máximo {max} caracteres") String email,
        @JsonProperty("password") @NotBlank(message = "Informe a senha") String senha
) {

    public AutenticacaoUsuarioRequest {
        email = Usuario.normalizarEmail(email);
    }

    @Override
    public String toString() {
        return "AutenticacaoUsuarioRequest[senha=OCULTA]";
    }
}
