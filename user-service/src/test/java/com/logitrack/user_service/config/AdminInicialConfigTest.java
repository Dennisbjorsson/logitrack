package com.logitrack.user_service.config;

import com.logitrack.user_service.dto.CadastroUsuarioRequest;
import com.logitrack.user_service.exception.EmailDuplicadoException;
import com.logitrack.user_service.service.UsuarioService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class AdminInicialConfigTest {

    private final UsuarioService usuarioService = mock(UsuarioService.class);

    @Test
    void semVariaveisPulaAInicializacao() {
        new AdminInicialConfig(usuarioService, "", "", "").run(null);

        verifyNoInteractions(usuarioService);
    }

    @Test
    void rejeitaConfiguracaoParcial() {
        var config = new AdminInicialConfig(usuarioService, "Ana", "", "senha-teste");

        assertThrows(IllegalStateException.class, () -> config.run(null));
        verifyNoInteractions(usuarioService);
    }

    @Test
    void verificaContaExistenteAposCadastroConcorrente() {
        doThrow(new EmailDuplicadoException()).doNothing().when(usuarioService).criarAdminInicial(any());
        var config = new AdminInicialConfig(usuarioService, "Ana", " ANA@EXAMPLE.COM ", "senha-teste");

        config.run(null);

        verify(usuarioService, times(2)).criarAdminInicial(
                new CadastroUsuarioRequest("Ana", "ana@example.com", "senha-teste"));
    }
}
