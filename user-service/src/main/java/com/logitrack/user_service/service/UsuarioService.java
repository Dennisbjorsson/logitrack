package com.logitrack.user_service.service;

import com.logitrack.user_service.dto.AlteracaoRoleRequest;
import com.logitrack.user_service.dto.AutenticacaoUsuarioRequest;
import com.logitrack.user_service.dto.AutenticacaoUsuarioResponse;
import com.logitrack.user_service.dto.CadastroUsuarioRequest;
import com.logitrack.user_service.dto.UsuarioResponse;
import com.logitrack.user_service.entity.Role;
import com.logitrack.user_service.entity.Usuario;
import com.logitrack.user_service.exception.CredenciaisInvalidasException;
import com.logitrack.user_service.exception.EmailDuplicadoException;
import com.logitrack.user_service.exception.SenhaInvalidaException;
import com.logitrack.user_service.exception.UsuarioNaoEncontradoException;
import com.logitrack.user_service.repository.UsuarioRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@Service
@Validated
@Transactional(readOnly = true)
public class UsuarioService {

    private static final int LIMITE_BYTES_SENHA_BCRYPT = 72;

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder codificadorSenha;

    public UsuarioService(UsuarioRepository usuarioRepository, PasswordEncoder codificadorSenha) {
        this.usuarioRepository = usuarioRepository;
        this.codificadorSenha = codificadorSenha;
    }

    @Transactional
    public UsuarioResponse cadastrar(@NotNull(message = "Informe os dados do cadastro") @Valid CadastroUsuarioRequest dados) {
        if (excedeLimiteSenha(dados.senha())) {
            throw new SenhaInvalidaException();
        }

        String email = dados.email();
        if (usuarioRepository.existePorEmail(email)) {
            throw new EmailDuplicadoException();
        }

        return paraResponse(salvarNovoUsuario(dados, Role.CLIENTE));
    }

    @Transactional
    public void criarAdminInicial(@NotNull(message = "Informe os dados do cadastro") @Valid CadastroUsuarioRequest dados) {
        var existente = usuarioRepository.consultarPorEmail(dados.email());
        if (existente.isPresent()) {
            if (existente.get().getRole() != Role.ADMIN) {
                throw new IllegalStateException("O e-mail do ADMIN inicial já pertence a uma conta sem a função ADMIN");
            }
            return;
        }
        if (excedeLimiteSenha(dados.senha())) {
            throw new SenhaInvalidaException();
        }
        salvarNovoUsuario(dados, Role.ADMIN);
    }

    public AutenticacaoUsuarioResponse autenticar(@NotNull(message = "Informe as credenciais") @Valid AutenticacaoUsuarioRequest dados) {
        if (excedeLimiteSenha(dados.senha())) {
            throw new CredenciaisInvalidasException();
        }

        Usuario usuario = usuarioRepository.consultarPorEmail(dados.email())
                .orElseThrow(CredenciaisInvalidasException::new);
        boolean senhaCorreta = codificadorSenha.matches(dados.senha(), usuario.getHashSenha());
        if (!usuario.isAtivo() || !senhaCorreta) {
            throw new CredenciaisInvalidasException();
        }
        return new AutenticacaoUsuarioResponse(usuario.getId(), usuario.getEmail(), usuario.getRole());
    }

    public List<UsuarioResponse> listarEntregadoresAtivos() {
        return usuarioRepository.listarAtivosPorRole(Role.ENTREGADOR).stream()
                .map(UsuarioService::paraResponse)
                .toList();
    }

    public UsuarioResponse consultarUsuarioAtivo(@NotNull(message = "Informe o ID do usuário") UUID id) {
        Usuario usuario = obterUsuario(id);
        if (!usuario.isAtivo()) {
            throw new AccessDeniedException("Usuário inativo");
        }
        return paraResponse(usuario);
    }

    private Usuario salvarNovoUsuario(CadastroUsuarioRequest dados, Role role) {
        String hashSenha = codificadorSenha.encode(dados.senha());
        Usuario usuario = new Usuario(dados.nome(), dados.email(), hashSenha);
        usuario.alterarRole(role);
        try {
            return usuarioRepository.saveAndFlush(usuario);
        } catch (DataIntegrityViolationException excecao) {
            if (excecao.getCause() instanceof ConstraintViolationException violacao) {
                String restricao = violacao.getConstraintName();
                if (Usuario.RESTRICAO_EMAIL_UNICO.equals(restricao)
                        || (restricao != null && restricao.endsWith("." + Usuario.RESTRICAO_EMAIL_UNICO))) {
                    throw new EmailDuplicadoException(excecao);
                }
            }
            throw excecao;
        }
    }

    public List<UsuarioResponse> listar() {
        return usuarioRepository.findAll().stream().map(UsuarioService::paraResponse).toList();
    }

    public UsuarioResponse consultarPorId(@NotNull(message = "Informe o ID do usuário") UUID id) {
        return paraResponse(obterUsuario(id));
    }

    @Transactional
    public UsuarioResponse alterarRole(@NotNull(message = "Informe o ID do usuário") UUID id, @NotNull(message = "Informe os dados da alteração") @Valid AlteracaoRoleRequest dados) {
        Usuario usuario = obterUsuario(id);
        usuario.alterarRole(dados.role());
        return paraResponse(usuario);
    }

    @Transactional
    public void desativar(@NotNull(message = "Informe o ID do usuário") UUID id) {
        obterUsuario(id).desativar();
    }

    private static boolean excedeLimiteSenha(String senha) {
        return senha.getBytes(StandardCharsets.UTF_8).length > LIMITE_BYTES_SENHA_BCRYPT;
    }

    private Usuario obterUsuario(UUID id) {
        return usuarioRepository.findById(id).orElseThrow(() -> new UsuarioNaoEncontradoException(id));
    }

    private static UsuarioResponse paraResponse(Usuario usuario) {
        return new UsuarioResponse(usuario.getId(), usuario.getNome(), usuario.getEmail(), usuario.getRole(), usuario.isAtivo());
    }
}
