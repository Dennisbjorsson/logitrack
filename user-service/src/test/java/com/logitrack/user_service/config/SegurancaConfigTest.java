package com.logitrack.user_service.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SegurancaConfigTest {

    @Test
    void rejeitaTokensIguaisParaServicosDistintos() {
        assertThrows(IllegalArgumentException.class, () -> new SegurancaConfig("token-teste", "token-teste"));
    }

    @Test
    void rejeitaConfiguracaoVaziaEHeaderDuplicado() {
        var request = new MockHttpServletRequest();
        assertFalse(SegurancaConfig.autorizarToken(request, "").isGranted());

        request.addHeader("X-Internal-Token", "token-teste");
        request.addHeader("X-Internal-Token", "outro-token");
        assertFalse(SegurancaConfig.autorizarToken(request, "token-teste").isGranted());
    }
}
