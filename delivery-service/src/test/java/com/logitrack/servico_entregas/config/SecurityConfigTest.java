package com.logitrack.servico_entregas.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import java.net.URI;
import java.time.*;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class SecurityConfigTest {
    private static final Instant AGORA = Instant.parse("2026-12-23T15:30:00Z");
    private static final String ISSUER = "http://auth-service:8081";
    private static final String AUDIENCE = "logitrack-api";
    private static final String SUBJECT = UUID.randomUUID().toString();

    @Test
    void validaIssuerAudienceSubjectEAusenciaDeToleranciaNaExpiracao() {
        var validador = SecurityConfig.validadorJwt(ISSUER, AUDIENCE, Clock.fixed(AGORA, ZoneOffset.UTC));
        assertFalse(validador.validate(jwt(ISSUER, AUDIENCE, SUBJECT, AGORA.plusSeconds(1))).hasErrors());
        assertTrue(validador.validate(jwt(ISSUER, AUDIENCE, SUBJECT, AGORA)).hasErrors());
        assertTrue(validador.validate(jwt(ISSUER, AUDIENCE, SUBJECT, null)).hasErrors());
        assertTrue(validador.validate(jwt(ISSUER, AUDIENCE, "1-1-1-1-1", AGORA.plusSeconds(1))).hasErrors());
        assertTrue(validador.validate(jwt(ISSUER, "outro", SUBJECT, AGORA.plusSeconds(1))).hasErrors());
        assertTrue(validador.validate(jwt("http://outro", AUDIENCE, SUBJECT, AGORA.plusSeconds(1))).hasErrors());
    }

    @Test
    void converteApenasOsPapeisReconhecidos() {
        var token = new SecurityConfig().conversorJwt().convert(jwt(ISSUER, AUDIENCE, SUBJECT, AGORA));
        var papeis = token.getAuthorities().stream().map(autoridade -> autoridade.getAuthority())
                .filter(autoridade -> autoridade.startsWith("ROLE_")).sorted().toList();
        assertEquals(List.of("ROLE_ADMIN", "ROLE_CLIENTE", "ROLE_ENTREGADOR"), papeis);
    }

    @Test
    void aceitaFilaLocalStackERejeitaEndpointsAwsOuOutraOrigem() {
        var local = URI.create("http://localstack:4566");
        assertDoesNotThrow(() -> IntegracaoConfig.validarSqsLocal(local,
                local.resolve("/000000000000/delivery-notifications")));
        var aws = URI.create("https://sqs.us-east-1.amazonaws.com");
        assertThrows(IllegalArgumentException.class, () -> IntegracaoConfig.validarSqsLocal(aws,
                aws.resolve("/000000000000/delivery-notifications")));
        assertThrows(IllegalArgumentException.class, () -> IntegracaoConfig.validarSqsLocal(local,
                aws.resolve("/000000000000/delivery-notifications")));
    }

    private Jwt jwt(String issuer, String audience, String subject, Instant expiracao) {
        var jwt = Jwt.withTokenValue("teste").header("alg", "RS256").issuer(issuer)
                .audience(List.of(audience)).subject(subject)
                .claim("roles", List.of("ADMIN", "CLIENTE", "ENTREGADOR", "DESCONHECIDO"));
        if (expiracao != null) {
            jwt.expiresAt(expiracao);
        }
        return jwt.build();
    }
}
