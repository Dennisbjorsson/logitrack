package com.logitrack.servico_pedidos.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SegurancaConfigTest {
    private static final Instant AGORA = Instant.parse("2026-12-23T15:00:00Z");
    private static final String ISSUER = "http://auth-service:8081";
    private static final String AUDIENCE = "logitrack-api";

    private final SegurancaConfig config = new SegurancaConfig();
    private final String sujeito = UUID.randomUUID().toString();

    @Test
    void validaClaimsEConverteSomenteRolesReconhecidas() {
        Jwt jwt = token().claim("roles", List.of("CLIENTE", "ADMIN", "ENTREGADOR", "OUTRA", "CLIENTE")).build();
        assertFalse(invalido(jwt));
        assertEquals(Set.of("ROLE_CLIENTE", "ROLE_ADMIN", "ROLE_ENTREGADOR"),
            config.jwtAuthenticationConverter().convert(jwt).getAuthorities().stream()
                .map(GrantedAuthority::getAuthority).filter(role -> role.startsWith("ROLE_")).collect(Collectors.toSet()));
    }

    @Test
    void recusaExpiracaoNoInstanteAtualOuAnterior() {
        assertTrue(invalido(token().expiresAt(AGORA).build()));
        assertTrue(invalido(token().expiresAt(AGORA.minusNanos(1)).build()));
        assertFalse(invalido(token().expiresAt(AGORA.plusNanos(1)).build()));
    }

    @Test
    void recusaExpiracaoAusenteETokenAindaNaoValido() {
        assertTrue(invalido(token().claims(claims -> claims.remove("exp")).build()));
        assertTrue(invalido(token().notBefore(AGORA.plusNanos(1)).build()));
    }

    @Test
    void recusaIssuerAudienceSubjectERolesInvalidos() {
        assertTrue(invalido(token().issuer("http://outro").build()));
        assertTrue(invalido(token().audience(List.of("outro")).build()));
        assertTrue(invalido(token().subject("1-1-1-1-1").build()));
        assertTrue(invalido(token().claim("roles", "ADMIN").build()));
        assertTrue(invalido(token().claim("roles", List.of(123)).build()));
        assertTrue(invalido(token().claims(claims -> claims.remove("roles")).build()));
    }

    private boolean invalido(Jwt jwt) {
        return SegurancaConfig.validador(ISSUER, AUDIENCE, Clock.fixed(AGORA, ZoneOffset.UTC))
            .validate(jwt).hasErrors();
    }

    private Jwt.Builder token() {
        return Jwt.withTokenValue("token-de-teste").header("alg", "RS256").issuer(ISSUER)
            .audience(List.of(AUDIENCE)).subject(sujeito).issuedAt(AGORA.minusSeconds(60))
            .expiresAt(AGORA.plusSeconds(60)).claim("roles", List.of("CLIENTE"));
    }
}
