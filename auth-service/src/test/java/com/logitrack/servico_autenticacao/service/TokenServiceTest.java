package com.logitrack.servico_autenticacao.service;

import com.logitrack.servico_autenticacao.config.ChavesJwtConfig;
import com.logitrack.servico_autenticacao.controller.JwksController;
import com.logitrack.servico_autenticacao.dto.LoginResponse;
import com.logitrack.servico_autenticacao.dto.UsuarioResponse;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.*;

class TokenServiceTest {

    @TempDir
    Path diretorio;

    @ParameterizedTest
    @EnumSource(UsuarioResponse.Perfil.class)
    void assinaTokenComAsClaimsEComAChavePublicada(UsuarioResponse.Perfil perfil) throws Exception {
        ChavesJwtConfig config = new ChavesJwtConfig();
        RSAKey chave = config.chaveRsa(diretorio);
        TokenService service = new TokenService(config.jwtEncoder(chave), chave,
                "http://auth-service:8081", "logitrack-api", 900);
        UsuarioResponse usuario = new UsuarioResponse(UUID.randomUUID(), "usuario@example.com", perfil);

        LoginResponse resposta = service.gerar(usuario);
        SignedJWT jwt = SignedJWT.parse(resposta.accessToken());

        List<?> chaves = (List<?>) new JwksController(chave).publicar().get("keys");
        assertEquals(1, chaves.size());
        Map<?, ?> jwk = (Map<?, ?>) chaves.getFirst();
        assertEquals(chave.toPublicJWK().toJSONObject(), jwk);
        assertFalse(jwk.containsKey("d"));
        RSAKey publica = RSAKey.parse(chave.toPublicJWK().toJSONString());
        assertTrue(jwt.verify(new RSASSAVerifier(publica.toRSAPublicKey())));
        assertEquals(JWSAlgorithm.RS256, jwt.getHeader().getAlgorithm());
        assertEquals(publica.getKeyID(), jwt.getHeader().getKeyID());
        assertTrue(publica.size() >= 2048);

        var claims = jwt.getJWTClaimsSet();
        assertEquals(usuario.id().toString(), claims.getSubject());
        assertEquals("http://auth-service:8081", claims.getIssuer());
        assertEquals(List.of("logitrack-api"), claims.getAudience());
        assertEquals(List.of(perfil.name()), claims.getStringListClaim("roles"));
        assertNotNull(claims.getIssueTime());
        assertEquals(Duration.ofSeconds(900), Duration.between(
                claims.getIssueTime().toInstant(), claims.getExpirationTime().toInstant()));
        assertNotNull(UUID.fromString(claims.getJWTID()));
        assertNotEquals(claims.getJWTID(), SignedJWT.parse(service.gerar(usuario).accessToken())
                .getJWTClaimsSet().getJWTID());
        assertEquals("Bearer", resposta.tokenType());
        assertEquals(900, resposta.expiresIn());
    }

    @Test
    void reutilizaParDeChavesAposReiniciar() {
        RSAKey original = new ChavesJwtConfig().chaveRsa(diretorio);
        RSAKey recarregada = new ChavesJwtConfig().chaveRsa(diretorio);

        assertEquals(original, recarregada);
        assertTrue(recarregada.isPrivate());
    }
}
