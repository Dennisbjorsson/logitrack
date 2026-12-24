package com.logitrack.servico_autenticacao.client;

import com.logitrack.servico_autenticacao.dto.LoginRequest;
import com.logitrack.servico_autenticacao.dto.UsuarioResponse;
import com.logitrack.servico_autenticacao.exception.CredenciaisInvalidasException;
import com.logitrack.servico_autenticacao.exception.ServicoUsuarioIndisponivelException;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

public class UsuarioClient {

    private final RestClient client;
    private final String tokenInterno;

    public UsuarioClient(RestClient client, String tokenInterno) {
        this.client = client;
        this.tokenInterno = tokenInterno;
    }

    public UsuarioResponse autenticar(LoginRequest request) {
        if (tokenInterno.isBlank()) {
            throw new ServicoUsuarioIndisponivelException();
        }

        try {
            UsuarioResponse usuario = client.post()
                    .uri("/internal/users/authenticate")
                    .header("X-Internal-Token", tokenInterno)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .onStatus(status -> status.value() == HttpStatus.UNAUTHORIZED.value(),
                            (requisicao, resposta) -> { throw new CredenciaisInvalidasException(); })
                    .onStatus(status -> !status.is2xxSuccessful(),
                            (requisicao, resposta) -> { throw new ServicoUsuarioIndisponivelException(); })
                    .body(UsuarioResponse.class);

            if (usuario == null || usuario.id() == null || usuario.role() == null
                    || usuario.email() == null || usuario.email().isBlank()) {
                throw new ServicoUsuarioIndisponivelException();
            }
            return usuario;
        } catch (RestClientException exception) {
            throw new ServicoUsuarioIndisponivelException();
        }
    }
}
