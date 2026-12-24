package com.logitrack.user_service.config;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.client.MockClientHttpResponse;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtConfigTest {

    private static final String EMISSOR = "https://auth.example.test";
    private static final String AUDIENCE = "logitrack-api";
    private static final String SUBJECT = "a46ba23e-cf98-4190-99ff-1958337cd435";

    @Test
    void aceitaClaimsValidasEConverteAsRoles() {
        Jwt jwt = token().claim("roles", List.of("ADMIN", "CLIENTE", "ENTREGADOR")).build();

        assertFalse(JwtConfig.validadorJwt(EMISSOR, AUDIENCE).validate(jwt).hasErrors());
        var autenticacao = new JwtConfig().conversorJwt().convert(jwt);
        assertEquals(List.of("ROLE_ADMIN", "ROLE_CLIENTE", "ROLE_ENTREGADOR"),
                autenticacao.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority)
                        .filter(autoridade -> autoridade.startsWith("ROLE_"))
                        .sorted()
                        .toList());
    }

    @Test
    void rejeitaIssuerAudienceOuSubjectInvalidos() {
        rejeitar(token().issuer("https://outro.example.test").build());
        rejeitar(token().audience(List.of("outra-api")).build());
        rejeitar(token().subject("1-1-1-1-1").build());
    }

    @Test
    void rejeitaExpiracaoAusenteOuNoPassadoETokenAindaNaoValido() {
        rejeitar(token().expiresAt(Instant.now().minusSeconds(1)).build());
        rejeitar(token().expiresAt(null).build());
        rejeitar(token().notBefore(Instant.now().plusSeconds(60)).build());
    }

    @Test
    void exigeListaComRolesConhecidas() {
        rejeitar(token().claim("roles", "ADMIN").build());
        rejeitar(token().claim("roles", List.of("ROLE_ADMIN")).build());
        rejeitar(token().claim("roles", List.of(1)).build());
    }

    @Test
    @SuppressWarnings("removal")
    void decoderVerificaAssinaturaJwkEExigeRs256() throws Exception {
        String jwkSetUri = EMISSOR + "/jwks";
        RSAKey chaveConfiavel = new RSAKeyGenerator(2048).keyID("chave-teste").generate();
        RSAKey outraChave = new RSAKeyGenerator(2048).keyID("chave-teste").generate();
        var rest = new RestTemplate();
        var servidor = MockRestServiceServer.bindTo(rest).build();
        servidor.expect(requisicao -> assertEquals(URI.create(jwkSetUri), requisicao.getURI()))
                .andRespond(requisicao -> {
                    byte[] jwks = new JWKSet(chaveConfiavel.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
                    var resposta = new MockClientHttpResponse(jwks, HttpStatus.OK);
                    resposta.getHeaders().setContentType(MediaType.APPLICATION_JSON);
                    return resposta;
                });
        var builder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri).restOperations(rest);
        var decoder = JwtConfig.criarDecoderJwt(builder, EMISSOR, AUDIENCE);

        String valido = assinar(chaveConfiavel, JWSAlgorithm.RS256);
        String chaveIncorreta = assinar(outraChave, JWSAlgorithm.RS256);
        String algoritmoIncorreto = assinar(chaveConfiavel, JWSAlgorithm.PS256);

        assertEquals(SUBJECT, decoder.decode(valido).getSubject());
        assertThrows(JwtException.class, () -> decoder.decode(chaveIncorreta));
        assertThrows(JwtException.class, () -> decoder.decode(algoritmoIncorreto));
        servidor.verify();
    }

    private static String assinar(RSAKey chave, JWSAlgorithm algoritmo) throws Exception {
        Instant agora = Instant.now();
        var claims = new JWTClaimsSet.Builder()
                .issuer(EMISSOR).audience(AUDIENCE).subject(SUBJECT)
                .issueTime(Date.from(agora.minusSeconds(1))).expirationTime(Date.from(agora.plusSeconds(120)))
                .claim("roles", List.of("CLIENTE"))
                .build();
        var jwt = new SignedJWT(new JWSHeader.Builder(algoritmo).keyID(chave.getKeyID()).build(), claims);
        jwt.sign(new RSASSASigner(chave));
        return jwt.serialize();
    }

    private static Jwt.Builder token() {
        Instant agora = Instant.now();
        return Jwt.withTokenValue("token-teste").header("alg", "RS256")
                .issuer(EMISSOR).audience(List.of(AUDIENCE)).subject(SUBJECT)
                .issuedAt(agora.minusSeconds(60)).expiresAt(agora.plusSeconds(120))
                .claim("roles", List.of("CLIENTE"));
    }

    private static void rejeitar(Jwt jwt) {
        assertTrue(JwtConfig.validadorJwt(EMISSOR, AUDIENCE).validate(jwt).hasErrors());
    }
}
