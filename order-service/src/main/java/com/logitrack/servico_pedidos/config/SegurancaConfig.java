package com.logitrack.servico_pedidos.config;

import com.logitrack.servico_pedidos.dto.ErroResponse;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

@Configuration
public class SegurancaConfig {
    private static final Set<String> ROLES = Set.of("ADMIN", "CLIENTE", "ENTREGADOR");
    private static final Pattern UUID_CANONICO = Pattern.compile(
        "(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, JsonMapper json,
                                             JwtAuthenticationConverter converter) throws Exception {
        AuthenticationEntryPoint entrada = (request, response, erro) -> {
            response.setHeader("WWW-Authenticate", "Bearer");
            escreverErro(response, json, 401, "Autenticação ausente ou inválida.");
        };
        return http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(acesso -> acesso
                .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
                .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs", "/v3/api-docs/**",
                    "/v3/api-docs.yaml").permitAll()
                .requestMatchers(HttpMethod.POST, "/orders").hasRole("CLIENTE")
                .requestMatchers(HttpMethod.GET, "/orders", "/orders/{id}")
                    .hasAnyRole("ADMIN", "CLIENTE", "ENTREGADOR")
                .requestMatchers(HttpMethod.PATCH, "/orders/{id}/status").hasAnyRole("ADMIN", "ENTREGADOR")
                .requestMatchers(HttpMethod.DELETE, "/orders/{id}").hasAnyRole("ADMIN", "CLIENTE")
                .anyRequest().authenticated())
            .exceptionHandling(erros -> erros
                .authenticationEntryPoint(entrada)
                .accessDeniedHandler((request, response, erro) ->
                    escreverErro(response, json, 403, "Acesso não autorizado.")))
            .oauth2ResourceServer(oauth -> oauth
                .authenticationEntryPoint(entrada)
                .jwt(jwt -> jwt.jwtAuthenticationConverter(converter)))
            .build();
    }

    @Bean
    JwtDecoder jwtDecoder(@Value("${logitrack.jwt.jwk-set-uri}") String jwks,
                          @Value("${logitrack.jwt.issuer}") String issuer,
                          @Value("${logitrack.jwt.audience}") String audience, Clock relogio) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwks)
            .jwsAlgorithm(SignatureAlgorithm.RS256).build();
        decoder.setJwtValidator(validador(issuer, audience, relogio));
        return decoder;
    }

    static OAuth2TokenValidator<Jwt> validador(String issuer, String audience, Clock relogio) {
        JwtTimestampValidator tempo = new JwtTimestampValidator(Duration.ZERO);
        tempo.setClock(relogio);
        return new DelegatingOAuth2TokenValidator<>(new JwtIssuerValidator(issuer), tempo, jwt -> {
            Object sub = jwt.getClaims().get("sub");
            Object roles = jwt.getClaims().get("roles");
            boolean valido = jwt.getExpiresAt() != null && jwt.getExpiresAt().isAfter(relogio.instant())
                && jwt.getAudience() != null && jwt.getAudience().contains(audience)
                && sub instanceof String sujeito && UUID_CANONICO.matcher(sujeito).matches()
                && roles instanceof List<?> lista && lista.stream().allMatch(String.class::isInstance);
            return valido ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token",
                    "Claims obrigatórias ausentes ou inválidas.", null));
        });
    }

    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> jwt.getClaimAsStringList("roles").stream()
            .filter(ROLES::contains).distinct().<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role)).toList());
        return converter;
    }

    private static void escreverErro(HttpServletResponse response, JsonMapper json, int status,
                                    String mensagem) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        json.writeValue(response.getOutputStream(), new ErroResponse(status, mensagem));
    }
}
