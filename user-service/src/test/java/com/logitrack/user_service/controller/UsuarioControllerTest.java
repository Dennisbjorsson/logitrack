package com.logitrack.user_service.controller;

import com.logitrack.user_service.config.JwtConfig;
import com.logitrack.user_service.config.SegurancaConfig;
import com.logitrack.user_service.dto.AlteracaoRoleRequest;
import com.logitrack.user_service.dto.AutenticacaoUsuarioRequest;
import com.logitrack.user_service.dto.AutenticacaoUsuarioResponse;
import com.logitrack.user_service.dto.CadastroUsuarioRequest;
import com.logitrack.user_service.dto.UsuarioResponse;
import com.logitrack.user_service.entity.Role;
import com.logitrack.user_service.exception.CredenciaisInvalidasException;
import com.logitrack.user_service.exception.EmailDuplicadoException;
import com.logitrack.user_service.exception.TratamentoGlobalExceptionHandler;
import com.logitrack.user_service.exception.UsuarioNaoEncontradoException;
import com.logitrack.user_service.service.UsuarioService;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.context.support.TestPropertySourceUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;

class UsuarioControllerTest {

    private static final UUID ID = UUID.fromString("a46ba23e-cf98-4190-99ff-1958337cd435");
    private static final String EMAIL = "ana@example.com";
    private static final String BEARER_ADMIN = "Bearer jwt-admin";
    private static final String BEARER_CLIENTE = "Bearer jwt-cliente";
    private static final String TOKEN_AUTENTICACAO = "token-teste-autenticacao";
    private static final String TOKEN_ENTREGA = "token-teste-entrega";
    private static final String HEADER_INTERNO = "X-Internal-Token";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static AnnotationConfigWebApplicationContext contexto;
    private static MockMvc mvc;
    private static UsuarioService usuarioService;
    private static JwtDecoder decoder;

    @BeforeAll
    static void iniciarMvc() {
        contexto = new AnnotationConfigWebApplicationContext();
        contexto.setServletContext(new MockServletContext());
        TestPropertySourceUtils.addInlinedPropertiesToEnvironment(contexto,
                "logitrack.token-interno.autenticacao=" + TOKEN_AUTENTICACAO,
                "logitrack.token-interno.entrega=" + TOKEN_ENTREGA,
                "spring.security.oauth2.resourceserver.jwt.issuer-uri=https://auth.example.test",
                "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=https://auth.example.test/jwks",
                "logitrack.jwt.audience=logitrack-api");
        contexto.register(MvcTestConfig.class);
        contexto.refresh();

        usuarioService = contexto.getBean(UsuarioService.class);
        decoder = contexto.getBean("decoderDeTeste", JwtDecoder.class);
        mvc = webAppContextSetup(contexto).addFilters(contexto.getBean(FilterChainProxy.class)).build();
    }

    @AfterAll
    static void fecharMvc() {
        if (contexto != null) {
            contexto.close();
        }
    }

    @BeforeEach
    void prepararMocks() {
        reset(usuarioService, decoder);
        when(decoder.decode("jwt-admin")).thenReturn(jwt("jwt-admin", Role.ADMIN));
        when(decoder.decode("jwt-cliente")).thenReturn(jwt("jwt-cliente", Role.CLIENTE));
    }

