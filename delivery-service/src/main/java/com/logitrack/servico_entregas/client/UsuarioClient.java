package com.logitrack.servico_entregas.client;

import com.logitrack.servico_entregas.dto.EntregadorResponse;
import com.logitrack.servico_entregas.exception.UsuarioServiceIndisponivelException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;

@Component
public class UsuarioClient {
    private final RestClient cliente;
    private final String token;

    public UsuarioClient(@Value("${logitrack.user-service.url}") String url,
                         @Value("${logitrack.user-service.token}") String token) {
        var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
        var factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.cliente = RestClient.builder().baseUrl(url).requestFactory(factory).build();
        this.token = token;
    }

    public List<EntregadorResponse> consultarEntregadores() {
        if (token.isBlank()) {
            throw new UsuarioServiceIndisponivelException();
        }
        try {
            var entregadores = cliente.get().uri("/internal/users/deliverers")
                    .header("X-Internal-Token", token)
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .onStatus(status -> !status.is2xxSuccessful(), (requisicao, resposta) -> {
                        throw new UsuarioServiceIndisponivelException();
                    })
                    .body(new ParameterizedTypeReference<List<EntregadorResponse>>() {});
            if (entregadores == null || entregadores.stream().anyMatch(
                    entregador -> entregador == null || entregador.id() == null)) {
                throw new UsuarioServiceIndisponivelException();
            }
            return entregadores;
        } catch (RestClientException ex) {
            throw new UsuarioServiceIndisponivelException();
        }
    }
}
