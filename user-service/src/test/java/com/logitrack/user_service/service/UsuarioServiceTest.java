package com.logitrack.user_service.service;

import com.logitrack.user_service.dto.AlteracaoRoleRequest;
import com.logitrack.user_service.dto.CadastroUsuarioRequest;
import com.logitrack.user_service.dto.UsuarioResponse;
import com.logitrack.user_service.entity.Role;
import com.logitrack.user_service.entity.Usuario;
import com.logitrack.user_service.exception.EmailDuplicadoException;
import com.logitrack.user_service.exception.UsuarioNaoEncontradoException;
import com.logitrack.user_service.repository.UsuarioRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    private static final String EMAIL = "ana@example.com";
    private static final String SENHA = "test-password";
    private static final String HASH = "test-password-hash";
    private static final UUID USUARIO_ID = UUID.fromString("a46ba23e-cf98-4190-99ff-1958337cd435");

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
    void cadastroNormalizaEmailEArmazenaApenasHashDaSenha() {
        when(codificadorSenha.encode(SENHA)).thenReturn(HASH);
        Usuario usuarioSalvo = usuarioExistente();
        when(usuarioRepository.saveAndFlush(any(Usuario.class))).thenReturn(usuarioSalvo);

        UsuarioResponse resposta = usuarioService.cadastrar(new CadastroUsuarioRequest(" Ana ", " ANA@EXAMPLE.COM ", SENHA));

        verify(usuarioRepository).existePorEmail(EMAIL);
        ArgumentCaptor<Usuario> captorUsuario = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).saveAndFlush(captorUsuario.capture());
        assertEquals("Ana", captorUsuario.getValue().getNome());
        assertEquals(EMAIL, captorUsuario.getValue().getEmail());
        assertEquals(HASH, captorUsuario.getValue().getHashSenha());
        assertEquals(Role.CLIENTE, captorUsuario.getValue().getRole());
        assertTrue(captorUsuario.getValue().isAtivo());
        assertEquals(responseDeUsuarioAtivo(), resposta);
    }

    @Test
    void cadastroRejeitaEmailDuplicadoAntesDeCodificarSenha() {
        when(usuarioRepository.existePorEmail(EMAIL)).thenReturn(true);

        assertThrows(EmailDuplicadoException.class,
                () -> usuarioService.cadastrar(new CadastroUsuarioRequest("Ana", " ANA@EXAMPLE.COM ", SENHA)));

        verifyNoInteractions(codificadorSenha);
        verify(usuarioRepository, never()).saveAndFlush(any(Usuario.class));
    }

    @Test
    void cadastroConverteViolacaoDeEmailUnico() {
        var violacao = new ConstraintViolationException(
                "Entrada duplicada", new SQLException("Entrada duplicada"), "users." + Usuario.RESTRICAO_EMAIL_UNICO);
        var erroDePersistencia = new DataIntegrityViolationException("Falha na inserção", violacao);
        when(codificadorSenha.encode(SENHA)).thenReturn(HASH);
        when(usuarioRepository.saveAndFlush(any(Usuario.class))).thenThrow(erroDePersistencia);

        var excecao = assertThrows(EmailDuplicadoException.class,
                () -> usuarioService.cadastrar(new CadastroUsuarioRequest("Ana", EMAIL, SENHA)));

        assertSame(erroDePersistencia, excecao.getCause());
    }

    @Test
    void cadastroPropagaOutrasViolacoesDeIntegridade() {
        var erroDePersistencia = new DataIntegrityViolationException("Falha na inserção");
        when(codificadorSenha.encode(SENHA)).thenReturn(HASH);
        when(usuarioRepository.saveAndFlush(any(Usuario.class))).thenThrow(erroDePersistencia);

        assertSame(erroDePersistencia, assertThrows(DataIntegrityViolationException.class,
                () -> usuarioService.cadastrar(new CadastroUsuarioRequest("Ana", EMAIL, SENHA))));
    }

    @Test
    void cadastroRejeitaSenhaAcimaDoLimiteDeBytesDoBcrypt() {
        String senha = "é".repeat(37);

        assertThrows(IllegalArgumentException.class,
                () -> usuarioService.cadastrar(new CadastroUsuarioRequest("Ana", EMAIL, senha)));

        verifyNoInteractions(usuarioRepository, codificadorSenha);
    }

    @Test
    void listagemIncluiUsuariosInativos() {
        Usuario usuario = usuarioExistente();
        usuario.desativar();
        when(usuarioRepository.findAll()).thenReturn(List.of(usuario));

        assertEquals(List.of(new UsuarioResponse(USUARIO_ID, "Ana", EMAIL, Role.CLIENTE, false)), usuarioService.listar());
    }

    @Test
    void consultaPorIdRetornaDadosDoUsuario() {
        when(usuarioRepository.findById(USUARIO_ID)).thenReturn(Optional.of(usuarioExistente()));

        assertEquals(responseDeUsuarioAtivo(), usuarioService.consultarPorId(USUARIO_ID));
    }

    @Test
    void alteracaoDeRoleAtualizaUsuarioExistente() {
        Usuario usuario = usuarioExistente();
        when(usuarioRepository.findById(USUARIO_ID)).thenReturn(Optional.of(usuario));

        UsuarioResponse resposta = usuarioService.alterarRole(USUARIO_ID, new AlteracaoRoleRequest(Role.ENTREGADOR));

        assertEquals(Role.ENTREGADOR, usuario.getRole());
        assertEquals(new UsuarioResponse(USUARIO_ID, "Ana", EMAIL, Role.ENTREGADOR, true), resposta);
    }

    @Test
    void desativacaoMarcaUsuarioInativoEPodeSerRepetida() {
        Usuario usuario = usuarioExistente();
        when(usuarioRepository.findById(USUARIO_ID)).thenReturn(Optional.of(usuario));

        usuarioService.desativar(USUARIO_ID);
        usuarioService.desativar(USUARIO_ID);

        assertFalse(usuario.isAtivo());
        verify(usuarioRepository, never()).delete(any(Usuario.class));
    }

    @Test
    void operacoesPorIdInformamUsuarioNaoEncontrado() {
        when(usuarioRepository.findById(USUARIO_ID)).thenReturn(Optional.empty());

        assertThrows(UsuarioNaoEncontradoException.class, () -> usuarioService.consultarPorId(USUARIO_ID));
        assertThrows(UsuarioNaoEncontradoException.class,
                () -> usuarioService.alterarRole(USUARIO_ID, new AlteracaoRoleRequest(Role.ADMIN)));
        assertThrows(UsuarioNaoEncontradoException.class, () -> usuarioService.desativar(USUARIO_ID));
    }

    private static Usuario usuarioExistente() {
        return new Usuario("Ana", EMAIL, HASH) {
            @Override
            public UUID getId() {
                return USUARIO_ID;
            }
        };
    }

    private static UsuarioResponse responseDeUsuarioAtivo() {
        return new UsuarioResponse(USUARIO_ID, "Ana", EMAIL, Role.CLIENTE, true);
    }
}
