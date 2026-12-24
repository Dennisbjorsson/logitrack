package com.logitrack.servico_rastreamento.config;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.logitrack.servico_rastreamento.dto.ErroResponse;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;
import tools.jackson.databind.json.JsonMapper;

@Configuration(proxyBeanMethods = false)
public class SecurityConfig {
    private static final Set<String> ROLES = Set.of("ADMIN", "CLIENTE", "ENTREGADOR");

    @Bean
    SecurityFilterChain rastreamentoSecurity(HttpSecurity http, JsonMapper mapper) throws Exception {
        return http.csrf(csrf -> csrf.disable())
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(acesso -> acesso
                        .requestMatchers("/actuator/health", "/swagger-ui.html", "/swagger-ui/**",
                                "/v3/api-docs", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/tracking/**").hasAnyRole("ADMIN", "CLIENTE", "ENTREGADOR")
                        .anyRequest().denyAll())
                .exceptionHandling(erros -> erros
                        .authenticationEntryPoint((req, res, erro) -> responderNaoAutenticado(res, mapper))
                        .accessDeniedHandler((req, res, erro) -> escreverErro(res, mapper, 403,
                                "Você não tem permissão para acessar este recurso.")))
                .oauth2ResourceServer(oauth -> oauth
                        .authenticationEntryPoint((req, res, erro) -> responderNaoAutenticado(res, mapper))
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(this::converterRoles)))
                .build();
    }

    @Bean
    JwtDecoder rastreamentoJwtDecoder(@Value("${logitrack.jwt.issuer}") String issuer,
                                      @Value("${logitrack.jwt.audience}") String audience,
                                      @Value("${logitrack.jwt.jwk-set-uri}") String jwks) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwks)
                .jwsAlgorithm(SignatureAlgorithm.RS256).build();
        decoder.setJwtValidator(jwt -> validarClaims(jwt, issuer, audience, Instant.now()));
        return decoder;
    }

    OAuth2TokenValidatorResult validarClaims(Jwt jwt, String issuer, String audience, Instant agora) {
        if (!issuer.equals(String.valueOf(jwt.getClaims().get("iss")))) {
            return invalido("O emissor do token é inválido.");
        }
        if (jwt.getAudience() == null || !jwt.getAudience().contains(audience)) {
            return invalido("A audiência do token é inválida.");
        }
        if (jwt.getExpiresAt() == null || !jwt.getExpiresAt().isAfter(agora)
                || (jwt.getNotBefore() != null && jwt.getNotBefore().isAfter(agora))) {
            return invalido("O token expirou ou ainda não está válido.");
        }
        if (!(jwt.getClaims().get("sub") instanceof String subject) || !uuidValido(subject)) {
            return invalido("O campo sub do token deve conter um UUID válido.");
        }
        if (!(jwt.getClaims().get("roles") instanceof List<?> roles)
                || !roles.stream().allMatch(role -> role instanceof String texto && !texto.isBlank())) {
            return invalido("O campo roles do token deve conter uma lista de textos.");
        }
        return OAuth2TokenValidatorResult.success();
    }

    private JwtAuthenticationToken converterRoles(Jwt jwt) {
        var autoridades = jwt.getClaimAsStringList("roles").stream()
                .filter(ROLES::contains)
                .distinct()
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role)).toList();
        return new JwtAuthenticationToken(jwt, autoridades);
    }

    private boolean uuidValido(String valor) {
        try {
            return UUID.fromString(valor).toString().equalsIgnoreCase(valor);
        } catch (IllegalArgumentException erro) {
            return false;
        }
    }

    private OAuth2TokenValidatorResult invalido(String mensagem) {
        return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", mensagem, null));
    }

    private void responderNaoAutenticado(HttpServletResponse resposta, JsonMapper mapper) throws IOException {
        resposta.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        escreverErro(resposta, mapper, 401, "É necessário apresentar um token de acesso válido.");
    }

    private void escreverErro(HttpServletResponse resposta, JsonMapper mapper, int status, String mensagem)
            throws IOException {
        resposta.setStatus(status);
        resposta.setContentType(MediaType.APPLICATION_JSON_VALUE);
        mapper.writeValue(resposta.getOutputStream(), new ErroResponse(mensagem));
    }
}
