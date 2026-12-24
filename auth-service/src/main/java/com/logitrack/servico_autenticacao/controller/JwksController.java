package com.logitrack.servico_autenticacao.controller;

import java.util.Map;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class JwksController {

    private final JWKSet chavesPublicas;

    public JwksController(RSAKey chave) {
        this.chavesPublicas = new JWKSet(chave.toPublicJWK());
    }

    @GetMapping(path = "/.well-known/jwks.json", produces = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> publicar() {
        return chavesPublicas.toJSONObject();
    }
}
