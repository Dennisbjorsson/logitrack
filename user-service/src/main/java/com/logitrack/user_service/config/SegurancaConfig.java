package com.logitrack.user_service.config;

import com.logitrack.user_service.entity.Role;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
public class SegurancaConfig {

    private static final String HEADER_TOKEN_INTERNO = "X-Internal-Token";

    private final String tokenAutenticacao;
    private final String tokenEntrega;

    public SegurancaConfig(
            @Value("${logitrack.token-interno.autenticacao}") String tokenAutenticacao,
            @Value("${logitrack.token-interno.entrega}") String tokenEntrega
    ) {
        if (!tokenAutenticacao.isBlank() && tokenAutenticacao.equals(tokenEntrega)) {
            throw new IllegalArgumentException("Configure tokens internos distintos para os dois serviços");
        }
        this.tokenAutenticacao = tokenAutenticacao;
        this.tokenEntrega = tokenEntrega;
    }

    @Bean
    @Order(1)
    SecurityFilterChain segurancaInterna(HttpSecurity http) throws Exception {
        return semEstado(http)
                .securityMatcher("/internal/**")
                .exceptionHandling(excecoes -> excecoes
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .authorizeHttpRequests(rotas -> rotas
                        .requestMatchers(HttpMethod.POST, "/internal/users/authenticate")
                        .access((autenticacao, contexto) -> autorizarToken(contexto.getRequest(), tokenAutenticacao))
                        .requestMatchers(HttpMethod.GET, "/internal/users/deliverers")
                        .access((autenticacao, contexto) -> autorizarToken(contexto.getRequest(), tokenEntrega))
                        .anyRequest().denyAll())
                .build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain segurancaPublica(HttpSecurity http, JwtAuthenticationConverter conversorJwt) throws Exception {
        return semEstado(http)
                .authorizeHttpRequests(rotas -> rotas
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
                        .requestMatchers(HttpMethod.POST, "/users/register").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs", "/v3/api-docs/**",
                                "/v3/api-docs.yaml").permitAll()
                        .requestMatchers(HttpMethod.GET, "/users/me").authenticated()
                        .requestMatchers(HttpMethod.GET, "/users", "/users/{id}").hasRole(Role.ADMIN.name())
                        .requestMatchers(HttpMethod.PATCH, "/users/{id}/role").hasRole(Role.ADMIN.name())
                        .requestMatchers(HttpMethod.DELETE, "/users/{id}").hasRole(Role.ADMIN.name())
                        .anyRequest().denyAll())
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(conversorJwt)))
                .build();
    }

    private static HttpSecurity semEstado(HttpSecurity http) throws Exception {
        return http.csrf(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
    }

    static AuthorizationDecision autorizarToken(HttpServletRequest request, String esperado) {
        var tokens = request.getHeaders(HEADER_TOKEN_INTERNO);
        String recebido = tokens.hasMoreElements() ? tokens.nextElement() : "";
        return new AuthorizationDecision(!esperado.isBlank() && !recebido.isBlank() && !tokens.hasMoreElements()
                && MessageDigest.isEqual(esperado.getBytes(StandardCharsets.UTF_8), recebido.getBytes(StandardCharsets.UTF_8)));
    }
}
