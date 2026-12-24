package com.logitrack.servico_rastreamento.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

class SecurityConfigTest {
    private static final Instant AGORA = Instant.parse("2026-12-23T15:30:00Z");
    private static final String ISSUER = "http://auth-service:8081";
    private static final String AUDIENCE = "logitrack-api";

    private final SecurityConfig config = new SecurityConfig();

    @Test
    void aceitaClaimsObrigatoriasValidas() {
        assertFalse(config.validarClaims(token().build(), ISSUER, AUDIENCE, AGORA).hasErrors());
    }

    @Test
    void rejeitaExpiracaoSemToleranciaEValidadeFutura() {
        assertInvalido(token().expiresAt(AGORA));
        assertInvalido(token().expiresAt(AGORA.minusNanos(1)));
        assertInvalido(token().notBefore(AGORA.plusNanos(1)));
        assertInvalido(token().claims(claims -> claims.remove("exp")));
    }

    @Test
    void rejeitaEmissorAudienciaSubjectERolesInvalidos() {
        assertInvalido(token().issuer("http://outro-emissor"));
        assertInvalido(token().audience(List.of("outro-servico")));
        assertInvalido(token().subject("1-1-1-1-1"));
        assertInvalido(token().claim("roles", "ADMIN"));
        assertInvalido(token().claim("roles", List.of("ADMIN", 42)));
        assertInvalido(token().claims(claims -> claims.remove("roles")));
    }

    private void assertInvalido(Jwt.Builder token) {
        assertTrue(config.validarClaims(token.build(), ISSUER, AUDIENCE, AGORA).hasErrors());
    }

    private Jwt.Builder token() {
        return Jwt.withTokenValue("token-de-teste").header("alg", "RS256")
                .issuer(ISSUER).audience(List.of(AUDIENCE)).subject(UUID.randomUUID().toString())
                .claim("roles", List.of("ADMIN")).expiresAt(AGORA.plusSeconds(1));
    }
}
