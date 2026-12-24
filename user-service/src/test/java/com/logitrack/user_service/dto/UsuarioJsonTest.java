package com.logitrack.user_service.dto;

import com.logitrack.user_service.entity.Role;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UsuarioJsonTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Test
    void cadastroLeOsCamposDoContratoJson() {
        var dados = jsonMapper.readValue("""
                {"name":"Ana","email":"ana@example.com","password":"senha-teste"}
                """, CadastroUsuarioRequest.class);

        assertEquals("Ana", dados.nome());
        assertEquals("ana@example.com", dados.email());
        assertEquals("senha-teste", dados.senha());
    }

    @Test
    void alteracaoDeRoleLeOCampoDoContratoJson() {
        var dados = jsonMapper.readValue("""
                {"role":"ENTREGADOR"}
                """, AlteracaoRoleRequest.class);

        assertEquals(Role.ENTREGADOR, dados.role());
    }

    @Test
    void consultaSerializaApenasOsCamposDoContratoJson() {
        UUID id = UUID.fromString("a46ba23e-cf98-4190-99ff-1958337cd435");
        var resposta = new UsuarioResponse(id, "Ana", "ana@example.com", Role.CLIENTE, false);

        var esperado = jsonMapper.readTree("""
                {"id":"a46ba23e-cf98-4190-99ff-1958337cd435","name":"Ana",
                 "email":"ana@example.com","role":"CLIENTE","active":false}
                """);

        assertEquals(esperado, jsonMapper.readTree(jsonMapper.writeValueAsString(resposta)));
    }
}
