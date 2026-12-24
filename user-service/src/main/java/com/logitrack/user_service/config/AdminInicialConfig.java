package com.logitrack.user_service.config;

import com.logitrack.user_service.dto.CadastroUsuarioRequest;
import com.logitrack.user_service.exception.EmailDuplicadoException;
import com.logitrack.user_service.service.UsuarioService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class AdminInicialConfig implements ApplicationRunner {

    private final UsuarioService usuarioService;
    private final String nome;
    private final String email;
    private final String senha;

    public AdminInicialConfig(
            UsuarioService usuarioService,
            @Value("${logitrack.admin-inicial.nome}") String nome,
            @Value("${logitrack.admin-inicial.email}") String email,
            @Value("${logitrack.admin-inicial.senha}") String senha
    ) {
        this.usuarioService = usuarioService;
        this.nome = nome;
        this.email = email;
        this.senha = senha;
    }

    @Override
    public void run(ApplicationArguments argumentos) {
        if (nome.isBlank() && email.isBlank() && senha.isBlank()) {
            return;
        }
        if (nome.isBlank() || email.isBlank() || senha.isBlank()) {
            throw new IllegalStateException("Configure o nome, o e-mail e a senha do ADMIN inicial");
        }

        CadastroUsuarioRequest dados = new CadastroUsuarioRequest(nome, email, senha);
        try {
            usuarioService.criarAdminInicial(dados);
        } catch (EmailDuplicadoException excecao) {
            // Verifica, em outra transação, a conta criada pela operação concorrente.
            usuarioService.criarAdminInicial(dados);
        }
    }
}
