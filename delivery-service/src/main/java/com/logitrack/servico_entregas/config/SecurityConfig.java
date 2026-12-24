package com.logitrack.servico_entregas.config;

import com.logitrack.servico_entregas.exception.ErroResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.oauth2.server.resource.web.access.BearerTokenAccessDeniedHandler;
import org.springframework.security.web.SecurityFilterChain;
import tools.jackson.databind.json.JsonMapper;
import java.time.Clock;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Configuration(proxyBeanMethods = false)
public class SecurityConfig {
    private static final Set<String> PAPEIS = Set.of("ADMIN", "CLIENTE", "ENTREGADOR");

    @Bean
    SecurityFilterChain seguranca(HttpSecurity http, JsonMapper json, JwtAuthenticationConverter conversor) {
        var entradaBearer = new BearerTokenAuthenticationEntryPoint();
        var acessoBearer = new BearerTokenAccessDeniedHandler();
        org.springframework.security.web.AuthenticationEntryPoint entrada = (req, resp, ex) -> {
            // Usa uma mensagem fixa no desafio para evitar expor detalhes da validação.
            entradaBearer.commence(req, resp, new org.springframework.security.authentication.BadCredentialsException(
                    "Autenticação inválida ou ausente."));
            resp.setContentType("application/json");
            json.writeValue(resp.getOutputStream(), ErroResponse.de(HttpStatus.UNAUTHORIZED,
                    "Autenticação inválida ou ausente.", req.getRequestURI()));
        };
        org.springframework.security.web.access.AccessDeniedHandler acesso = (req, resp, ex) -> {
            acessoBearer.handle(req, resp, ex);
            resp.setContentType("application/json");
            json.writeValue(resp.getOutputStream(), ErroResponse.de(HttpStatus.FORBIDDEN,
                    "Acesso não autorizado.", req.getRequestURI()));
        };
        return http.csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(acessos -> acessos
                        .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
                        .requestMatchers("/v3/api-docs", "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**")
                        .permitAll()
                        .requestMatchers("/deliveries", "/deliveries/**").hasAnyRole("ADMIN", "CLIENTE", "ENTREGADOR")
                        .anyRequest().denyAll())
                .exceptionHandling(ex -> ex.authenticationEntryPoint(entrada).accessDeniedHandler(acesso))
                .oauth2ResourceServer(oauth -> oauth.authenticationEntryPoint(entrada).accessDeniedHandler(acesso)
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(conversor)))
                .build();
    }

    @Bean
    JwtDecoder jwtDecoder(@Value("${logitrack.jwt.issuer}") String issuer,
                          @Value("${logitrack.jwt.audience}") String audience,
                          @Value("${logitrack.jwt.jwk-set-uri}") String jwks, Clock relogio) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwks)
                .jwsAlgorithm(SignatureAlgorithm.RS256).build();
        decoder.setJwtValidator(validadorJwt(issuer, audience, relogio));
        return decoder;
    }

    static OAuth2TokenValidator<Jwt> validadorJwt(String issuer, String audience, Clock relogio) {
        var datas = new JwtTimestampValidator(Duration.ZERO);
        datas.setClock(relogio);
        return new DelegatingOAuth2TokenValidator<>(new JwtIssuerValidator(issuer), datas, jwt -> {
            if (jwt.getExpiresAt() == null || !jwt.getExpiresAt().isAfter(relogio.instant())
                    || jwt.getAudience() == null || !jwt.getAudience().contains(audience)
                    || !subjectValido(jwt.getSubject())) {
                return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token",
                        "Audience, expiração ou subject inválido.", null));
            }
            return OAuth2TokenValidatorResult.success();
        });
    }

    private static boolean subjectValido(String sub) {
        if (sub == null) {
            return false;
        }
        try {
            return UUID.fromString(sub).toString().equalsIgnoreCase(sub);
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    @Bean
    JwtAuthenticationConverter conversorJwt() {
        var conversor = new JwtAuthenticationConverter();
        conversor.setJwtGrantedAuthoritiesConverter(jwt -> {
            Object claim = jwt.getClaims().get("roles");
            if (!(claim instanceof Collection<?> papeis)) {
                return List.of();
            }
            return papeis.stream().filter(String.class::isInstance).map(String.class::cast)
                    .filter(PAPEIS::contains).distinct()
                    .<GrantedAuthority>map(papel -> new SimpleGrantedAuthority("ROLE_" + papel)).toList();
        });
        return conversor;
    }
}
