package com.logitrack.user_service.service;

import com.logitrack.user_service.dto.AutenticacaoUsuarioRequest;
import com.logitrack.user_service.dto.AutenticacaoUsuarioResponse;
import com.logitrack.user_service.dto.CadastroUsuarioRequest;
import com.logitrack.user_service.entity.Role;
import com.logitrack.user_service.entity.Usuario;
import com.logitrack.user_service.exception.CredenciaisInvalidasException;
import com.logitrack.user_service.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceRegrasInternasTest {

    private static final String EMAIL = "ana@example.com";
    private static final String SENHA = "senha-teste";
    private static final String HASH = "hash-teste";
    private static final UUID ID = UUID.randomUUID();

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PasswordEncoder codificadorSenha;

    private UsuarioService usuarioService;

    @BeforeEach
    void prepararServico() {
        usuarioService = new UsuarioService(usuarioRepository, codificadorSenha);
    }

    @Test
    void autenticaUsuarioAtivoComEmailNormalizadoESenhaCorreta() {
        when(usuarioRepository.consultarPorEmail(EMAIL)).thenReturn(Optional.of(usuario(Role.CLIENTE)));
        when(codificadorSenha.matches(SENHA, HASH)).thenReturn(true);

        var resposta = usuarioService.autenticar(new AutenticacaoUsuarioRequest(" ANA@EXAMPLE.COM ", SENHA));

        assertEquals(new AutenticacaoUsuarioResponse(ID, EMAIL, Role.CLIENTE), resposta);
    }

    @Test
    void rejeitaSenhaIncorreta() {
        when(usuarioRepository.consultarPorEmail(EMAIL)).thenReturn(Optional.of(usuario(Role.CLIENTE)));

        assertThrows(CredenciaisInvalidasException.class,
                () -> usuarioService.autenticar(new AutenticacaoUsuarioRequest(EMAIL, SENHA)));
        verify(codificadorSenha).matches(SENHA, HASH);
    }

    @Test
    void rejeitaEmailDesconhecido() {
        assertThrows(CredenciaisInvalidasException.class,
                () -> usuarioService.autenticar(new AutenticacaoUsuarioRequest(EMAIL, SENHA)));
    }

    @Test
    void rejeitaUsuarioInativoMesmoComSenhaCorreta() {
        Usuario usuario = usuario(Role.ENTREGADOR);
        usuario.desativar();
        when(usuarioRepository.consultarPorEmail(EMAIL)).thenReturn(Optional.of(usuario));
        when(codificadorSenha.matches(SENHA, HASH)).thenReturn(true);

        assertThrows(CredenciaisInvalidasException.class,
                () -> usuarioService.autenticar(new AutenticacaoUsuarioRequest(EMAIL, SENHA)));
    }

    @Test
    void rejeitaSenhaAcimaDoLimiteDoBcrypt() {
        assertThrows(CredenciaisInvalidasException.class,
                () -> usuarioService.autenticar(new AutenticacaoUsuarioRequest(EMAIL, "a".repeat(73))));
        verifyNoInteractions(usuarioRepository, codificadorSenha);
    }

    @Test
    void consultaUsuarioAutenticadoSomenteSeAtivo() {
        Usuario usuario = usuario(Role.CLIENTE);
        when(usuarioRepository.findById(ID)).thenReturn(Optional.of(usuario));

        assertEquals(ID, usuarioService.consultarUsuarioAtivo(ID).id());
        usuario.desativar();
        assertThrows(AccessDeniedException.class, () -> usuarioService.consultarUsuarioAtivo(ID));
    }

    @Test
    void consultaEntregadoresAtivosPorRole() {
        when(usuarioRepository.listarAtivosPorRole(Role.ENTREGADOR))
                .thenReturn(List.of(usuario(Role.ENTREGADOR)));

        var respostas = usuarioService.listarEntregadoresAtivos();

        assertEquals(1, respostas.size());
        assertEquals(Role.ENTREGADOR, respostas.getFirst().role());
        assertEquals(ID, respostas.getFirst().id());
    }

    @Test
    void criaAdminComSenhaCodificada() {
        when(codificadorSenha.encode(SENHA)).thenReturn(HASH);

        usuarioService.criarAdminInicial(new CadastroUsuarioRequest("Ana", EMAIL, SENHA));

        var captorUsuario = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).saveAndFlush(captorUsuario.capture());
        assertEquals(Role.ADMIN, captorUsuario.getValue().getRole());
        assertEquals(HASH, captorUsuario.getValue().getHashSenha());
    }

    @Test
    void preservaAdminExistenteSemTrocarSenhaOuReativar() {
        Usuario admin = usuario(Role.ADMIN);
        admin.desativar();
        when(usuarioRepository.consultarPorEmail(EMAIL)).thenReturn(Optional.of(admin));

        usuarioService.criarAdminInicial(new CadastroUsuarioRequest("Ana", EMAIL, SENHA));

        verifyNoInteractions(codificadorSenha);
        verify(usuarioRepository, never()).saveAndFlush(any(Usuario.class));
    }

    @Test
    void rejeitaEmailOcupadoSemPromoverContaExistente() {
        Usuario usuario = usuario(Role.CLIENTE);
        when(usuarioRepository.consultarPorEmail(EMAIL)).thenReturn(Optional.of(usuario));

        assertThrows(IllegalStateException.class,
                () -> usuarioService.criarAdminInicial(new CadastroUsuarioRequest("Ana", EMAIL, SENHA)));
        assertEquals(Role.CLIENTE, usuario.getRole());
        verifyNoInteractions(codificadorSenha);
    }

    private static Usuario usuario(Role role) {
        Usuario usuario = new Usuario("Ana", EMAIL, HASH) {
            @Override
            public UUID getId() {
                return ID;
            }
        };
        usuario.alterarRole(role);
        return usuario;
    }
}
