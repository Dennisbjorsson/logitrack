package com.logitrack.servico_autenticacao.client;

import com.logitrack.servico_autenticacao.dto.LoginRequest;
import com.logitrack.servico_autenticacao.dto.UsuarioResponse;
import com.logitrack.servico_autenticacao.exception.CredenciaisInvalidasException;
import com.logitrack.servico_autenticacao.exception.ServicoUsuarioIndisponivelException;

import java.net.SocketTimeoutException;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class UsuarioClientTest {

    private static final String URL = "http://user-service:8082/internal/users/authenticate";
    private static final LoginRequest LOGIN = new LoginRequest("usuario@example.com", "senha-de-teste");

    private MockRestServiceServer servidor;
    private UsuarioClient cliente;

    @BeforeEach
    void preparar() {
        RestClient.Builder builder = RestClient.builder();
        servidor = MockRestServiceServer.bindTo(builder).build();
        cliente = new UsuarioClient(builder.baseUrl("http://user-service:8082").build(), "token-de-teste");
    }

    @Test
    void enviaContratoDeAutenticacaoELeResposta() {
        UUID id = UUID.randomUUID();
        servidor.expect(requestTo(URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Internal-Token", "token-de-teste"))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(content().json("""
                        {"email":"usuario@example.com","password":"senha-de-teste"}
                        """))
                .andRespond(withSuccess("""
                        {"id":"%s","email":"usuario@example.com","role":"CLIENTE"}
                        """.formatted(id), MediaType.APPLICATION_JSON));

        assertEquals(new UsuarioResponse(id, LOGIN.email(), UsuarioResponse.Perfil.CLIENTE),
                cliente.autenticar(LOGIN));
        servidor.verify();
    }

    @Test
    void traduz401DoServicoDeUsuarios() {
        servidor.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThrows(CredenciaisInvalidasException.class, () -> cliente.autenticar(LOGIN));
        servidor.verify();
    }

    @ParameterizedTest
    @EnumSource(value = HttpStatus.class, names = {"FORBIDDEN", "INTERNAL_SERVER_ERROR", "SERVICE_UNAVAILABLE"})
    void traduzFalhasDoServicoDeUsuarios(HttpStatus status) {
        servidor.expect(requestTo(URL)).andRespond(withStatus(status));

        assertThrows(ServicoUsuarioIndisponivelException.class, () -> cliente.autenticar(LOGIN));
        servidor.verify();
    }

    @Test
    void traduzTempoLimiteExcedido() {
        servidor.expect(requestTo(URL)).andRespond(withException(new SocketTimeoutException()));

        assertThrows(ServicoUsuarioIndisponivelException.class, () -> cliente.autenticar(LOGIN));
        servidor.verify();
    }

    @Test
    void rejeitaRespostaIncompleta() {
        servidor.expect(requestTo(URL)).andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        assertThrows(ServicoUsuarioIndisponivelException.class, () -> cliente.autenticar(LOGIN));
        servidor.verify();
    }
}
