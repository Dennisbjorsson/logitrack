package com.logitrack.user_service.config;

import com.logitrack.user_service.entity.Role;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.util.Assert;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Configuration(proxyBeanMethods = false)
public class JwtConfig {

    private static final Set<String> ROLES_VALIDAS = Arrays.stream(Role.values())
            .map(Role::name)
            .collect(Collectors.toUnmodifiableSet());

    @Bean
    JwtDecoder jwtDecoder(
            @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}") String emissor,
            @Value("${spring.security.oauth2.resourceserver.jwt.jwk-set-uri}") String jwkSetUri,
            @Value("${logitrack.jwt.audience}") String audience
    ) {
        return criarDecoderJwt(NimbusJwtDecoder.withJwkSetUri(jwkSetUri), emissor, audience);
    }

    static JwtDecoder criarDecoderJwt(NimbusJwtDecoder.JwkSetUriJwtDecoderBuilder builder,
                                     String emissor, String audience) {
        Assert.hasText(audience, "Configure o público-alvo do JWT");
        NimbusJwtDecoder decoder = builder.jwsAlgorithm(SignatureAlgorithm.RS256).build();
        decoder.setJwtValidator(validadorJwt(emissor, audience));
        return decoder;
    }

    static OAuth2TokenValidator<Jwt> validadorJwt(String emissor, String audience) {
        return new DelegatingOAuth2TokenValidator<>(
                new JwtIssuerValidator(emissor),
                new JwtTimestampValidator(Duration.ZERO),
                jwt -> validarClaims(jwt, audience));
    }

    private static OAuth2TokenValidatorResult validarClaims(Jwt jwt, String audience) {
        Object claimRoles = jwt.getClaims().get("roles");
        if (jwt.getExpiresAt() != null && jwt.getAudience() != null && jwt.getAudience().contains(audience)
                && subjectValido(jwt.getSubject()) && claimRoles instanceof List<?> roles
                && roles.stream().allMatch(role -> role instanceof String nome && ROLES_VALIDAS.contains(nome))) {
            return OAuth2TokenValidatorResult.success();
        }
        return OAuth2TokenValidatorResult.failure(
                new OAuth2Error("invalid_token", "JWT sem as claims exigidas ou com valores incorretos", null));
    }

    private static boolean subjectValido(String subject) {
        if (subject == null || subject.length() != 36) {
            return false;
        }
        try {
            return UUID.fromString(subject).toString().equalsIgnoreCase(subject);
        } catch (IllegalArgumentException excecao) {
            return false;
        }
    }

    @Bean
    JwtAuthenticationConverter conversorJwt() {
        JwtGrantedAuthoritiesConverter conversorRoles = new JwtGrantedAuthoritiesConverter();
        conversorRoles.setAuthoritiesClaimName("roles");
        conversorRoles.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter conversor = new JwtAuthenticationConverter();
        conversor.setJwtGrantedAuthoritiesConverter(conversorRoles);
        return conversor;
    }
}
