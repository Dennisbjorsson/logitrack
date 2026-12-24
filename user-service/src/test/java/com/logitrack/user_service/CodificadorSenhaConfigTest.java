package com.logitrack.user_service;

import com.logitrack.user_service.config.CodificadorSenhaConfig;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CodificadorSenhaConfigTest {

    @Test
    void codificadorConfiguradoProduzHashBcrypt() {
        PasswordEncoder codificador = new CodificadorSenhaConfig().passwordEncoder();
        String senha = "test-password";

        String hash = codificador.encode(senha);

        assertTrue(hash.startsWith("$2a$") || hash.startsWith("$2b$") || hash.startsWith("$2y$"));
        assertNotEquals(senha, hash);
        assertTrue(codificador.matches(senha, hash));
    }
}
