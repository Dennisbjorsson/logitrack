package com.logitrack.servico_autenticacao.service;

import com.logitrack.servico_autenticacao.dto.LoginResponse;
import com.logitrack.servico_autenticacao.dto.UsuarioResponse;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.nimbusds.jose.jwk.RSAKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

@Service
public class TokenService {

    private final JwtEncoder encoder;
    private final JwsHeader header;
    private final String issuer;
    private final String audience;
    private final long expiracaoSegundos;

    TokenService(JwtEncoder encoder, RSAKey chave,
            @Value("${logitrack.jwt.issuer}") String issuer,
            @Value("${logitrack.jwt.audience}") String audience,
            @Value("${logitrack.jwt.expiration-seconds}") long expiracaoSegundos) {
        if (issuer.isBlank() || audience.isBlank() || expiracaoSegundos <= 0) {
            throw new IllegalArgumentException("Configure o emissor, o público e uma expiração JWT positiva.");
        }
        this.encoder = encoder;
        this.header = JwsHeader.with(SignatureAlgorithm.RS256).keyId(chave.getKeyID()).build();
        this.issuer = issuer;
        this.audience = audience;
        this.expiracaoSegundos = expiracaoSegundos;
    }

    public LoginResponse gerar(UsuarioResponse usuario) {
        Instant emissao = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(usuario.id().toString())
                .issuer(issuer)
                .audience(List.of(audience))
                .claim("roles", List.of(usuario.role().name()))
                .issuedAt(emissao)
                .expiresAt(emissao.plusSeconds(expiracaoSegundos))
                .id(UUID.randomUUID().toString())
                .build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new LoginResponse(token, "Bearer", expiracaoSegundos);
    }
}
