package com.logitrack.servico_autenticacao.config;

import com.logitrack.servico_autenticacao.client.UsuarioClient;

import java.net.http.HttpClient;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration(proxyBeanMethods = false)
class UsuarioClientConfig {

    @Bean
    UsuarioClient usuarioClient(
            @Value("${logitrack.user-service.url}") String url,
            @Value("${logitrack.auth.internal-token}") String tokenInterno) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(5));
        RestClient client = RestClient.builder().baseUrl(url).requestFactory(requestFactory).build();
        return new UsuarioClient(client, tokenInterno);
    }
}