    @Test
    void cadastroPublicoRetorna201ComContratoExistente() throws Exception {
        var dados = new CadastroUsuarioRequest("Ana", EMAIL, "senha-teste");
        when(usuarioService.cadastrar(dados)).thenReturn(usuario(Role.CLIENTE));

        mvc.perform(post("/users/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Ana","email":"ana@example.com","password":"senha-teste"}
                                """))
                .andExpect(resultado -> assertEquals(201, resultado.getResponse().getStatus()))
                .andExpect(resultado -> assertEquals(JSON.readTree("""
                        {"id":"a46ba23e-cf98-4190-99ff-1958337cd435","name":"Ana",
                         "email":"ana@example.com","role":"CLIENTE","active":true}
                        """), JSON.readTree(resultado.getResponse().getContentAsString())));
    }

    @Test
    void perfilUsaOIdDoJwtEExigeTokenValido() throws Exception {
        when(usuarioService.consultarUsuarioAtivo(ID)).thenReturn(usuario(Role.CLIENTE));
        when(decoder.decode("jwt-invalido")).thenThrow(new BadJwtException("JWT invalido"));

        mvc.perform(get("/users/me")).andExpect(resultado -> assertEquals(401, resultado.getResponse().getStatus()));
        mvc.perform(get("/users/me").header("Authorization", "Bearer jwt-invalido"))
                .andExpect(resultado -> assertEquals(401, resultado.getResponse().getStatus()));
        mvc.perform(get("/users/me").header("Authorization", BEARER_CLIENTE))
                .andExpect(resultado -> assertEquals(200, resultado.getResponse().getStatus()));
        verify(usuarioService).consultarUsuarioAtivo(ID);
    }

    @Test
    void rotasAdministrativasRetornam403ParaCliente() throws Exception {
        for (var rota : List.of(get("/users"), get("/users/{id}", ID),
                patch("/users/{id}/role", ID), delete("/users/{id}", ID))) {
            mvc.perform(rota.header("Authorization", BEARER_CLIENTE))
                    .andExpect(resultado -> assertEquals(403, resultado.getResponse().getStatus()));
        }
        verifyNoInteractions(usuarioService);
    }

    @Test
    void adminPodeConsultarAlterarRoleEDesativar() throws Exception {
        when(usuarioService.listar()).thenReturn(List.of(usuario(Role.CLIENTE)));
        when(usuarioService.consultarPorId(ID)).thenReturn(usuario(Role.CLIENTE));
        when(usuarioService.alterarRole(ID, new AlteracaoRoleRequest(Role.ENTREGADOR)))
                .thenReturn(usuario(Role.ENTREGADOR));

        mvc.perform(get("/users").header("Authorization", BEARER_ADMIN))
                .andExpect(resultado -> assertEquals(200, resultado.getResponse().getStatus()));
        mvc.perform(get("/users/{id}", ID).header("Authorization", BEARER_ADMIN))
                .andExpect(resultado -> assertEquals(200, resultado.getResponse().getStatus()));
        mvc.perform(patch("/users/{id}/role", ID).header("Authorization", BEARER_ADMIN)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"role":"ENTREGADOR"}
                                """))
                .andExpect(resultado -> assertEquals(200, resultado.getResponse().getStatus()))
                .andExpect(resultado -> assertEquals("ENTREGADOR",
                        JSON.readTree(resultado.getResponse().getContentAsString()).get("role").asString()));
        mvc.perform(delete("/users/{id}", ID).header("Authorization", BEARER_ADMIN))
                .andExpect(resultado -> assertEquals(204, resultado.getResponse().getStatus()));
        verify(usuarioService).desativar(ID);
    }

    @Test
    void validaDadosEConverteErrosDeDominioEmStatusHttp() throws Exception {
        when(usuarioService.cadastrar(new CadastroUsuarioRequest("Ana", EMAIL, "senha-teste")))
                .thenThrow(new EmailDuplicadoException());
        when(usuarioService.consultarPorId(ID)).thenThrow(new UsuarioNaoEncontradoException(ID));

        mvc.perform(post("/users/register").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(resultado -> assertEquals(400, resultado.getResponse().getStatus()))
                .andExpect(resultado -> assertEquals("Dados da solicitação inválidos.",
                        JSON.readTree(resultado.getResponse().getContentAsByteArray()).get("detail").asString()));
        mvc.perform(post("/users/register").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(resultado -> assertEquals(400, resultado.getResponse().getStatus()))
                .andExpect(resultado -> assertEquals("Não foi possível ler a solicitação.",
                        JSON.readTree(resultado.getResponse().getContentAsByteArray()).get("detail").asString()));
        mvc.perform(post("/users/register").contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"Ana","email":"ana@example.com","password":"senha-teste"}
                        """))
                .andExpect(resultado -> assertEquals(409, resultado.getResponse().getStatus()))
                .andExpect(resultado -> assertEquals("E-mail já cadastrado",
                        JSON.readTree(resultado.getResponse().getContentAsByteArray()).get("detail").asString()));
        mvc.perform(get("/users/{id}", ID).header("Authorization", BEARER_ADMIN))
                .andExpect(resultado -> assertEquals(404, resultado.getResponse().getStatus()))
                .andExpect(resultado -> assertEquals("Usuário não encontrado",
                        JSON.readTree(resultado.getResponse().getContentAsByteArray()).get("detail").asString()));
    }

    @Test
    void tokensInternosSaoObrigatoriosENaoSaoIntercambiaveis() throws Exception {
        mvc.perform(post("/internal/users/authenticate").header("Authorization", BEARER_ADMIN))
                .andExpect(resultado -> assertEquals(401, resultado.getResponse().getStatus()));
        mvc.perform(post("/internal/users/authenticate").header(HEADER_INTERNO, TOKEN_ENTREGA))
                .andExpect(resultado -> assertEquals(401, resultado.getResponse().getStatus()));
        mvc.perform(get("/internal/users/deliverers").header(HEADER_INTERNO, TOKEN_AUTENTICACAO))
                .andExpect(resultado -> assertEquals(401, resultado.getResponse().getStatus()));
        mvc.perform(get("/internal/users/deliverers").header(HEADER_INTERNO, ""))
                .andExpect(resultado -> assertEquals(401, resultado.getResponse().getStatus()));
        verifyNoInteractions(usuarioService);
    }

    @Test
    void rotasInternasAceitamSomenteOCredenciamentoCorrespondente() throws Exception {
        when(usuarioService.autenticar(new AutenticacaoUsuarioRequest(EMAIL, "senha-teste")))
                .thenReturn(new AutenticacaoUsuarioResponse(ID, EMAIL, Role.CLIENTE));
        when(usuarioService.autenticar(new AutenticacaoUsuarioRequest(EMAIL, "senha-incorreta")))
                .thenThrow(new CredenciaisInvalidasException());
        when(usuarioService.listarEntregadoresAtivos()).thenReturn(List.of(usuario(Role.ENTREGADOR)));

        mvc.perform(post("/internal/users/authenticate").header(HEADER_INTERNO, TOKEN_AUTENTICACAO)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"email":"ana@example.com","password":"senha-teste"}
                                """))
                .andExpect(resultado -> assertEquals(200, resultado.getResponse().getStatus()))
                .andExpect(resultado -> assertEquals(JSON.readTree("""
                        {"id":"a46ba23e-cf98-4190-99ff-1958337cd435","email":"ana@example.com","role":"CLIENTE"}
                        """), JSON.readTree(resultado.getResponse().getContentAsString())));
        mvc.perform(post("/internal/users/authenticate").header(HEADER_INTERNO, TOKEN_AUTENTICACAO)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"email":"ana@example.com","password":"senha-incorreta"}
                                """))
                .andExpect(resultado -> assertEquals(401, resultado.getResponse().getStatus()));
        mvc.perform(get("/internal/users/deliverers").header(HEADER_INTERNO, TOKEN_ENTREGA))
                .andExpect(resultado -> assertEquals(200, resultado.getResponse().getStatus()));
    }

    private static Jwt jwt(String valor, Role role) {
        return Jwt.withTokenValue(valor).header("alg", "RS256").subject(ID.toString())
                .claim("roles", List.of(role.name())).build();
    }

    private static UsuarioResponse usuario(Role role) {
        return new UsuarioResponse(ID, "Ana", EMAIL, role, true);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    @Import({SegurancaConfig.class, JwtConfig.class, UsuarioController.class, UsuarioInternoController.class,
            TratamentoGlobalExceptionHandler.class})
    static class MvcTestConfig {

        @Bean
        ResourceBundleMessageSource messageSource() {
            var mensagens = new ResourceBundleMessageSource();
            mensagens.setBasename("messages");
            mensagens.setDefaultEncoding("UTF-8");
            return mensagens;
        }

        @Bean
        UsuarioService usuarioService() {
            return mock(UsuarioService.class);
        }

        @Bean
        @Primary
        JwtDecoder decoderDeTeste() {
            return mock(JwtDecoder.class);
        }
    }
}
