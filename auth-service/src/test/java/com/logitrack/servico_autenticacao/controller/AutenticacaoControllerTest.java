package com.logitrack.servico_autenticacao.controller;

import com.logitrack.servico_autenticacao.client.UsuarioClient;
import com.logitrack.servico_autenticacao.dto.LoginRequest;
import com.logitrack.servico_autenticacao.dto.LoginResponse;
import com.logitrack.servico_autenticacao.dto.UsuarioResponse;
import com.logitrack.servico_autenticacao.exception.AutenticacaoExceptionHandler;
import com.logitrack.servico_autenticacao.exception.CredenciaisInvalidasException;
import com.logitrack.servico_autenticacao.exception.ServicoUsuarioIndisponivelException;
import com.logitrack.servico_autenticacao.service.AutenticacaoService;
import com.logitrack.servico_autenticacao.service.TokenService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AutenticacaoControllerTest {

    private static final LoginRequest LOGIN = new LoginRequest("usuario@example.com", "senha-de-teste");
    private static final String JSON_LOGIN = """
            {"email":"usuario@example.com","password":"senha-de-teste"}
            """;

    private final UsuarioClient cliente = mock(UsuarioClient.class);
    private final TokenService tokens = mock(TokenService.class);
    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        AutenticacaoService service = new AutenticacaoService(cliente, tokens);
        mvc = MockMvcBuilders.standaloneSetup(new AutenticacaoController(service))
                .setControllerAdvice(new AutenticacaoExceptionHandler())
                .build();
    }

    @Test
    void retornaTokenSemPermitirCache() throws Exception {
        UsuarioResponse usuario = new UsuarioResponse(UUID.randomUUID(), LOGIN.email(), UsuarioResponse.Perfil.CLIENTE);
        when(cliente.autenticar(LOGIN)).thenReturn(usuario);
        when(tokens.gerar(usuario)).thenReturn(new LoginResponse("token-de-teste", "Bearer", 900));

        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(JSON_LOGIN))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.accessToken").value("token-de-teste"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900));
    }

    @Test
    void retorna400QuandoCamposSaoInvalidos() throws Exception {
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"invalido","password":""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.length()").value(2));
        verifyNoInteractions(cliente, tokens);
    }

    @Test
    void retorna400QuandoJsonEstaMalformado() throws Exception {
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(cliente, tokens);
    }

    @Test
    void retorna400QuandoCorpoNaoEJson() throws Exception {
        mvc.perform(post("/auth/login").contentType(MediaType.TEXT_PLAIN).content("texto"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(cliente, tokens);
    }

    @Test
    void retorna401QuandoCredenciaisSaoInvalidas() throws Exception {
        when(cliente.autenticar(LOGIN)).thenThrow(new CredenciaisInvalidasException());

        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(JSON_LOGIN))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Credenciais inválidas."));
        verifyNoInteractions(tokens);
    }

    @Test
    void retorna503QuandoServicoDeUsuariosEstaIndisponivel() throws Exception {
        when(cliente.autenticar(LOGIN)).thenThrow(new ServicoUsuarioIndisponivelException());

        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(JSON_LOGIN))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value("Serviço de usuários indisponível."));
        verifyNoInteractions(tokens);
    }
}
