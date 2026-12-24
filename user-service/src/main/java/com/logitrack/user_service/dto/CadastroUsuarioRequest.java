package com.logitrack.user_service.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.logitrack.user_service.entity.Usuario;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CadastroUsuarioRequest(
        @JsonProperty("name") @NotBlank(message = "Informe o nome")
        @Size(max = 120, message = "O nome deve ter no máximo {max} caracteres") String nome,
        @NotBlank(message = "Informe o e-mail") @Email(message = "Informe um e-mail válido")
        @Size(max = 254, message = "O e-mail deve ter no máximo {max} caracteres") String email,
        @JsonProperty("password") @NotBlank(message = "Informe a senha") String senha
) {

    public CadastroUsuarioRequest {
        if (nome != null) {
            nome = nome.strip();
        }
        email = Usuario.normalizarEmail(email);
    }

    @Override
    public String toString() {
        return "CadastroUsuarioRequest[senha=OCULTA]";
    }
}
